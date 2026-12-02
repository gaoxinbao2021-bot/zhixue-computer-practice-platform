# 部署说明
## 环境要求
Linux x86_64；Docker Engine 和 Docker Compose Plugin；建议从 4 核 CPU、8 GB 内存起步，正式容量需按并发考试、代码运行节点压测确定。

## 首次启动
1. 克隆：`git clone https://github.com/gaoxinbao2021-bot/zhixue-computer-practice-platform.git`
2. 检出开发基线：`git checkout develop/v1.0-foundation`
3. 复制环境变量：`cp .env.example .env`，用密码管理器生成强密码并替换示例值。
4. 启动：`docker compose up -d --build`
5. 检查：`docker compose ps`；`curl http://127.0.0.1:8080/api/health`
6. 使用 .env 中的引导管理员账号调用 `POST /api/auth/login` 登录。

## IntelliJ IDEA 本地开发
- JDK 21 导入 `backend/pom.xml`。
- 本机准备 MySQL 8.4，创建数据库 zhixue 和用户 zhixue。
- 执行 `backend/src/main/resources/db/schema.sql`。
- 设置 DB_URL、DB_USERNAME、DB_PASSWORD、JWT_SECRET、BOOTSTRAP_ADMIN_USERNAME、BOOTSTRAP_ADMIN_PASSWORD 环境变量后运行 ZhixueApplication。

## 考试超时收卷说明
后端默认每 30 秒扫描一次超过个人考试时长或考试结束时间的答卷：客观题按已保存答案评分，程序/SQL/命令/简答题转入人工阅卷。当前调度实现面向单个后端实例；若部署多个后端副本，需先增加分布式锁或数据库行锁保护，避免重复处理。

## 生产上线前置
此仓库当前是第一阶段工程基线，不等于完整生产验收。生产上线前必须完成 HTTPS/Nginx、密码修改/重置、数据权限（班级和课程归属）、审计日志、数据库备份恢复演练、并发压测、完整 Vue 前端、安全测试，以及代码沙箱和 SQL 实验隔离。MySQL init 脚本仅在首次创建空数据卷时运行；已有数据卷升级需使用正式迁移脚本，不可删除生产数据卷。
## 可选在线编程执行服务
在线 IDE 的代码运行适配器通过 Judge0 CE HTTP API 异步提交任务。请在独立 Linux 执行节点部署 Judge0，并按学校安全策略关闭不必要的网络访问、限制 CPU/内存/运行时间/输出大小和并发；不要将执行节点与业务数据库或业务容器共享高权限文件系统。
在平台 `.env` 中设置 `JUDGE0_BASE_URL` 和 `JUDGE0_LANGUAGE_ID_C/CPP/JAVA/PYTHON/CSHARP`。语言 ID 应以所部署 Judge0 实例的 `GET /languages` 实际返回为准。可选设置 `JUDGE0_AUTH_TOKEN` 和资源限制参数。未配置时，在线运行接口返回服务未配置，不会在业务服务器本地执行代码。
