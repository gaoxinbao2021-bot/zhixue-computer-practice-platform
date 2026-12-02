package cn.zhixue.platform.service;

import cn.zhixue.platform.config.MysqlLabProperties;
import cn.zhixue.platform.dto.MysqlLabDtos.*;
import cn.zhixue.platform.entity.MysqlLabEnvironment;
import cn.zhixue.platform.mapper.MysqlLabEnvironmentMapper;
import cn.zhixue.platform.security.UserPrincipal;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

@Service
public class MysqlLabService {
    private final MysqlLabProperties properties;
    private final MysqlLabEnvironmentMapper environments;

    public MysqlLabService(MysqlLabProperties properties, MysqlLabEnvironmentMapper environments) {
        this.properties = properties;
        this.environments = environments;
    }

    public boolean available() {
        return !isBlank(properties.getAdminUrl()) && !isBlank(properties.getAdminUsername())
            && !isBlank(properties.getAdminPassword()) && properties.getCredentialSecret() != null
            && properties.getCredentialSecret().getBytes(StandardCharsets.UTF_8).length >= 32;
    }

    public EnvironmentView current(UserPrincipal user) {
        MysqlLabEnvironment env = environments.selectOne(new LambdaQueryWrapper<MysqlLabEnvironment>()
            .eq(MysqlLabEnvironment::getUserId, user.getId())
            .eq(MysqlLabEnvironment::getStatus, "ACTIVE")
            .orderByDesc(MysqlLabEnvironment::getId).last("LIMIT 1"));
        return env == null ? null : view(env);
    }

