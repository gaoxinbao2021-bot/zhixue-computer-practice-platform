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
自动评分覆盖单选、多选、判断、填空；D2 增加程序题 Judge0 隐藏测试点评测，D3 增加 SQL/存储过程/函数/触发器独立 MySQL Lab 自动评测，D4 增加 Bash / PowerShell 7 命令题独立容器自动评测。简答题仍由教师阅卷。代码、SQL 和命令均不在业务容器或业务数据库中执行。
## 在线编程运行（Judge0 适配器）
- `GET /api/code/languages`：返回已配置的语言键和 Judge0 language ID。
- `POST /api/code/submissions`：提交代码，参数为 `language`、`sourceCode`、`stdin`，返回本地 submissionId 和执行节点 token。
- `GET /api/code/submissions/{id}`：查询运行状态、stdout、stderr、编译输出、运行时间和内存。
- `GET /api/code/history`：当前用户最近 100 条运行记录。

此接口使用异步提交和 token 轮询。必须由学校单独部署和安全加固 Judge0 CE，配置执行节点 URL、认证令牌和各语言 ID；语言 ID 不在应用中硬编码。D2 的考试自动评测复用该执行节点，使用试卷快照中的测试点逐一提交判题任务。

## MySQL Lab 独立数据库实训
- `GET /api/mysql-lab/status`：查询独立实验数据库是否配置。
- `GET /api/mysql-lab/current`：获取当前用户的个人实验环境。
- `POST /api/mysql-lab`：创建个人实验环境，body 可传 `{"dataset":"SCHOOL"}` 或 `{"dataset":"EMPTY"}`。
- `POST /api/mysql-lab/{id}/execute`：执行一条 SQL，body 为 `{"sql":"SELECT ..."}`。
- `POST /api/mysql-lab/{id}/reset`：重置个人数据库并恢复初始示例数据。
- `DELETE /api/mysql-lab/{id}`：关闭并删除个人实验数据库。

默认 SCHOOL 数据集含 students、courses、scores 三张关联表。每名用户有独立 schema 和仅对该 schema 授权的数据库账号；密码由服务端 HMAC 派生，不返回浏览器。执行设有 SQL 超时、返回行数和字段长度限制。MySQL Lab 必须使用独立 mysql-lab 服务，严禁指向平台业务数据库。


## 教师考试数据权限
教师角色仅可查看自己创建的考试、查看该考试答卷、进行人工阅卷、公布成绩和查看考试分析；管理员可管理全校考试。学生只能查看自己参加的考试与已公布成绩。

- `GET /api/papers` 和 `GET /api/papers/{id}`：管理员查看全校试卷；教师只能查看本人创建的试卷。教师发布考试时也只能关联本人试卷。

- 题目编辑/停用：管理员可管理全部题目；教师只能修改或停用本人创建的题目。题库检索仍可用于教师从公共可见题目中选题组卷。

## V1.0.3 账号与审计接口
- `GET /api/users/import-template` 下载 Excel 模板；`POST /api/users/import/students` 上传 .xlsx 批量导入。
- `POST /api/users/{id}/reset-password` 管理员重置并获取一次性临时密码；用户首次登录强制改密。
- `POST /api/auth/change-password` 当前用户修改密码，newPassword 至少12位。
- `GET /api/audit-logs?limit=100` 管理员查询最近操作审计，最多500条。

- `GET /api/users/students?classId={id}`：教师只查询本人创建班级的学生；管理员可以查询全校或指定班级学生。班级管理页提供学生花名册。


## V1.0 D2 程序设计题自动评测
- `GET /api/questions/{questionId}/program-test-cases`：题目创建者或管理员查询程序设计题测试点。
- `PUT /api/questions/{questionId}/program-test-cases`：替换测试点，body 为 `{"items":[{"inputText":"1 2\\n","expectedOutput":"3\\n","weight":1,"hidden":true}]}`。最多50个测试点；weight 为正整数；hidden 默认为 true。
- `POST /api/attempts/{attemptId}/program-submissions`：学生在答题过程中提交某个程序题，body 包含 `paperQuestionId`、`language`、`sourceCode`。
- `GET /api/attempts/{attemptId}/program-submissions/latest?paperQuestionId={id}`：恢复答题时获取该题最近一次提交的评测摘要。
- `GET /api/program-submissions/{submissionId}`：提交人查询自己的评测摘要；创建该考试的教师和管理员可查询汇总。

