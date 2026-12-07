
# IntelliJ IDEA 本地导入与运行指南（V1.0 D6）

本工程采用 **Java 21 + Spring Boot 3.5.16 + Maven + MyBatis-Plus + MySQL 8.4 + Vue 3 + TypeScript**。本指南按 Windows 10/11 + IntelliJ IDEA 编写，可在 IDEA 中启动并调试 Spring Boot 后端，前端使用 Vite 开发服务器。

## 一、安装环境

请先安装：
- IntelliJ IDEA（建议使用较新版本，支持 Java 21 和 Maven）。
- JDK 21，并在 IDEA 的 Project SDK 中选择 JDK 21。
- Docker Desktop（使用 Linux containers）和 Docker Compose v2，用于启动 MySQL 8.4、独立 MySQL Lab 和 Linux 命令运行器。
- Node.js 22 LTS（运行 Vue 前端）。
- Maven 3.9+；也可使用 IntelliJ IDEA 自带的 Maven。

## 二、解压与导入 IDEA

1. 将源码 ZIP 解压到英文路径，例如 D:\Projects\zhixue-computer-practice-platform。
2. IDEA 选择 **File → Open**，打开解压后的项目根目录 zhixue-computer-practice-platform。
3. 打开右侧 Maven 工具窗口，点击 **Add Maven Project**，选择 backend/pom.xml；或者在 Project 面板右键该 pom 文件，选择 **Add as Maven Project**。
4. 在 **File → Project Structure → Project** 中设置 Project SDK 为 **JDK 21**，Language Level 选择 21。
5. 等待 Maven 下载依赖完成。后端启动类为 cn.zhixue.platform.ZhixueApplication，文件位于：
   backend/src/main/java/cn/zhixue/platform/ZhixueApplication.java。

> 工程根目录没有聚合 Maven pom；请将 backend/pom.xml 导入为 Maven 工程，前端是独立的 npm 工程。

## 三、准备本地数据库和运行节点

在项目根目录打开 PowerShell：

~~~powershell
Copy-Item .env.example .env
~~~

编辑根目录 .env，至少替换以下变量为自己的强随机值，尤其不要沿用示例密码或密钥：

- DB_PASSWORD
- MYSQL_ROOT_PASSWORD
- JWT_SECRET（至少 32 字节随机值）
- BOOTSTRAP_ADMIN_USERNAME
- BOOTSTRAP_ADMIN_PASSWORD（至少 12 位）
- MYSQL_LAB_ROOT_PASSWORD（与业务库密码不同）
- MYSQL_LAB_CREDENTIAL_SECRET（独立随机密钥）
- COMMAND_RUNNER_TOKEN（独立随机令牌）

启动本地调试所需的基础服务：

~~~powershell
docker compose --env-file .env -f docker-compose.yml -f docker-compose.idea.yml up -d mysql mysql-lab command-runner
docker compose --env-file .env -f docker-compose.yml -f docker-compose.idea.yml ps
~~~

该命令只启动数据库和 Linux 命令执行服务，不启动 Docker 中的 Spring Boot 和 Nginx 前端。IDEA 会运行后端 Java 进程，便于打断点调试。IDEA 专用 Compose 覆盖文件只把 MySQL Lab 和 command-runner 端口绑定到 127.0.0.1，不应将这个开发覆盖文件用于生产部署。

首次使用新数据卷时，业务 MySQL 会自动执行最新版 backend/src/main/resources/db/schema.sql。以前已经有 MySQL 数据卷时，初始化脚本不会自动重跑；升级前先备份数据库，再检查并执行尚未应用的迁移脚本。D6 新增迁移为：

backend/src/main/resources/db/migration/V1_0_9__practice_tasks_and_process_assessment.sql

## 四、配置 IDEA 后端运行项

选择 **Run → Edit Configurations → + → Application**，配置：

- Name：ZhixueApplication
- Main class：cn.zhixue.platform.ZhixueApplication
- Use classpath of module：选择 Maven 导入的 backend 模块。
- JRE：选择 JDK 21。
- Working directory：项目根目录。

将以下环境变量填入 Run Configuration 的 **Environment variables**。将密码/密钥值替换为你在 .env 中设置的实际值：

