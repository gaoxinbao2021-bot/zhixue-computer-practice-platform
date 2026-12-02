package cn.zhixue.platform.service;

import cn.zhixue.platform.config.MysqlLabProperties;
import cn.zhixue.platform.config.SqlEvaluationProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.Base64;

/**
 * Executes one SQL test case in a fresh schema on the isolated MySQL Lab server.
 * The student account is schema-scoped and never receives global, FILE, EVENT or user-management grants.
 */
@Service
public class SqlSandboxService {
    public record EvaluationResult(boolean passed, String actualResultJson, String errorMessage, long elapsedMs) {}

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String TENANT_GRANTS = "SELECT, INSERT, UPDATE, DELETE, CREATE, DROP, ALTER, INDEX, "
            + "CREATE ROUTINE, ALTER ROUTINE, EXECUTE, TRIGGER, REFERENCES, CREATE VIEW, SHOW VIEW, CREATE TEMPORARY TABLES";

    private final MysqlLabProperties mysql;
    private final SqlEvaluationProperties limits;
    private final ObjectMapper json;

    public SqlSandboxService(MysqlLabProperties mysql, SqlEvaluationProperties limits, ObjectMapper json) {
        this.mysql = mysql;
        this.limits = limits;
        this.json = json;
    }

    public boolean available() {
        return mysql.getAdminUrl() != null && !mysql.getAdminUrl().isBlank()
                && mysql.getAdminUsername() != null && !mysql.getAdminUsername().isBlank()
                && mysql.getAdminPassword() != null && !mysql.getAdminPassword().isBlank();
    }

    public EvaluationResult evaluate(String setupSql, String studentSql, String validationSql,
                                     String expectedResultJson) {
        if (!available()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "独立 MySQL Lab 服务未配置，SQL 自动评测不可用");
        long started = System.nanoTime();
        Sandbox sandbox = provision();
        try {
            try (Connection connection = tenantConnection(sandbox)) {
                executeScript(connection, setupSql, started);
                executeScript(connection, studentSql, started);
                List<String> validation = SqlScriptSplitter.split(validationSql, 2);
                if (validation.size() != 1 || !validation.get(0).matches("(?is)^(SELECT|WITH)\\b.*")) {
                    throw new IllegalArgumentException("教师验证语句必须是一条 SELECT 或 WITH 查询");
                }
                String actual = executeValidation(connection, validation.get(0), started);
                boolean passed = jsonEquals(parseExpected(expectedResultJson), json.readTree(actual));
                return new EvaluationResult(passed, actual, null, elapsed(started));
            }
        } catch (SQLTimeoutException ex) {
            return new EvaluationResult(false, "[]", "SQL 测试点执行超时", elapsed(started));
        } catch (Exception ex) {
            return new EvaluationResult(false, "[]", safeMessage(ex), elapsed(started));
        } finally {
            cleanup(sandbox);
        }
    }

    private Sandbox provision() {
        String suffix = randomHex(12);
        String schema = "sqleval_" + suffix;
        String username = "sqle_" + suffix;
        String password = randomHex(24);
        boolean schemaCreated = false;
        boolean userCreated = false;
        try (Connection admin = adminConnection(); Statement statement = admin.createStatement()) {
            statement.execute("CREATE DATABASE `" + schema + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci");
            schemaCreated = true;
            statement.execute("CREATE USER '" + username + "'@'%' IDENTIFIED BY '" + password
                    + "' WITH MAX_USER_CONNECTIONS 2");
            userCreated = true;
            statement.execute("GRANT " + TENANT_GRANTS + " ON `" + schema + "`.* TO '" + username + "'@'%'");
            return new Sandbox(schema, username, password);
        } catch (SQLException ex) {
            cleanup(new Sandbox(schema, username, password, schemaCreated, userCreated));
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "无法创建 SQL 自动评测临时数据库：" + safeMessage(ex));
        }
    }

    private void executeScript(Connection connection, String script, long started) throws Exception {
        List<String> statements = SqlScriptSplitter.split(script, limits.getMaxStatements());
        for (String sql : statements) {
            ensureWithinDeadline(started);
            try (Statement statement = connection.createStatement()) {
                statement.setQueryTimeout(queryTimeoutSeconds(started));
                statement.setMaxRows(mysql.getMaxRows() + 1);
                statement.setFetchSize(Math.min(mysql.getMaxRows() + 1, 100));
                boolean hasResult = statement.execute(sql);
                while (true) {
                    if (hasResult) {
                        try (ResultSet result = statement.getResultSet()) {
                            if (result != null) {
                                int read = 0;
                                while (result.next() && ++read <= mysql.getMaxRows() + 1) { /* discard bounded output */ }
                            }
                        }
                    } else if (statement.getUpdateCount() == -1) {
                        break;
                    }
                    hasResult = statement.getMoreResults(Statement.CLOSE_CURRENT_RESULT);
                }
            }
        }
    }