程序题必须先配置至少一个测试点才能组卷。组卷时测试点输入、期望输出、权重及隐藏属性会复制到 `exam_program_test_case`，后续修改题库测试点不会改变已创建试卷的判题标准。每个测试点通过独立 Judge0 异步任务执行；比较规则为统一换行符后忽略输出首尾空白、保留中间空格。按权重将整道题分值分配到各测试点，所有测试点得分之和不超过且精确覆盖题目满分。每次提交状态为 QUEUED/RUNNING/GRADED；完成后自动更新答题记录与答卷最终分数。交卷时若测试任务尚未完成，答卷保持待处理状态，后台完成后自动结算；程序设计题不会进入教师手工评分。

学生 API 仅返回运行状态、通过测试点数量及得分，不返回隐藏测试输入、期望输出、标准输出和执行节点令牌。教师配置接口仅允许题目创建者或管理员操作。新安装执行最新 `schema.sql`；已有数据库升级前先备份并执行 `V1_0_5__program_auto_evaluation.sql`。


## V1.0 D3 SQL 与数据库编程自动评测
- `GET /api/questions/{questionId}/sql-test-cases`：题目创建者或管理员查询 SQL 题测试点。
- `PUT /api/questions/{questionId}/sql-test-cases`：替换 SQL 测试点，body 为 `{"items":[{"setupSql":"CREATE TABLE t(id INT); INSERT INTO t VALUES(1);","validationSql":"SELECT id FROM t ORDER BY id","expectedResultJson":"[[1]]","weight":1,"hidden":true}]}`。最多20个测试点，期望结果必须是 JSON 二维数组。
- `POST /api/attempts/{attemptId}/sql-submissions`：学生提交 SQL 脚本，body 为 `{"paperQuestionId":12,"sourceSql":"SELECT ..."}`。
- `GET /api/attempts/{attemptId}/sql-submissions/latest?paperQuestionId={id}`：恢复答题时读取最近一次评测摘要。
- `GET /api/sql-submissions/{submissionId}`：提交人或该考试教师/管理员查询摘要。
- `GET /api/sql-submissions/{submissionId}/cases`：教师/管理员查看逐测试点结果与标准结果，不对学生开放。

SQL 测试点由初始化脚本、验证 SELECT/WITH 查询、期望结果 JSON、权重和隐藏属性组成。每个测试点都会在独立 MySQL Lab 服务上创建一个全新 schema 和随机临时用户；按顺序执行初始化 SQL、学生 SQL、多列/多行验证查询，最后销毁 schema 和用户。验证结果按行列顺序比较，数字按数值比较（忽略小数位格式差异）。SQL 题必须先配置测试点才能组卷，测试点内容会复制到试卷快照表。

临时用户仅获得该 schema 内 SELECT/INSERT/UPDATE/DELETE、建表/改表/删表、索引、视图查看、创建/执行/修改存储过程与函数、触发器等所需权限；不授予 FILE、全局管理、用户授权、事件调度等权限。学生端只返回提交状态、通过用例数和分数，不返回隐藏测试数据或验证查询结果。脚本支持多条语句及 MySQL 客户端 `DELIMITER` 语法。默认每测试点最多15秒、每脚本最多80条语句、最多20个测试点、最多5万字符；结果集行数和字段长度沿用 MySQL Lab 限制。

存量数据库升级先备份，再执行 `V1_0_6__sql_auto_evaluation.sql`。D3 使用独立 MySQL Lab 服务，务必保持该容器与业务 MySQL 分离，且不要把其 root 凭据传给学生端。

## V1.0 D4 命令行练习自动评测
- `GET/PUT /api/questions/{questionId}/command-test-cases`：题目创建者/管理员查看或替换测试点。字段包括 shell、setupScript、validationScript、expectedOutput、expectedExitCode、weight、hidden、timeoutSeconds。
- `POST /api/attempts/{attemptId}/command-submissions`：学生提交，body：`{"paperQuestionId":12,"sourceCommand":"touch result.txt"}`。
- `GET /api/attempts/{attemptId}/command-submissions/latest?paperQuestionId={id}`：恢复答卷时查询最近状态。
- `GET /api/command-submissions/{submissionId}`：提交人或所属考试教师/管理员查询摘要。
- `GET /api/command-submissions/{submissionId}/cases`：教师/管理员查看详情，学生不可访问隐藏验证输出。

