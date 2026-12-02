# API 概览（第一阶段基础版）
所有业务接口使用 JSON。除登录、健康检查和 OpenAPI 文档外，需要携带 `Authorization: Bearer <JWT>`。

## 认证
- `POST /api/auth/login`：用户名密码登录。
- `GET /api/auth/me`：当前用户。
- `GET /api/health`：服务健康检查。

## 班级、课程、标签和题库
- `GET/POST /api/classes`；`PUT /api/classes/{id}`：维护班级。
- `GET /api/users`、`POST /api/users`：管理员维护账号；创建学生时可传 `classId`。


- `GET/POST /api/courses`；`PUT /api/courses/{id}`
- `GET/POST /api/tags`；`PUT/DELETE /api/tags/{id}`
- `GET /api/questions?courseId=&type=&keyword=&tagIds=1,2&tagMode=all|any`
- `POST /api/questions`；`PUT/DELETE /api/questions/{id}`

题目 type：SINGLE_CHOICE、MULTIPLE_CHOICE、TRUE_FALSE、FILL_BLANK、COMMAND、SQL、PROGRAM、SHORT_ANSWER。
客观题 answerJson 使用 JSON：单选 `"A"`，多选 `["A","C"]`，判断 `"true"`；填空可配置纯文本标准答案。

## 组卷与考试
- `POST /api/papers`：手动选题组卷，items 数组内传 questionId、score。
- `GET /api/papers`、`GET /api/papers/{id}`
- `POST /api/exams`：发布考试，配置 startTime、endTime、durationMinutes、maxAttempts、classIds；classIds 为空表示全校开放。
- `GET /api/exams`：学生查询当前可参加考试。
- `POST /api/exams/{id}/start`：开始或恢复考试。
- `POST /api/exams/{id}/save`：自动保存答案。
- `POST /api/exams/{id}/submit`：交卷并自动阅客观题。
- `POST /api/attempts/{id}/grade`：教师对主观题评分；scores/comments 的键为 answerId。
- `POST /api/exams/{id}/publish-scores`：待阅卷和进行中的答卷清零后公布成绩。
- `GET /api/exams/{id}/my-result`：学生查询已公布成绩。
- `GET /api/exams/{id}/analysis`：教师查询基础统计。

## 自动评分边界
当前基础版自动评分覆盖单选、多选、判断和精确匹配填空。命令题、SQL、存储过程/函数/触发器、C/C++/Java/Python/C# 程序题及简答题进入待人工阅卷。真实执行必须部署独立安全沙箱与隔离 MySQL Lab；不得在业务容器中直接执行学生代码或 SQL。
## 在线编程运行（Judge0 适配器）
- `GET /api/code/languages`：返回已配置的语言键和 Judge0 language ID。
- `POST /api/code/submissions`：提交代码，参数为 `language`、`sourceCode`、`stdin`，返回本地 submissionId 和执行节点 token。
- `GET /api/code/submissions/{id}`：查询运行状态、stdout、stderr、编译输出、运行时间和内存。
- `GET /api/code/history`：当前用户最近 100 条运行记录。

此接口使用异步提交和 token 轮询。必须由学校单独部署和安全加固 Judge0 CE，配置执行节点 URL、认证令牌和各语言 ID；语言 ID 不在应用中硬编码。此接口用于交互式运行，暂不等同于考试隐藏测试点自动评分。
