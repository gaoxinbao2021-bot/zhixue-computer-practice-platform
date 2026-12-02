# 智学·计算机专业实训平台

面向中国大陆中职、高职及高校计算机专业的题库、在线练习、数据库实训和考试管理平台。

**固定技术基线：Java 21 + Spring Boot 3.5.16 + MyBatis-Plus + MySQL 8.4 + Vue 3 + TypeScript + Element Plus + Monaco Editor。**

## 当前工程包含
- JWT 登录、BCrypt 密码存储、基于角色的接口授权、环境变量引导管理员。
- 班级、教师/学生账号和课程基础管理。
- 综合题库：单选、多选、判断、填空、命令、SQL、程序设计和简答题。
- 题目多标签管理，支持课程、题型、关键词及标签 AND/OR 组合检索。
- 手动选题组卷、题目快照、考试按班级发布。
- 学生在线考试、自动保存与恢复、超时自动收卷。
- 单选、多选、判断、填空自动评分；其他题型进入教师人工阅卷。
- 成绩公布、个人成绩查询及考试均分、及格率和分数段统计。
- Monaco 在线代码编辑器与 Judge0 CE 异步运行适配器；支持 C、C++、Java、Python、C# 的语言 ID 配置。
- MySQL Lab 独立 MySQL 8.4 实验服务，按学生建立隔离 schema 和专用账号，支持 SCHOOL/EMPTY 环境、SQL 执行、重置和关闭。
- Docker Compose：业务 MySQL、隔离实验 MySQL、Redis、Spring Boot、Vue/Nginx。
- GitHub Actions：后端 Maven verify、前端生产构建。

## 重要交付边界
- Judge0 是执行适配器，不包含在本仓库的 Docker Compose 中。学校需要自行部署独立 Linux Judge0 CE 执行节点、配置实际语言 ID，并完成资源限制、网络隔离和沙箱安全验证。
- 当前 Judge0 功能用于 IDE 交互式编译运行，**尚未实现考试程序题的隐藏测试点自动评分和成绩回写**。
- MySQL Lab 提供隔离数据库及 SQL 执行，但 SQL/存储过程/函数/触发器考试隐藏测试自动评分尚未完成。
- 命令题隔离终端尚未接入；命令、SQL、程序题在正式考试评分中仍须按现有人工阅卷流程处理。
- 当前分支属于 V1.0 第一阶段工程，不等同于学校生产验收。教师数据范围、密码修改/重置、审计、HTTPS、端到端/并发/安全测试、备份恢复演练和学校服务器实际部署验收仍需完成。

## 快速启动（Linux 服务器）
1. 克隆仓库并切换开发分支：`git checkout develop/v1.0-foundation`
2. 复制环境变量：`cp .env.example .env`。
3. 使用密码管理器替换 `.env` 中所有示例密码和密钥；管理员密码至少 12 位，JWT 与 MySQL Lab 凭据密钥各自独立。
4. 校验 Compose：`docker compose --env-file .env config --quiet`。
5. 启动：`docker compose up -d --build`。
6. 浏览器访问 `http://服务器地址/`；健康检查：`curl http://127.0.0.1:8080/api/health`。

默认业务数据库和后端直连端口仅绑定到宿主机回环地址；MySQL Lab 不发布宿主机端口。对外访问通过前端 Nginx，正式上线应在前置反向代理配置 HTTPS。

## 文档
- 部署说明：[docs/DEPLOYMENT.md](docs/DEPLOYMENT.md)
- API 概览：[docs/API.md](docs/API.md)
- 开发路线图：[docs/ROADMAP.md](docs/ROADMAP.md)


## 账号安全与教师数据范围（V1.0.3）
- 教师只能管理本人创建的班级和课程；题库检索限制为本人课程，学生可以查看所有启用课程。
- 管理员可按模板批量导入学生 Excel，生成一次性临时密码；新增账号首次登录必须修改密码。
- 个人可修改密码，管理员可重置临时密码；关键账号、班级和课程操作记录写入审计表。
- 存量部署升级前必须执行 V1.0.3 数据库迁移；详见部署说明。

## 会话安全
密码修改和管理员重置密码会递增用户 JWT 版本号，已签发的旧令牌会立即失效。存量数据库升级还需执行 V1.0.4 迁移脚本。