命令题需先配置测试点才可组卷。每测试点在独立临时目录依次执行初始化脚本、学生命令、教师验证脚本；三段分别最多执行配置的 1–15 秒，单测试点总执行时间最多 45 秒。学生命令退出码和验证脚本输出共同决定通过状态。输出统一换行符并忽略首尾空白，内部空格严格比较。按权重评分并异步回写答卷；学生只得到状态、通过数和分数。D4 Linux 容器运行 Bash/PowerShell 7；D5 的 Windows PowerShell 题使用独立 Hyper-V Windows Server 一次性 VM，二者均不在业务宿主机直接执行学生命令。存量数据库升级请备份后执行 `V1_0_7__command_auto_evaluation.sql`。


## V1.0 D5：Windows Server 原生 PowerShell、评测队列和审计
- 命令题 shell 新增 `WINDOWS_POWERSHELL`；教师继续使用命令测试点接口维护测试点。
- Windows 环境必须配置独立的 `WINDOWS_COMMAND_RUNNER_URL` 与 `WINDOWS_COMMAND_RUNNER_TOKEN`。后端按测试点 shell 自动选择 Linux 或 Windows 运行节点。
- Windows Runner 为每个测试点创建一次性 Hyper-V Windows Server VM，移除 VM 网卡，使用 PowerShell Direct over VMBus 执行，并在结束后删除 VM 和差分磁盘。
- 审计查询 `GET /api/audit-logs?limit=100&module=QUESTION&action=QUESTION_UPDATED&actorUserId=1&from=2026-12-01T00:00:00&to=2026-12-31T23:59:59` 支持 module/action/actorUserId/from/to 筛选。
- PROGRAM/SQL/COMMAND 提交表增加 lease_owner、lease_until、evaluation_attempts、last_error；多个后端实例通过原子领取租约、执行续租和过期恢复实现接管。暂时性 SQL/命令执行节点错误最多重试3次。

存量数据库备份后执行 `V1_0_8__evaluation_queue_leases.sql`。
 
## V1.0 D6 教学实训任务与过程性评价
- GET /api/practice-tasks/manage：教师查看本人创建的任务，管理员查看全校任务。
- POST /api/practice-tasks：创建任务草稿；字段包括 courseId、title、description、objectives、rubricText、totalScore、processMaxScore、dueAt 和 classIds。
- PUT /api/practice-tasks/{taskId}：修改草稿任务；发布后不可修改任务定义。
- POST /api/practice-tasks/{taskId}/publish、POST /api/practice-tasks/{taskId}/close：发布或关闭任务。
- GET /api/practice-tasks/assigned：学生查看分配给本人班级的已发布任务。
- GET /api/practice-tasks/{taskId}/my-work：学生读取任务说明、自己的提交状态与过程记录。
- POST /api/practice-tasks/{taskId}/progress：追加 PLAN / PRACTICE / DEBUG / REFLECTION / OTHER 阶段记录；内容最长 2000 字，记录追加后不可修改。
- POST /api/practice-tasks/{taskId}/submit：提交成果和学习反思；至少有一条过程记录才允许提交。
- GET /api/practice-tasks/{taskId}/submissions：任务创建教师/管理员查看提交。
- GET /api/practice-tasks/submissions/{submissionId}/review：查看学生成果和按时间排序的完整过程记录。
- POST /api/practice-tasks/submissions/{submissionId}/grade：提交过程分、成果分与评语；分数不得超过教师预设的两个分项上限。
- POST /api/practice-tasks/submissions/{submissionId}/return：退回成果，学生修改后可再次提交。

权限与规则：教师只能布置给本人管理的班级、查看自己创建任务的学生提交；学生只能访问本人班级已发布的任务与自己的记录。过程日志采用追加式记录；任务截止时间后禁止新增过程日志和提交成果。全校任务范围仅由管理员通过空 classIds 创建。首次部署执行最新 schema.sql；存量数据库先备份后执行 V1_0_9__practice_tasks_and_process_assessment.sql。
