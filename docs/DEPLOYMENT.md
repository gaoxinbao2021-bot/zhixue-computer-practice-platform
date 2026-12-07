# 部署说明
## 环境要求
Linux x86_64；Docker Engine 和 Docker Compose Plugin；建议从 4 核 CPU、8 GB 内存起步，正式容量需按并发考试、代码运行节点压测确定。

## 首次启动
1. 克隆：`git clone https://github.com/gaoxinbao2021-bot/zhixue-computer-practice-platform.git`
2. 检出开发基线：`git checkout develop/v1.0-foundation`
3. 复制环境变量：`cp .env.example .env`，用密码管理器生成强密码并替换示例值。
4. 校验配置：`docker compose --env-file .env config --quiet`。
5. 启动：`docker compose up -d --build`
6. 检查：`docker compose ps`；`curl http://127.0.0.1:8080/api/health`
6. 使用 .env 中的引导管理员账号调用 `POST /api/auth/login` 登录。

## IntelliJ IDEA 本地开发
- JDK 21 导入 `backend/pom.xml`。
- 本机准备 MySQL 8.4，创建数据库 zhixue 和用户 zhixue。
- 执行 `backend/src/main/resources/db/schema.sql`。
- 设置 DB_URL、DB_USERNAME、DB_PASSWORD、JWT_SECRET、BOOTSTRAP_ADMIN_USERNAME、BOOTSTRAP_ADMIN_PASSWORD 环境变量后运行 ZhixueApplication。

## 考试超时收卷说明
后端默认每 30 秒扫描一次超时答卷：客观题自动评分；程序设计题使用最近一次 Judge0 评测结果，正在执行的测试点保持待处理并在后台完成后结算；SQL/命令/简答题转入人工阅卷。程序评测结果默认每 2 秒轮询一次 Judge0。当前两个调度器面向单个后端实例；多副本部署前需增加分布式锁或数据库行锁，防止重复收卷和重复轮询。

## 生产上线前置
此仓库当前是第一阶段工程基线，不等于完整生产验收。生产上线前必须完成 HTTPS/Nginx、密码修改/重置、数据权限（班级和课程归属）、审计日志、数据库备份恢复演练、并发压测、完整 Vue 前端、安全测试，以及代码沙箱和 SQL 实验隔离。MySQL init 脚本仅在首次创建空数据卷时运行；已有数据卷升级需使用正式迁移脚本，不可删除生产数据卷。
## 可选在线编程执行服务
在线 IDE 的代码运行适配器通过 Judge0 CE HTTP API 异步提交任务。请在独立 Linux 执行节点部署 Judge0，并按学校安全策略关闭不必要的网络访问、限制 CPU/内存/运行时间/输出大小和并发；不要将执行节点与业务数据库或业务容器共享高权限文件系统。
在平台 `.env` 中设置 `JUDGE0_BASE_URL` 和 `JUDGE0_LANGUAGE_ID_C/CPP/JAVA/PYTHON/CSHARP`。语言 ID 应以所部署 Judge0 实例的 `GET /languages` 实际返回为准。可选设置 `JUDGE0_AUTH_TOKEN` 和资源限制参数。未配置时，在线运行接口返回服务未配置，不会在业务服务器本地执行代码。

## MySQL Lab 独立实验数据库
Docker Compose 会启动独立的 `mysql-lab` MySQL 8.4 容器。该容器不映射宿主机端口，只允许后端容器通过 Docker 内部网络连接。请在 .env 设置：
- `MYSQL_LAB_ROOT_PASSWORD`：仅供后端创建/删除实验 schema 和专用数据库账号使用的实验库 root 密码。
- `MYSQL_LAB_CREDENTIAL_SECRET`：独立于 JWT 的随机密钥，至少 32 字节，用来派生每个实验账号的密码。
- `MYSQL_LAB_MAX_QUERY_SECONDS`、`MYSQL_LAB_MAX_ROWS`、`MYSQL_LAB_MAX_CELL_CHARS`：SQL 查询超时和结果限制。

学生 SQL 通过后端转发至自己的实验账号；每个账号只获授予自己的 schema 权限，不授予服务器级 FILE、CREATE USER、CREATE DATABASE 或全局权限。实验实例与业务 MySQL 完全分离。当前版本是每用户单一活动实验环境；多个后端副本部署时，需对调度/清理操作增加分布式锁。