~~~text
DB_URL=jdbc:mysql://127.0.0.1:3306/zhixue?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
DB_USERNAME=zhixue
DB_PASSWORD=与你的.env中DB_PASSWORD相同
JWT_SECRET=与你的.env中JWT_SECRET相同
BOOTSTRAP_ADMIN_USERNAME=admin
BOOTSTRAP_ADMIN_PASSWORD=与你的.env中BOOTSTRAP_ADMIN_PASSWORD相同
BOOTSTRAP_ADMIN_DISPLAY_NAME=系统管理员
MYSQL_LAB_ADMIN_URL=jdbc:mysql://127.0.0.1:13307/mysql?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
MYSQL_LAB_ADMIN_USERNAME=root
MYSQL_LAB_ADMIN_PASSWORD=与你的.env中MYSQL_LAB_ROOT_PASSWORD相同
MYSQL_LAB_CREDENTIAL_SECRET=与你的.env中MYSQL_LAB_CREDENTIAL_SECRET相同
COMMAND_RUNNER_URL=http://127.0.0.1:18090
COMMAND_RUNNER_TOKEN=与你的.env中COMMAND_RUNNER_TOKEN相同
AUDIT_TRUST_FORWARDED_FOR=false
~~~

点击 **Apply → Run** 启动。启动成功后，在浏览器访问 http://127.0.0.1:8080/api/health，应返回健康检查结果。首次管理员账号使用 Run Configuration 中设置的引导账号密码登录；系统要求修改首次登录密码。

> 不要将真实 .env、运行配置中的密码或令牌提交到 Git。仓库的 .gitignore 已排除 .env、IDEA 配置和构建目录。

## 五、启动 Vue 前端

在 IDEA Terminal 或 PowerShell 中执行：

~~~powershell
cd frontend
npm install
npm run dev
~~~

Vite 默认监听 http://localhost:5173，并将 /api 代理到 http://localhost:8080。浏览器打开 http://localhost:5173 即可访问开发页面。

## 六、完整 Docker 启动方式（不使用 IDEA 调试后端）

若只想一键启动整个系统，可在根目录准备好 .env 后执行：

~~~powershell
docker compose --env-file .env up -d --build
docker compose --env-file .env ps
~~~

前端默认端口为 80，可在 .env 设置 FRONTEND_HOST_PORT；健康检查地址为 http://127.0.0.1:8080/api/health。此模式下 Spring Boot 在 Docker 容器内运行，不是 IDEA 中的调试进程。

## 七、可选执行节点说明

- 程序设计题自动评测需要学校独立部署 Judge0 CE，并按实际 /languages 返回值配置 JUDGE0_LANGUAGE_ID_* 和 JUDGE0_BASE_URL。没有 Judge0 时，平台基础登录、题库、实训任务及人工阅卷仍可运行，但代码题自动运行不可用。
- Windows PowerShell 题需要单独部署 Windows Server Hyper-V Runner，并配置 WINDOWS_COMMAND_RUNNER_URL / WINDOWS_COMMAND_RUNNER_TOKEN；本地 Docker Compose 不会启动 Windows Hyper-V 服务。
- 如果本机不需要 SQL Lab 或 Linux 命令自动评测，可不启动对应执行节点；D6 的教学任务流程本身不依赖 Judge0 或 Windows Hyper-V。

## 八、常见问题

**1. IDEA 提示找不到依赖或 JDK 版本不符**

确认 Maven 导入的是 backend/pom.xml，Project SDK 和 Maven Runner JDK 均为 21，然后在 Maven 工具窗口点击 Reload All Maven Projects。

**2. 启动时报数据库连接失败**

先确认 docker compose ps 中 mysql 为 healthy；核对 Run Configuration 里的 DB_URL、DB_USERNAME、DB_PASSWORD 是否与 .env 一致，确认 3306 端口没有被其他 MySQL 服务占用。

**3. MySQL Lab 连接失败**

确认以 docker-compose.idea.yml 启动了 mysql-lab，并在 IDEA 环境变量中配置 MYSQL_LAB_ADMIN_URL 的 13307 端口，以及正确的实验库 root 密码。

**4. 页面能打开但登录失败**

检查后端是否已启动、浏览器网络请求是否访问 8080，以及是否正确设置了 BOOTSTRAP_ADMIN_USERNAME / BOOTSTRAP_ADMIN_PASSWORD。首次引导管理员仅在数据库首次初始化时创建。

**5. 修改 schema.sql 后数据库没有变化**

MySQL 官方镜像只会在空数据卷首次初始化时执行 docker-entrypoint-initdb.d。已有数据卷不会自动重跑 schema。不要通过删除生产数据卷来升级；请备份后执行对应版本的迁移 SQL。
