# 智学·计算机专业实训平台

V1.0 工程仓库。技术基线固定为 **Java 21 + Spring Boot 3.5.16 + MyBatis-Plus + MySQL 8.4**，Redis 预留。

## 本次基础工程交付
JWT 登录、课程、题库与多标签、手动组卷、考试发布、学生答题、客观题自动评分、主观题人工阅卷、成绩公布及基础成绩统计；附 MySQL 初始化脚本与 Docker Compose。

**当前限制：** 完整 Vue 前端尚未提交；C/C++/Java/Python/C# 执行沙箱、SQL Lab 与命令隔离执行尚未集成。相关题型暂进入待人工阅卷，不在业务服务器直接执行学生代码。

- 部署：[docs/DEPLOYMENT.md](docs/DEPLOYMENT.md)
- API：[docs/API.md](docs/API.md)
- 状态：[docs/ROADMAP.md](docs/ROADMAP.md)

使用前复制 `.env.example` 为 `.env` 并替换所有示例密码与 JWT 密钥。