### MySQL Lab 额外隔离说明
- Compose 为实验 MySQL 显式设置 `MYSQL_ROOT_HOST=%`，只在 Docker 内部网络供后端管理连接；服务不发布宿主机端口。
- 学生账号创建时设置 `MAX_USER_CONNECTIONS 3`，仅授权自己的 schema。
- 实验实例的 Event Scheduler 关闭，避免学生通过定时事件持续占用实验资源。
- 同一个学生同时只能有一个 ACTIVE 环境，数据库通过生成列唯一索引约束；多副本部署仍需配置应用层协调和孤儿资源清理任务。
- Judge0 适配器为每次提交显式设置 `enable_network=false`。执行节点自身仍须使用受支持的沙箱配置并定期更新镜像。


## 端口暴露与数据卷
- 前端 Nginx 通过 `FRONTEND_HOST_PORT`（默认 80）对外提供页面和同源 API 反向代理；生产环境应在前置网关启用 HTTPS。
- 业务 MySQL 的宿主机映射默认绑定 `127.0.0.1:3306`，可通过 `MYSQL_HOST_PORT` 修改宿主机端口；不要将数据库端口直接暴露到公网。
- 后端诊断端口默认绑定 `127.0.0.1:8080`，可通过 `BACKEND_HOST_PORT` 修改；日常浏览器访问应通过前端 Nginx。
- MySQL Lab 数据持久化到单独的 `mysql_lab_data` 命名卷，且不发布宿主机端口。不要删除生产数据卷来升级应用。
- 新安装使用更新后的 `schema.sql` 自动创建“每个学生至多一个 ACTIVE MySQL Lab 环境”的生成列唯一约束。已有数据库请在备份后人工执行 `backend/src/main/resources/db/migration/V1_0_2__mysql_lab_active_unique.sql`；该迁移不会由 MySQL 容器的初始化脚本自动执行。

- MySQL Lab 使用独立的 `mysql-lab-net` 内部网络；只有后端服务和 mysql-lab 容器加入该网络，前端与业务 MySQL 不直接加入。后端仍连接默认业务网络，以访问业务库和可选的独立 Judge0 执行节点。

## V1.0.3 账号与权限升级
- 全新安装使用 `backend/src/main/resources/db/schema.sql`。
- 已有数据库请先完整备份，再执行 `backend/src/main/resources/db/migration/V1_0_3__account_import_password_audit.sql`；该迁移新增首次改密标志与操作审计表。
- 环境变量引导创建的初始管理员、新增教师/学生/管理员账号和 Excel 导入学生账号均强制首次改密。
- Excel 导入接口只接收 .xlsx，限制 5MB。导入结果会返回随机初始密码，仅在该次响应中展示；请安全保存并分别交付，不要把包含密码的 Excel 或导入结果公开存放。
- 教师数据范围按班级/课程创建者限制；管理员保留全校管理权限。已有班级/课程的 `created_by` 如为 NULL，教师将无法管理，请管理员核对并按实际归属补齐。


## V1.0.3 账号权限与 Excel 导入升级
首次部署使用更新后的 `schema.sql`。已有数据库必须先备份，再执行 `backend/src/main/resources/db/migration/V1_0_3__account_import_password_audit.sql`，然后再更新服务。该脚本新增 `must_change_password` 字段及 `sys_audit_log` 表。

Spring Boot 上传限制为单文件 5MB、单请求 6MB。管理员可通过用户管理界面下载模板并导入 .xlsx。文件列为 `username`、`displayName`、`classCode`、`password`；密码列可留空，由系统随机生成 16 位临时密码。接口只返回一次初始凭据，管理员应安全保存并单独交付学生。

新建教师/学生/管理员账号、Excel 导入账号和环境变量引导管理员均要求首次登录修改密码。被要求改密的账号在完成改密前，不能访问其他业务 API。

审计日志目前覆盖登录成功、用户创建/导入/密码重置、个人密码修改、班级和课程新建/修改/停用。后续仍需把试题、试卷、考试发布、阅卷和成绩操作纳入完整审计范围。


## V1.0.4 会话失效升级
存量数据库先执行 V1.0.3 迁移，再备份并执行 `backend/src/main/resources/db/migration/V1_0_4__invalidate_tokens_after_password_change.sql`。该迁移为用户增加 token_version；个人改密或管理员重置密码会递增版本号，之前签发的 JWT 将立即失效，用户需重新登录并在必要时修改临时密码。