    @Transactional
    public EnvironmentView create(CreateRequest request, UserPrincipal user) {
        MysqlLabEnvironment existing = environments.selectOne(new LambdaQueryWrapper<MysqlLabEnvironment>()
            .eq(MysqlLabEnvironment::getUserId, user.getId())
            .eq(MysqlLabEnvironment::getStatus, "ACTIVE")
            .orderByDesc(MysqlLabEnvironment::getId).last("LIMIT 1"));
        if (existing != null) return view(existing);

        ensureConfigured();
        String dataset = request == null || request.dataset() == null || request.dataset().isBlank()
            ? "SCHOOL" : request.dataset().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("SCHOOL", "EMPTY").contains(dataset)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "暂不支持该实训数据集");
        }

        String sessionKey = UUID.randomUUID().toString().replace("-", "");
        String schema = "lab_" + sessionKey;
        String dbUser = "stu_" + sessionKey;
        String password = derivePassword(sessionKey);
        boolean schemaCreated = false;
        boolean userCreated = false;

        try (Connection admin = adminConnection(); Statement st = admin.createStatement()) {
            st.execute("CREATE DATABASE `" + schema + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci");
            schemaCreated = true;
            st.execute("CREATE USER '" + dbUser + "'@'%' IDENTIFIED BY '" + password + "' WITH MAX_USER_CONNECTIONS 3");
            userCreated = true;
            grantSchema(st, schema, dbUser);
        } catch (SQLException ex) {
            cleanupProvisioning(schema, dbUser, schemaCreated, userCreated);
            throw sqlError("创建 MySQL 实训环境失败", ex);
        }

        MysqlLabEnvironment env = new MysqlLabEnvironment();
        env.setUserId(user.getId());
        env.setSessionKey(sessionKey);
        env.setSchemaName(schema);
        env.setDbUsername(dbUser);
        env.setDataset(dataset);
        env.setStatus("ACTIVE");
        env.setCreatedAt(LocalDateTime.now());
        env.setLastActiveAt(LocalDateTime.now());
        try {
            environments.insert(env);
        } catch (RuntimeException ex) {
            cleanupProvisioning(schema, dbUser, true, true);
            throw ex;
        }

        if ("SCHOOL".equals(dataset)) {
            try (Connection tenant = tenantConnection(env); Statement st = tenant.createStatement()) {
                seedSchoolDataset(st);
            } catch (SQLException ex) {
                cleanupProvisioning(schema, dbUser, true, true);
                environments.deleteById(env.getId());
                throw sqlError("初始化教学示例数据失败", ex);
            }
        }
        return view(env);
    }

    public ExecuteResponse execute(Long envId, ExecuteRequest request, UserPrincipal user) {
        MysqlLabEnvironment env = requireOwned(envId, user);
        String sql = request.sql().trim();
        if (sql.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "SQL 不能为空");
        if (isForbiddenAdministrativeStatement(sql)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "该语句属于服务器/账号管理操作，实训账号只允许操作自己的实验数据库");
        }

        long started = System.nanoTime();
        try (Connection conn = tenantConnection(env);
             Statement statement = conn.createStatement()) {
            statement.setQueryTimeout(properties.getMaxQuerySeconds());
            statement.setMaxRows(properties.getMaxRows());
            statement.setFetchSize(Math.min(properties.getMaxRows(), 100));
            boolean hasResultSet = statement.execute(sql);
            List<String> columns = new ArrayList<>();
            List<Map<String,Object>> rows = new ArrayList<>();
            Integer affected = null;
            boolean truncated = false;

            if (hasResultSet) {
                try (ResultSet rs = statement.getResultSet()) {
                    ResultSetMetaData meta = rs.getMetaData();
                    int columnCount = meta.getColumnCount();
                    for (int i=1;i<=columnCount;i++) columns.add(meta.getColumnLabel(i));
                    while (rs.next()) {
                        Map<String,Object> row = new LinkedHashMap<>();
                        for (int i=1;i<=columnCount;i++) row.put(meta.getColumnLabel(i), safeValue(rs.getObject(i)));
                        rows.add(row);
                    }
                    truncated = rows.size() >= properties.getMaxRows();
                }
            } else {
                affected = statement.getUpdateCount();
            }

            env.setLastActiveAt(LocalDateTime.now());
            environments.updateById(env);
            long elapsed = (System.nanoTime() - started) / 1_000_000;
            return new ExecuteResponse(hasResultSet ? "QUERY" : "UPDATE", columns, rows, affected, elapsed, truncated);
        } catch (SQLTimeoutException ex) {
            throw new ResponseStatusException(HttpStatus.REQUEST_TIMEOUT, "SQL 执行超时，已由 JDBC 查询超时限制终止");
        } catch (SQLException ex) {
            throw sqlError("SQL 执行失败", ex);
        }
    }

    @Transactional
    public EnvironmentView reset(Long envId, UserPrincipal user) {
        MysqlLabEnvironment env = requireOwned(envId, user);
        try (Connection admin = adminConnection(); Statement st = admin.createStatement()) {
            st.execute("DROP DATABASE IF EXISTS `" + env.getSchemaName() + "`");
            st.execute("CREATE DATABASE `" + env.getSchemaName() + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci");
            grantSchema(st, env.getSchemaName(), env.getDbUsername());
        } catch (SQLException ex) {
            throw sqlError("重置实验数据库失败", ex);
        }
        if ("SCHOOL".equals(env.getDataset())) {
            try (Connection tenant = tenantConnection(env); Statement st = tenant.createStatement()) {
                seedSchoolDataset(st);
            } catch (SQLException ex) {
                throw sqlError("重建示例数据失败", ex);
            }
        }
        env.setLastActiveAt(LocalDateTime.now());
        environments.updateById(env);
        return view(env);
    }

    @Transactional
    public void delete(Long envId, UserPrincipal user) {
        MysqlLabEnvironment env = requireOwned(envId, user);
        cleanupProvisioning(env.getSchemaName(), env.getDbUsername(), true, true);
        env.setStatus("CLOSED");
        environments.updateById(env);
    }

    private MysqlLabEnvironment requireOwned(Long envId, UserPrincipal user) {
        MysqlLabEnvironment env = environments.selectById(envId);
        if (env == null || !"ACTIVE".equals(env.getStatus())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "MySQL 实验环境不存在或已关闭");
        }
        if (!Objects.equals(env.getUserId(), user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权访问其他学生的数据库实验环境");
        }
        ensureConfigured();
        return env;
    }

    private EnvironmentView view(MysqlLabEnvironment env) {
        return new EnvironmentView(env.getId(), env.getDataset(), env.getStatus(), env.getCreatedAt(), env.getLastActiveAt());
    }

    private void ensureConfigured() {
        if (!available()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "MySQL Lab 独立数据库尚未配置，请设置 MYSQL_LAB_ADMIN_URL、账号密码和至少32字节的 MYSQL_LAB_CREDENTIAL_SECRET");
        }
    }

    private Connection adminConnection() throws SQLException {
        return DriverManager.getConnection(properties.getAdminUrl(), properties.getAdminUsername(), properties.getAdminPassword());
    }

    private Connection tenantConnection(MysqlLabEnvironment env) throws SQLException {
        String url = schemaUrl(properties.getAdminUrl(), env.getSchemaName());
        return DriverManager.getConnection(url, env.getDbUsername(), derivePassword(env.getSessionKey()));
    }

    private String schemaUrl(String source, String schema) {
        int scheme = source.indexOf("://");
        if (scheme < 0) throw new IllegalArgumentException("MYSQL_LAB_ADMIN_URL 必须为 JDBC MySQL URL");
        int query = source.indexOf('?', scheme + 3);
        String beforeQuery = query < 0 ? source : source.substring(0, query);
        String params = query < 0 ? "" : source.substring(query);
        int path = beforeQuery.indexOf('/', scheme + 3);
        String host = path < 0 ? beforeQuery : beforeQuery.substring(0, path);
        return host + "/" + schema + params;
    }

    private String derivePassword(String sessionKey) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(properties.getCredentialSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(sessionKey.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("无法派生 MySQL 实验账号密码", ex);
        }
    }

    private void grantSchema(Statement statement, String schema, String dbUser) throws SQLException {
        statement.execute("GRANT ALL PRIVILEGES ON `" + schema + "`.* TO '" + dbUser + "'@'%'");
    }

    private void cleanupProvisioning(String schema, String dbUser, boolean dropSchema, boolean dropUser) {
        try (Connection admin = adminConnection(); Statement st = admin.createStatement()) {
            if (dropSchema) st.execute("DROP DATABASE IF EXISTS `" + schema + "`");
            if (dropUser) st.execute("DROP USER IF EXISTS '" + dbUser + "'@'%'");
        } catch (Exception ignored) {
            // Cleanup is best-effort; deployment logs and regular orphan cleanup should monitor failures.
        }
    }

    private void seedSchoolDataset(Statement st) throws SQLException {
        st.execute("""
            CREATE TABLE students (
              student_id INT PRIMARY KEY,
              student_no VARCHAR(20) NOT NULL UNIQUE,
              student_name VARCHAR(50) NOT NULL,
              class_name VARCHAR(50) NOT NULL,
              gender VARCHAR(10),
              age INT
            ) ENGINE=InnoDB
            """);
        st.execute("""
            CREATE TABLE courses (
              course_id INT PRIMARY KEY,
              course_name VARCHAR(80) NOT NULL,
              credit DECIMAL(3,1) NOT NULL
            ) ENGINE=InnoDB
            """);
        st.execute("""
            CREATE TABLE scores (
              score_id INT PRIMARY KEY AUTO_INCREMENT,
              student_id INT NOT NULL,
              course_id INT NOT NULL,
              score DECIMAL(5,2) NOT NULL,
              CONSTRAINT fk_score_student FOREIGN KEY(student_id) REFERENCES students(student_id),
              CONSTRAINT fk_score_course FOREIGN KEY(course_id) REFERENCES courses(course_id)
            ) ENGINE=InnoDB
            """);
        st.execute("""
            INSERT INTO students(student_id,student_no,student_name,class_name,gender,age) VALUES
            (1,'2026001','张三','计算机1班','男',16),
            (2,'2026002','李四','计算机1班','女',17),
            (3,'2026003','王五','计算机2班','男',16),
            (4,'2026004','赵六','计算机2班','女',17),
            (5,'2026005','钱七','计算机1班','男',16)
            """);
        st.execute("""
            INSERT INTO courses(course_id,course_name,credit) VALUES
            (1,'MySQL数据库技术',4.0),(2,'Java程序设计',5.0),(3,'计算机网络',3.0)
            """);
        st.execute("""
            INSERT INTO scores(student_id,course_id,score) VALUES
            (1,1,92),(1,2,86),(2,1,88),(2,2,91),(3,1,75),(3,3,83),(4,1,95),(5,1,68)
            """);
    }

    private boolean isForbiddenAdministrativeStatement(String sql) {
        String normalized = sql.stripLeading().replaceFirst("(?s)^/\\*.*?\\*/\\s*", "").toUpperCase(Locale.ROOT);
        return normalized.matches("(?s)^(USE|CREATE\\s+(DATABASE|USER|ROLE|TABLESPACE)|DROP\\s+(DATABASE|USER|ROLE|TABLESPACE)|ALTER\\s+(USER|SYSTEM)|GRANT|REVOKE|FLUSH|RESET|SHUTDOWN|INSTALL|UNINSTALL|LOAD\\s+DATA|SET\\s+(GLOBAL|PERSIST)|KILL|CHANGE\\s+MASTER|START\\s+REPLICA|STOP\\s+REPLICA)\\b.*");
    }

    private Object safeValue(Object value) throws SQLException {
        if (value == null) return null;
        if (value instanceof byte[] bytes) return Base64.getEncoder().encodeToString(bytes);
        if (value instanceof Blob blob) {
            long length = Math.min(blob.length(), properties.getMaxCellChars());
            return Base64.getEncoder().encodeToString(blob.getBytes(1, (int) length));
        }
        if (value instanceof Clob clob) {
            return clob.getSubString(1, (int) Math.min(clob.length(), properties.getMaxCellChars()));
        }
        String text = value.toString();
        return text.length() > properties.getMaxCellChars() ? text.substring(0, properties.getMaxCellChars()) + "…(截断)" : value;
    }

    private ResponseStatusException sqlError(String prefix, SQLException ex) {
        String message = ex.getMessage() == null ? "数据库错误" : ex.getMessage();
        if (message.length() > 1200) message = message.substring(0, 1200);
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, prefix + "：" + message);
    }

    private boolean isBlank(String value) { return value == null || value.isBlank(); }
}