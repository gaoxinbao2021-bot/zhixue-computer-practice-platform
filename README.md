# 智学·计算机专业实训平台

V1.0 学校计算机专业教学实训平台。固定技术基线：**Java 21 + Spring Boot 3.5.16 + MyBatis-Plus + MySQL 8.4 + Vue 3 + TypeScript + Element Plus**。

## 第一阶段工程内容
- JWT 登录、角色权限基础框架、管理员环境变量引导账号
- 班级管理、教师/学生账号创建、学生班级归属
- 课程、综合题库、题目多标签和 AND/OR 检索
- 手动选题组卷、题目快照、考试发布及班级范围
- 学生在线答题、答案保存、客观题自动评分
- 主观/命令/SQL/程序设计题的教师人工阅卷接口
- 成绩公布与基础考试统计
- Vue 工作台基础页面（管理员、教师、学生）
- Docker Compose：MySQL、Redis、Spring Boot、Nginx/Vue 前端
- GitHub Actions：后端 Maven 构建、前端 Vue 构建

## 重要交付边界
此分支是第一阶段工程基线，并非完整生产验收版。编程语言 C/C++/Java/Python/C# 的隔离运行沙箱、MySQL Lab 独立数据库实验和命令终端尚未接通；这些题型当前会进入人工阅卷，不会在业务服务器内直接执行。上线前还需要完成端到端测试、权限数据范围复核、HTTPS、审计、备份恢复和并发压测。

## 文档
- 部署：[docs/DEPLOYMENT.md](docs/DEPLOYMENT.md)
- API：[docs/API.md](docs/API.md)
- 开发状态：[docs/ROADMAP.md](docs/ROADMAP.md)

首次启动前复制 `.env.example` 为 `.env`，替换数据库密码、JWT 密钥和管理员初始密码。