## V1.0.5 程序设计题自动评测升级
- 新安装直接执行更新后的 `backend/src/main/resources/db/schema.sql`。
- 已有数据库先完成备份，再执行 `backend/src/main/resources/db/migration/V1_0_5__program_auto_evaluation.sql`。不要删除 MySQL 数据卷升级。
- 教师应在题库中打开程序设计题“配置测试点”，维护标准输入、期望输出、权重。程序设计题没有至少一个测试点时，不能加入新试卷。
- 组卷时测试点被复制到试卷快照表，创建后的试卷不会随着题库测试点修改而变化。
- `JUDGE0_BASE_URL`、`JUDGE0_LANGUAGE_ID_C/CPP/JAVA/PYTHON/CSHARP` 必须按实际部署的 Judge0 实例配置。考试自动评测会对每个学生提交、每个测试点分别创建异步任务；请据学生数量和测试点数量合理扩容执行节点，并配置并发、CPU、墙钟时间、内存和输出上限。
- `PROGRAM_EVALUATION_POLL_DELAY_MS` 默认 2000ms；本版本调度按单后端实例运行。多副本上线前先实现分布式任务领取/锁。
- 目前比较标准输出时会统一换行符并忽略首尾空白，但保留中间空格；不支持特判器/自定义 checker、交互式题目、多文件工程或网络访问。Judge0 禁用提交网络，平台业务服务不会直接运行学生代码。
- CI 构建成功不等于已部署真实 Judge0。学校需用自己的执行节点完成编译运行、超时、内存上限、错误输出、并发和安全测试后再安排正式考试。


## V1.0.6 SQL 自动评测与数据库编程升级
- 全新数据库安装使用更新后的 `backend/src/main/resources/db/schema.sql`。
- 存量数据库请先备份，再执行 `backend/src/main/resources/db/migration/V1_0_6__sql_auto_evaluation.sql`；不要删除任何业务或 MySQL Lab 数据卷来升级。
- SQL 自动评测复用独立 `mysql-lab` MySQL 8.4 容器；确认后端可通过内部网络访问该服务，并配置 `MYSQL_LAB_ADMIN_URL`、`MYSQL_LAB_ADMIN_USERNAME`、`MYSQL_LAB_ADMIN_PASSWORD`。管理凭据只由后端保管，不得放入前端配置。
- 临时账号每个测试点随机生成，权限只授予该测试点独立 schema。执行结束后尽力删除临时 schema 和临时账号。容器资源限制仍需按班级规模和并发量配置。
- 教师在题库 SQL 题的“SQL 测试点”对话框中配置初始化 SQL、验证 SELECT 和期望 JSON 二维数组。验证查询的列顺序与每行数据顺序均参与比较；数值按数值比较，字符串按精确字符串比较。
- 学生脚本支持 `DELIMITER $$`，可创建存储过程/函数、触发器并调用/验证其结果。建议教师为每个功能配置多个独立测试点，避免测试点之间共享状态。
- 默认上限：20个测试点、80条 SQL 语句、50,000 字符/脚本、15秒/测试点。SQL 任务以后台队列处理；本版本调度面向单个后端实例，多副本部署前必须加入任务领取锁/分布式协调。
- 不向学生返回隐藏用例的输入数据、预期结果和实际结果。教师可通过“SQL 提交详情”接口检查每个测试点。
- SQL 用户无服务器级管理、FILE、事件调度和账号授权权限；仍需在学校环境验证查询超时、资源耗尽、权限绕过、清理失败和并发测试。CI 编译通过并不代替沙箱安全验收。

## 命令行运行节点（V1.0 D4）
Compose 启动独立 `command-runner` 容器，通过内部网络只向后端提供 Bash / PowerShell 7 服务。设置独立随机长令牌 `COMMAND_RUNNER_TOKEN`，不可复用 JWT 或 MySQL Lab 密钥。令牌仅存在于后端和运行容器环境变量中，不下发浏览器。

运行容器不发布端口、不挂载宿主机目录/Docker Socket，根文件系统只读。学生脚本以随机非特权 UID 在每测试点独立临时目录运行，出站网络流量被规则阻断，每段脚本最多运行 1–15 秒（单测试点三阶段合计最长 45 秒），并限制 CPU 时间、文件大小、文件描述符、进程数及容器 CPU/内存/PID；结束后清理残留进程和目录。容器并非 VM 级隔离，学校需做真实环境安全评估、攻防和压力测试。

