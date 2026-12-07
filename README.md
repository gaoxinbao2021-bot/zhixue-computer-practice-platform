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
- 单选、多选、判断、填空自动评分；C/C++/Java/Python/C# 程序设计题使用 Judge0 隐藏测试点自动评测；SQL、DDL/DML、存储过程、函数和触发器题使用独立 MySQL Lab 自动评测；Linux Bash / PowerShell 7 命令题使用隔离容器评测；Windows PowerShell 题可选用独立 Hyper-V Windows Server 执行节点；简答题由教师人工阅卷。
- 成绩公布、个人成绩查询及考试均分、及格率和分数段统计。
- Monaco 在线代码编辑器与 Judge0 CE 异步运行适配器；支持 C、C++、Java、Python、C# 的语言 ID 配置。
- MySQL Lab 独立 MySQL 8.4 实验服务，按学生建立隔离 schema 和专用账号，支持 SCHOOL/EMPTY 环境、SQL 执行、重置和关闭。
- 独立 Linux 命令运行服务：Bash / PowerShell 7，临时工作目录/UID、出站网络阻断和容器资源限制。
- 可选 Windows Server Hyper-V 命令运行服务：每测试点创建一次性 Windows Server VM 和差分磁盘，移除虚拟网卡，通过 PowerShell Direct 执行 Windows PowerShell，结束后销毁 VM；该服务部署在独立 Hyper-V 主机，不由 Linux Compose 自动启动。
- Docker Compose：业务 MySQL、隔离实验 MySQL、Redis、Spring Boot、Vue/Nginx。
- GitHub Actions：后端 Maven verify、前端生产构建。

## 重要交付边界
- Judge0 是独立执行服务，不包含在本仓库的 Docker Compose 中。学校需要自行部署和安全加固 Judge0 CE，配置实际语言 ID，并完成资源限制、网络隔离、并发与输出限制验证。
- D2 已实现考试程序题的测试点维护、组卷快照、异步逐点执行、加权自动评分和成绩回写；真实判题仍依赖学校配置的 Judge0 执行节点。
- 程序题比较标准输出时统一换行符并忽略首尾空白，保留中间空格；暂不支持自定义 checker、多文件项目及交互式程序。
- MySQL Lab 提供隔离数据库及 SQL 执行；D3 已增加 SQL/存储过程/函数/触发器考试隐藏测试自动评分。D4 命令题使用独立容器运行 Bash / PowerShell 7；Linux PowerShell 7 不等同于 Windows Server 原生环境。
- 本分支属于 V1.0 开发基线，不等同于学校生产验收；需继续完成 HTTPS、全模块审计、端到端/并发/安全测试、备份恢复演练和学校服务器实际部署验收。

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


## 程序设计题自动评测（V1.0 D2）
教师需先为程序设计题配置标准输入、期望输出和测试权重；组卷时系统固定保存测试点快照。学生在考试中选择 C/C++/Java/Python/C# 提交代码，Judge0 异步运行每个测试点，后台按权重计算题目分数并更新答卷。学生端仅显示通过数和得分，不会返回隐藏测试数据。存量数据库升级需备份后执行 V1.0.5 迁移，详见 [部署说明](docs/DEPLOYMENT.md)。


## SQL 与数据库编程自动评测（V1.0 D3）
教师为 SQL 题配置初始化数据脚本、验证 SELECT 查询、期望结果 JSON、权重和隐藏属性。学生提交后，每个测试点均在独立 MySQL Lab 临时 schema 和随机受限账号中执行，完成后自动清理临时 schema/账号，并按权重回写题目分数。支持多条 SQL 及 DELIMITER 存储程序/函数/触发器脚本。存量数据库升级需备份后执行 V1.0.6 迁移；详见 [部署说明](docs/DEPLOYMENT.md)。

## 命令行实训自动评测（V1.0 D4）
COMMAND 题教师可配置运行环境、初始化脚本、学生命令期望退出码、验证脚本及期望输出、权重、隐藏属性和时限。组卷时固定测试点快照；学生提交后后台异步执行、自动判分并回写成绩。每测试点的初始化、学生命令、验证脚本各有 1–15 秒时限，三阶段合计最长 45 秒。独立 command-runner 容器使用临时目录与随机非特权 UID；学生进程出站网络被阻断，容器根文件系统只读、无宿主机挂载和资源限制。该容器并非 VM 级隔离，学校实机安全验收仍是上线前置条件。

配置独立 `COMMAND_RUNNER_TOKEN`，不要复用 JWT 或 MySQL Lab 密钥。存量数据库备份后执行 `V1_0_7__command_auto_evaluation.sql`。Windows 原生题型需要单独部署 `windows-command-runner`，由学校 Windows Server Hyper-V 主机创建一次性 VM。Linux PowerShell 7 不等同于 Windows Server。
 
## V1.0 D6：教学实训任务与过程性评价
D6 新增独立教学实训任务模块。教师关联课程、填写任务说明/学习目标/评价标准、配置总分和过程分上限，并将任务分配给可管理班级；任务支持草稿、发布、关闭和截止时间。学生在任务工作台记录计划、实操、调试与反思过程，提交实训成果和自我反思。教师可查看完整过程时间线与成果，按过程表现、成果质量分别评分，或退回学生修改后再次提交。过程记录是学生主动填写的教学留痕，不是键盘/屏幕隐式监控。存量数据库升级前备份并执行 V1_0_9__practice_tasks_and_process_assessment.sql。

## IntelliJ IDEA 本地开发
导入、JDK 21、Maven、MySQL 8.4、MySQL Lab、Linux command-runner、Spring Boot 运行配置和 Vue 本地开发服务器的完整步骤见 [docs/IDEA_IMPORT_GUIDE.md](docs/IDEA_IMPORT_GUIDE.md)。IDEA 本地调试时使用额外的 docker-compose.idea.yml 将开发所需依赖端口仅绑定到本机回环地址；不要把此覆盖文件用于生产部署。