    private String executeValidation(Connection connection, String sql, long started) throws Exception {
        ensureWithinDeadline(started);
        try (Statement statement = connection.createStatement()) {
            statement.setQueryTimeout(queryTimeoutSeconds(started));
            statement.setMaxRows(mysql.getMaxRows() + 1);
            statement.setFetchSize(Math.min(mysql.getMaxRows() + 1, 100));
            if (!statement.execute(sql)) throw new IllegalArgumentException("验证语句必须返回结果集");
            try (ResultSet result = statement.getResultSet()) {
                List<List<Object>> rows = new ArrayList<>();
                ResultSetMetaData meta = result.getMetaData();
                int columns = meta.getColumnCount();
                while (result.next()) {
                    if (rows.size() >= mysql.getMaxRows())
                        throw new IllegalArgumentException("验证结果行数超过安全限制");
                    List<Object> row = new ArrayList<>(columns);
                    for (int i = 1; i <= columns; i++) row.add(jsonValue(result.getObject(i)));
                    rows.add(row);
                }
                return json.writeValueAsString(rows);
            }
        }
    }

    private Object jsonValue(Object value) throws Exception {
        if (value == null) return null;
        if (value instanceof byte[] bytes) return Base64.getEncoder().encodeToString(bytes);
        if (value instanceof Blob blob) {
            long length = blob.length();
            if (length > mysql.getMaxCellChars()) throw new IllegalArgumentException("验证结果包含超长二进制字段");
            return Base64.getEncoder().encodeToString(blob.getBytes(1, (int) length));
        }
        if (value instanceof Clob clob) {
            long length = clob.length();
            return clob.getSubString(1, (int) Math.min(length, mysql.getMaxCellChars()));
        }
        if (value instanceof Number number) return number;
        if (value instanceof Boolean bool) return bool;
        if (value instanceof java.sql.Date || value instanceof Time || value instanceof Timestamp
                || value instanceof LocalDate || value instanceof LocalTime || value instanceof LocalDateTime) {
            return value.toString();
        }
        String text = value.toString();
        if (text.length() > mysql.getMaxCellChars()) throw new IllegalArgumentException("验证结果包含超长字段");
        return text;
    }

    private JsonNode parseExpected(String expected) throws Exception {
        JsonNode node = json.readTree(expected);
        if (node == null || !node.isArray())
            throw new IllegalArgumentException("教师期望结果必须是 JSON 二维数组，例如 [[1,\"张三\"],[2,\"李四\"]]");
        for (JsonNode row : node) if (!row.isArray())
            throw new IllegalArgumentException("教师期望结果必须是按行排列的二维数组");
        return node;
    }

    private boolean jsonEquals(JsonNode expected, JsonNode actual) {
        return SqlResultComparator.equivalent(expected, actual);
    }

    private int queryTimeoutSeconds(long started) {
        long remaining = limits.getMaxCaseExecutionSeconds() - (elapsed(started) / 1000);
        if (remaining <= 0) throw new IllegalStateException("SQL 测试点总执行时间超过限制");
        return (int) Math.max(1, Math.min(mysql.getMaxQuerySeconds(), remaining));
    }

    private void ensureWithinDeadline(long started) {
        if (elapsed(started) >= limits.getMaxCaseExecutionSeconds() * 1000L)
            throw new IllegalStateException("SQL 测试点总执行时间超过限制");
    }

    private Connection adminConnection() throws SQLException {
        return DriverManager.getConnection(mysql.getAdminUrl(), mysql.getAdminUsername(), mysql.getAdminPassword());
    }

    private Connection tenantConnection(Sandbox sandbox) throws SQLException {
        String url = schemaUrl(mysql.getAdminUrl(), sandbox.schema());
        return DriverManager.getConnection(url, sandbox.username(), sandbox.password());
    }

    private String schemaUrl(String source, String schema) {
        int scheme = source.indexOf("://");
        if (scheme < 0) throw new IllegalArgumentException("MYSQL_LAB_ADMIN_URL 必须为 JDBC MySQL URL");
        int query = source.indexOf('?', scheme + 3);
        String before = query < 0 ? source : source.substring(0, query);
        String params = query < 0 ? "" : source.substring(query);
        int path = before.indexOf('/', scheme + 3);
        String host = path < 0 ? before : before.substring(0, path);
        return host + "/" + schema + params;
    }

    private void cleanup(Sandbox sandbox) {
        if (sandbox == null) return;
        try (Connection admin = adminConnection(); Statement statement = admin.createStatement()) {
            statement.execute("DROP DATABASE IF EXISTS `" + sandbox.schema() + "`");
            statement.execute("DROP USER IF EXISTS '" + sandbox.username() + "'@'%'");
        } catch (Exception ignored) {
            // Cleanup failures are isolated; production deployment should monitor mysql-lab resources.
        }
    }

    private String randomHex(int bytes) {
        byte[] buffer = new byte[bytes];
        RANDOM.nextBytes(buffer);
        return HexFormat.of().formatHex(buffer);
    }

    private long elapsed(long started) {
        return (System.nanoTime() - started) / 1_000_000;
    }

    private String safeMessage(Throwable ex) {
        String value = ex.getMessage();
        if (value == null || value.isBlank()) return "SQL 执行失败";
        value = value.replaceAll("(?i)(password|identified by)\\s+[^\\s,;]+", "$1 ***");
        return value.length() > 1000 ? value.substring(0, 1000) : value;
    }

    private record Sandbox(String schema, String username, String password,
                           boolean schemaCreated, boolean userCreated) {
        private Sandbox(String schema, String username, String password) {
            this(schema, username, password, true, true);
        }
    }
}