D4 Linux command-runner 支持 Linux Bash / Linux PowerShell 7。D5 增加可选 Windows Server Hyper-V Runner，提供 Windows PowerShell 原生脚本执行；需单独部署 Windows 主机并配置 HTTPS 令牌，Linux Compose 不会自动启动 Windows Runner。存量数据库先备份，再执行 `V1_0_7__command_auto_evaluation.sql`。


## V1.0 D5：Windows Server 原生 PowerShell
Linux Compose 负责业务后端和 Linux command-runner。Windows 原生执行须独立部署 `windows-command-runner`：专用 Windows Server 2022/2025 Hyper-V 主机、封存的 Windows Server guest VHDX、来宾账户和 PowerShell Direct。每个测试点创建一次性 Generation 2 VM 与差分磁盘、删除所有 VM 网卡、经 VMBus 执行脚本，结束后销毁 VM 和差分磁盘。Hyper-V 宿主机服务身份拥有 Hyper-V 管理权限；若课程需要安装/管理 Windows Server 角色，可让专用来宾账户在一次性 VM 内拥有本地管理员权限，但不得授予宿主机权限。

配置后端 `WINDOWS_COMMAND_RUNNER_URL` 和 `WINDOWS_COMMAND_RUNNER_TOKEN`；Windows 主机侧配置 `WINDOWS_RUNNER_TOKEN`、`WINDOWS_RUNNER_BASE_VHDX`、`WINDOWS_RUNNER_WORK_ROOT`、`WINDOWS_RUNNER_GUEST_USER`、`WINDOWS_RUNNER_GUEST_PASSWORD`、`WINDOWS_RUNNER_HTTPS_PREFIX`。证书使用学校内部 CA，后端信任该 CA；防火墙只允许后端 IP 访问。不要将 Windows Runner 部署在域控制器或平台业务服务器。

PowerShell Direct 系统要求见 Microsoft 文档：Windows Server 2016 或更高版本主机/来宾、VM 本地运行、宿主服务身份为 Hyper-V 管理员并提供有效来宾凭据。https://learn.microsoft.com/en-us/windows-server/virtualization/hyper-v/powershell-direct

GitHub Actions Windows job 只验证 PowerShell 语法和静态隔离标记；不能代表已完成 Hyper-V 实机集成。启用 Windows 题型前，学校应测试 VM 创建/删除、VM 无网卡、guest 权限、角色/服务任务、超时回收、宿主机重启、差分盘清理和安全边界。

## V1.0 D5 队列可靠性
PROGRAM、SQL、COMMAND 提交记录新增租约所有者、到期时间、领取次数和最近错误。原子 UPDATE 领取任务，执行中续租；正常处理后释放租约，仍待处理的任务重新入队。实例崩溃时保留租约，租约过期后其他实例接管。SQL/命令评测执行节点临时故障最多自动重试3次。新增迁移 `V1_0_8__evaluation_queue_leases.sql`。多后端环境仍需在学校 MySQL 上开展并发争抢和租约恢复压力测试。

## V1.0 D5 审计与可信代理
审计扩展到题目、试卷、考试发布、学生交卷、人工阅卷与成绩公布；不记录学生源代码、SQL 或命令正文。审计默认记录 TCP 对端地址，不自动信任 X-Forwarded-For。只有部署在可信反向代理后，才设置 `AUDIT_TRUST_FORWARDED_FOR=true`，并确保后端只能由该代理访问。

 
## V1.0 D6 实训任务数据库升级

全新安装请直接使用当前最新版 backend/src/main/resources/db/schema.sql。已有环境必须先备份业务数据库，再执行：

- backend/src/main/resources/db/migration/V1_0_9__practice_tasks_and_process_assessment.sql

此迁移新增 practice_task、practice_task_class、practice_task_submission、practice_task_progress 四张表，不修改既有考试答卷和自动评测表。建议在维护窗口执行迁移，再发布应用新版本。迁移完成后使用教师账号创建草稿任务、分配班级并发布，再使用对应班级学生账号验证过程记录、提交、退回修改和重新提交。过程记录只接受主动填写文本及佐证引用，不会采集键盘、屏幕或其他隐式行为数据；佐证附件并未托管在平台上。
