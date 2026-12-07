<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from './api'
import * as monaco from 'monaco-editor'
import { DataBoard, Reading, Collection, PriceTag, Files, Calendar, EditPen, Notebook, UserFilled, School, Monitor, Coin } from '@element-plus/icons-vue'

type User = { userId: number; username: string; displayName: string; role: string }
type Course = { id:number; code:string; name:string; description?:string }
type Tag = { id:number; name:string; category?:string; color?:string }
type Question = { id:number; courseId:number; type:string; title:string; content?:string; optionsJson?:string; difficulty:string; defaultScore:number; tagIds:number[] }
type Exam = { id:number; paperId:number; title:string; startTime:string; endTime:string; durationMinutes:number; status:string }
type Attempt = { id:number; examId:number; userId:number; status:string; finalScore:number; objectiveScore:number; submittedAt?:string }
type PaperQuestion = { id:number; questionId:number; sortNo:number; type:string; title:string; content?:string; optionsJson?:string; score:number }
type GradeAnswer = { answerId:number; paperQuestionId:number; title:string; type:string; answerText?:string; maxScore:number; currentScore:number; manualPending:boolean; teacherComment?:string }
type CodeLanguage = { key:string; languageId:string }
type CodeResult = { submissionId:number; status:string; language:string; stdout?:string; stderr?:string; compileOutput?:string; message?:string; time?:number; memory?:number }
type ProgramSubmissionView = { submissionId:number; status:string; language:string; score:number; maxScore:number; passedCases:number; totalCases:number; createdAt:string; updatedAt:string }
type SqlSubmissionView = { submissionId:number; status:string; score:number; maxScore:number; passedCases:number; totalCases:number; createdAt:string; updatedAt:string }
type MysqlLabEnvironment = { id:number; dataset:string; status:string; createdAt:string; lastActiveAt:string }
type MysqlLabResult = { statementType:string; columns:string[]; rows:Record<string,unknown>[]; affectedRows?:number; elapsedMs:number; truncated:boolean }
type PracticeTask = { id:number; courseId:number; courseName:string; title:string; description:string; objectives?:string; rubricText?:string; totalScore:number; processMaxScore:number; dueAt?:string; status:string; classIds:number[]; submissionStatus?:string; score?:number; teacherComment?:string }

const token = ref(sessionStorage.getItem('zhixue_token') || '')
const user = ref<User | null>(null)
const activeMenu = ref('overview')
const loading = ref(false)
const courses = ref<Course[]>([])
const classes = ref<any[]>([])
const classStudents = ref<any[]>([])
const selectedClassId = ref<number | undefined>(undefined)
const tags = ref<Tag[]>([])
const questions = ref<Question[]>([])
const papers = ref<any[]>([])
const exams = ref<Exam[]>([])
const attempts = ref<Attempt[]>([])
const gradingAnswers = ref<GradeAnswer[]>([])
const gradeScores = reactive<Record<number,number>>({})
const selectedAttempt = ref<number | null>(null)
const gradingExamId = ref<number | null>(null)
const currentExam = ref<Exam | null>(null)
const attemptId = ref<number | null>(null)
const examQuestions = ref<PaperQuestion[]>([])
const answers = reactive<Record<number,string>>({})
const programLanguageByQuestion = reactive<Record<number,string>>({})
const programSubmissions = reactive<Record<number,ProgramSubmissionView>>({})
const programPollTimers = new Map<number,ReturnType<typeof setTimeout>>()
const programCaseDialogVisible = ref(false)
const programCaseQuestion = ref<Question | null>(null)
const programCases = ref<any[]>([])
const sqlSubmissions = reactive<Record<number,SqlSubmissionView>>({})
const sqlPollTimers = new Map<number,ReturnType<typeof setTimeout>>()
const sqlCaseDialogVisible = ref(false)
const sqlCaseQuestion = ref<Question | null>(null)
const sqlCases = ref<any[]>([])
const commandSubmissions = reactive<Record<number,any>>({})
const commandPollTimers = new Map<number,ReturnType<typeof setTimeout>>()
const commandCaseDialogVisible = ref(false)
const commandCaseQuestion = ref<Question | null>(null)
const commandCases = ref<any[]>([])
const autosaveStatus = ref('尚未开始作答')
let autoSaveTimer: ReturnType<typeof setTimeout> | undefined
const lastResult = ref<any>(null)
const analysis = ref<any>(null)
const users = ref<any[]>([])
const auditLogs = ref<any[]>([])
const practiceTasks = ref<PracticeTask[]>([])
const selectedPracticeTask = ref<PracticeTask | null>(null)
const practiceSubmissions = ref<any[]>([])
const selectedPracticeWork = ref<any>(null)
const practiceProgress = ref<any[]>([])
const taskForm = reactive({courseId:0,title:'MySQL 数据库综合实训',description:'完成指定数据库设计与编程任务，并提交 SQL 脚本、运行结果和说明。',objectives:'掌握需求分析、表结构设计、SQL 编程与调试。',rubricText:'过程评价：计划完整、操作规范、调试有记录、能解释问题。成果评价：功能正确、结果完整、代码规范。',totalScore:100,processMaxScore:40,dueAt:'',classIds:[] as number[]})
const taskProgressForm = reactive({stage:'PRACTICE',content:'',evidenceReference:''})
const taskSubmitForm = reactive({workContent:'',reflection:''})
const taskGradeForm = reactive({processScore:0,resultScore:0,teacherComment:''})
const passwordDialogVisible = ref(false)
const forcePasswordChange = ref(false)
const passwordForm = reactive({ oldPassword:'', newPassword:'', confirmPassword:'' })
const ideContainer = ref<HTMLDivElement | null>(null)
const runLanguages = ref<CodeLanguage[]>([])
const ideLanguage = ref('c')
const ideSource = ref('#include <stdio.h>\\n\\nint main(void) {\\n    printf(\"Hello, Zhixue!\\\\n\");\\n    return 0;\\n}')
const ideStdin = ref('')
const ideStatus = ref('执行节点尚未连接')
const ideRunning = ref(false)
const codeSubmissionId = ref<number | null>(null)
const codeResult = ref<CodeResult | null>(null)
let ideEditor: monaco.editor.IStandaloneCodeEditor | null = null
let codePollTimer: ReturnType<typeof setTimeout> | undefined
const mysqlLabAvailable = ref(false)
const mysqlLabStatusMessage = ref('正在检查独立实验数据库配置…')
const mysqlLabEnvironment = ref<MysqlLabEnvironment | null>(null)
const mysqlLabDataset = ref('SCHOOL')
const mysqlLabContainer = ref<HTMLDivElement | null>(null)
const mysqlLabSource = ref('SELECT s.student_name, AVG(sc.score) AS avg_score\nFROM students s\nJOIN scores sc ON s.student_id = sc.student_id\nGROUP BY s.student_id, s.student_name\nORDER BY avg_score DESC;')
const mysqlLabResult = ref<MysqlLabResult | null>(null)
const mysqlLabError = ref('')
const mysqlLabRunning = ref(false)
let mysqlLabEditor: monaco.editor.IStandaloneCodeEditor | null = null

const loginForm = reactive({ username:'admin', password:'' })
const courseForm = reactive({ code:'MYSQL-01', name:'MySQL数据库技术', description:'数据库基础与编程实训' })
const classForm = reactive({ classCode:'JSJ-2026-01', className:'计算机1班', gradeName:'2026级' })
const tagForm = reactive({ name:'数据库编程', category:'技能标签', color:'#2878c8' })
const questionForm = reactive({ courseId:0, type:'SINGLE_CHOICE', title:'', content:'', optionsJson:'[{"key":"A","text":"选项A"},{"key":"B","text":"选项B"},{"key":"C","text":"选项C"},{"key":"D","text":"选项D"}]', answerJson:'"A"', analysis:'', difficulty:'MEDIUM', defaultScore:5, tagIds:[] as number[] })
const questionFilter = reactive({ courseId:undefined as number|undefined, type:'', keyword:'', tagIds:[] as number[], tagMode:'any' })
const paperForm = reactive({ title:'MySQL阶段测试', courseId:0, description:'阶段教学测试', questionIds:[] as number[] })
const examForm = reactive({ paperId:0, title:'MySQL阶段测试', startTime:'', endTime:'', durationMinutes:60, maxAttempts:1, publishScores:false, shuffleQuestions:false, classIds:[] as number[] })
const userForm = reactive({ username:'teacher01', password:'', displayName:'任课教师', role:'TEACHER', classId:undefined as number|undefined })


const isTeacher = computed(() => ['ADMIN','TEACHER'].includes(user.value?.role || ''))
const isAdmin = computed(() => user.value?.role === 'ADMIN')
const isStudent = computed(() => user.value?.role === 'STUDENT')
const currentMenuLabel = computed(() => ({
  overview:'工作台', courses:'课程管理', questions:'综合题库', tags:'标签管理',
  papers:'手动组卷', exams:'考试管理', take:'参加考试', grading:'阅卷中心', users:'用户管理', audit:'操作审计', 'online-ide':'在线编程 IDE', 'mysql-lab':'MySQL 数据库实训', practice:'实训任务'
}[activeMenu.value] || '工作台'))

function errorText(error:any) {
  return error?.response?.data?.message || error?.message || '操作失败，请检查服务连接'
}
function notifyError(error:any) { ElMessage.error(errorText(error)) }
function parseOptions(raw?:string) {
  if (!raw) return []
  try { const value=JSON.parse(raw); return Array.isArray(value)?value:[] } catch { return [] }
}
function questionTypeLabel(type:string) {
  return ({SINGLE_CHOICE:'单选题',MULTIPLE_CHOICE:'多选题',TRUE_FALSE:'判断题',FILL_BLANK:'填空题',COMMAND:'命令练习',SQL:'SQL练习',PROGRAM:'程序设计',SHORT_ANSWER:'简答题'} as Record<string,string>)[type] || type
}
async function login() {
  loading.value=true
  try {
    const {data}=await api.post('/auth/login',loginForm)
    token.value=data.token; sessionStorage.setItem('zhixue_token',data.token)
    await loadMe()
    ElMessage.success('登录成功')
  } catch(e) { notifyError(e) } finally { loading.value=false }
}
async function loadMe() {
  try {
    const {data}=await api.get('/auth/me')
    user.value={userId:data.userId,username:data.username,displayName:data.displayName || data.username,role:data.role}
    if(data.mustChangePassword){ forcePasswordChange.value=true; passwordDialogVisible.value=true; return }
    forcePasswordChange.value=false
    activeMenu.value='overview'; await loadOverview()
  } catch(e) { logout(); notifyError(e) }
}
function logout() {
  token.value='';user.value=null;sessionStorage.removeItem('zhixue_token')
  activeMenu.value='overview'
}
async function loadOverview() {
  const tasks=[loadCourses(),loadTags(),loadQuestions()]
  if(isTeacher.value) tasks.push(loadPapers(),loadManagedExams(),loadClasses())
  if(isStudent.value) tasks.push(loadAvailableExams())
  await Promise.allSettled(tasks)
}
async function loadCourses(){const {data}=await api.get('/courses');courses.value=data}
async function loadClasses(){
  const {data}=await api.get('/classes');classes.value=data
  if(selectedClassId.value && !data.some((c:any)=>c.id===selectedClassId.value))selectedClassId.value=undefined
  if(data.length && !selectedClassId.value)selectedClassId.value=data[0].id
}
function onClassRowChange(row:any){selectedClassId.value=row?.id;void loadClassStudents()}
async function loadClassStudents(){
  try{
    const params:any={}
    if(selectedClassId.value)params.classId=selectedClassId.value
    const {data}=await api.get('/users/students',{params})
    classStudents.value=data
  }catch(e){notifyError(e)}
}
async function createClass(){
  try{
    const {data}=await api.post('/classes',classForm)
    ElMessage.success('班级已创建');await loadClasses()
    selectedClassId.value=data.id;await loadClassStudents()
  }catch(e){notifyError(e)}
}
async function loadTags(){const {data}=await api.get('/tags');tags.value=data}
async function loadQuestions(){
  const params:any={tagMode:questionFilter.tagMode}
  if(questionFilter.courseId)params.courseId=questionFilter.courseId
  if(questionFilter.type)params.type=questionFilter.type
  if(questionFilter.keyword)params.keyword=questionFilter.keyword
  if(questionFilter.tagIds.length)params.tagIds=questionFilter.tagIds.join(',')
  const {data}=await api.get('/questions',{params});questions.value=data
}
async function createCourse(){
  try{await api.post('/courses',courseForm);ElMessage.success('课程已创建');await loadCourses()}
  catch(e){notifyError(e)}
}
async function createTag(){
  try{await api.post('/tags',tagForm);ElMessage.success('标签已创建');await loadTags()}
  catch(e){notifyError(e)}
}
async function createQuestion(){
  try{
    if(!questionForm.courseId)throw new Error('请先选择课程')
    JSON.parse(questionForm.optionsJson || 'null')
    JSON.parse(questionForm.answerJson || 'null')
    const {data}=await api.post('/questions',questionForm)
    ElMessage.success('题目已加入题库');questionForm.title='';await loadQuestions()
    if(data.type==='PROGRAM')await openProgramCases(data)
    if(data.type==='SQL')await openSqlCases(data)
    if(data.type==='COMMAND')await openCommandCases(data)
  }catch(e:any){if(e instanceof SyntaxError)ElMessage.error('选项和答案必须填写合法 JSON，例如单选答案填写 "A"（含双引号）');else notifyError(e)}
}
async function openProgramCases(question:Question){
  programCaseQuestion.value=question
  try{
    const {data}=await api.get(`/questions/${question.id}/program-test-cases`)
    programCases.value=(data || []).map((x:any)=>({...x}))
  }catch(e){notifyError(e);programCases.value=[]}
  if(!programCases.value.length)programCases.value=[{inputText:'',expectedOutput:'',weight:1,hidden:true}]
  programCaseDialogVisible.value=true
}
function addProgramCase(){
  programCases.value.push({inputText:'',expectedOutput:'',weight:1,hidden:true})
}
function removeProgramCase(index:number){
  programCases.value.splice(index,1)
}
async function saveProgramCases(){
  if(!programCaseQuestion.value)return
  try{
    if(!programCases.value.length)throw new Error('至少配置一个测试点')
    if(programCases.value.some(x=>x.expectedOutput===undefined || x.expectedOutput===null))throw new Error('请填写每个测试点的期望输出（允许为空字符串）')
    const items=programCases.value.map(x=>({inputText:x.inputText || '',expectedOutput:x.expectedOutput,weight:Number(x.weight || 1),hidden:Boolean(x.hidden)}))
    const {data}=await api.put(`/questions/${programCaseQuestion.value.id}/program-test-cases`,{items})
    programCases.value=data
    programCaseDialogVisible.value=false
    ElMessage.success('程序测试点已保存。新组建的试卷将固定保存这些测试点。')
  }catch(e){notifyError(e)}
}
async function openSqlCases(question:Question){
  sqlCaseQuestion.value=question
  try{
    const {data}=await api.get(`/questions/${question.id}/sql-test-cases`)
    sqlCases.value=(data || []).map((x:any)=>({...x}))
  }catch(e){notifyError(e);sqlCases.value=[]}
  if(!sqlCases.value.length)sqlCases.value=[{setupSql:'',validationSql:'SELECT COUNT(*) AS total FROM demo_table',expectedResultJson:'[[0]]',weight:1,hidden:true}]
  sqlCaseDialogVisible.value=true
}
function addSqlCase(){
  sqlCases.value.push({setupSql:'',validationSql:'SELECT COUNT(*) AS total FROM demo_table',expectedResultJson:'[[0]]',weight:1,hidden:true})
}
function removeSqlCase(index:number){
  sqlCases.value.splice(index,1)
}
async function saveSqlCases(){
  if(!sqlCaseQuestion.value)return
  try{
    if(!sqlCases.value.length)throw new Error('至少配置一个 SQL 测试点')
    const items=sqlCases.value.map(x=>{
      JSON.parse(x.expectedResultJson || '[]')
      return {setupSql:x.setupSql || '',validationSql:x.validationSql,expectedResultJson:x.expectedResultJson,weight:Number(x.weight || 1),hidden:Boolean(x.hidden)}
    })
    const {data}=await api.put(`/questions/${sqlCaseQuestion.value.id}/sql-test-cases`,{items})
    sqlCases.value=data
    sqlCaseDialogVisible.value=false
    ElMessage.success('SQL 测试点已保存。新建试卷时将固定保存测试数据和标准结果。')
  }catch(e:any){if(e instanceof SyntaxError)ElMessage.error('期望结果必须填写合法 JSON 二维数组，例如 [[1,"张三"],[2,"李四"]]');else notifyError(e)}
}

async function openCommandCases(question:Question){
 commandCaseQuestion.value=question
 try{const {data}=await api.get(`/questions/${question.id}/command-test-cases`);commandCases.value=(data||[]).map((x:any)=>({...x}))}catch(e){notifyError(e);commandCases.value=[]}
 if(!commandCases.value.length)commandCases.value=[{shell:'BASH',setupScript:'',validationScript:"test -f result.txt && printf OK || printf MISSING",expectedOutput:'OK',expectedExitCode:0,weight:1,hidden:true,timeoutSeconds:5}]
 commandCaseDialogVisible.value=true
}
function addCommandCase(){commandCases.value.push({shell:'BASH',setupScript:'',validationScript:"test -f result.txt && printf OK || printf MISSING",expectedOutput:'OK',expectedExitCode:0,weight:1,hidden:true,timeoutSeconds:5})}
function removeCommandCase(i:number){commandCases.value.splice(i,1)}
async function saveCommandCases(){
 if(!commandCaseQuestion.value)return
 try{if(!commandCases.value.length)throw new Error('至少配置一个命令测试点')
  for(const x of commandCases.value){if(!String(x.validationScript||'').trim())throw new Error('每个测试点都必须填写验证脚本');if(x.expectedOutput===undefined||x.expectedOutput===null)throw new Error('请填写验证脚本期望输出，可为空字符串')}
  const items=commandCases.value.map(x=>({shell:x.shell,setupScript:x.setupScript||'',validationScript:x.validationScript,expectedOutput:x.expectedOutput,expectedExitCode:Number(x.expectedExitCode??0),weight:Number(x.weight||1),hidden:Boolean(x.hidden),timeoutSeconds:Number(x.timeoutSeconds||5)}))
  const {data}=await api.put(`/questions/${commandCaseQuestion.value.id}/command-test-cases`,{items});commandCases.value=data;commandCaseDialogVisible.value=false;ElMessage.success('命令测试点已保存；新组卷时将固定快照。')
 }catch(e){notifyError(e)}
}
async function loadPapers(){const {data}=await api.get('/papers');papers.value=data}
function onPaperSelectionChange(rows:Question[]){paperForm.questionIds=rows.map(r=>r.id)}
async function createPaper(){
  try{
    if(!paperForm.questionIds.length)throw new Error('请至少选择一道题')
    const selected=questions.value.filter(q=>paperForm.questionIds.includes(q.id))
    const known=new Set(selected.map(q=>q.id))
    if(paperForm.questionIds.some(id=>!known.has(id)))throw new Error('请先检索并加载所有已选题目')
    const items=selected.map(q=>({questionId:q.id,score:q.defaultScore || 5}))
    const {data}=await api.post('/papers',{title:paperForm.title,courseId:paperForm.courseId,description:paperForm.description,items})
    ElMessage.success('试卷创建成功，总分 '+data.totalScore+' 分');paperForm.questionIds=[];await loadPapers()
  }catch(e){notifyError(e)}
}
async function loadManagedExams(){const {data}=await api.get('/exams/manage');exams.value=data}
async function loadAvailableExams(){const {data}=await api.get('/exams');exams.value=data}
async function createExam(){
  try{
    if(!examForm.paperId)throw new Error('请选择试卷')
    await api.post('/exams',{...examForm,startTime:examForm.startTime,endTime:examForm.endTime,classIds:examForm.classIds})
    ElMessage.success('考试已发布');await loadManagedExams()
  }catch(e){notifyError(e)}
}
async function startExam(exam:Exam){
  try{
    const {data}=await api.post(`/exams/${exam.id}/start`)
    currentExam.value=exam;attemptId.value=data.attemptId;examQuestions.value=data.questions
    Object.keys(answers).forEach(k=>delete answers[Number(k)])
    Object.keys(programSubmissions).forEach(k=>delete programSubmissions[Number(k)])
    for(const [key,value] of Object.entries(data.savedAnswers || {})) answers[Number(key)]=String(value)
    autosaveStatus.value=Object.keys(data.savedAnswers || {}).length?'已恢复上次保存的答案':'答题内容将在输入后自动保存'
    activeMenu.value='take'
    const programQuestions=(data.questions || []).filter((q:PaperQuestion)=>q.type==='PROGRAM')
    if(programQuestions.length){
      await loadCodeLanguages()
      for(const q of programQuestions){
        programLanguageByQuestion[q.id]=runLanguages.value[0]?.key || 'c'
        try{
          const latest=await api.get(`/attempts/${data.attemptId}/program-submissions/latest`,{params:{paperQuestionId:q.id}})
          if(latest.data){
            programSubmissions[q.id]=latest.data
            if(!['GRADED','FAILED'].includes(latest.data.status))scheduleProgramPoll(q.id,latest.data.submissionId)
          }
        }catch(e){notifyError(e)}
      }
    }
    Object.keys(sqlSubmissions).forEach(k=>delete sqlSubmissions[Number(k)])
    Object.keys(commandSubmissions).forEach(k=>delete commandSubmissions[Number(k)])
    const sqlQuestions=(data.questions || []).filter((q:PaperQuestion)=>q.type==='SQL')
    for(const q of sqlQuestions){
      try{
        const latest=await api.get(`/attempts/${data.attemptId}/sql-submissions/latest`,{params:{paperQuestionId:q.id}})
        if(latest.data){
          sqlSubmissions[q.id]=latest.data
          if(!['GRADED','FAILED'].includes(latest.data.status))scheduleSqlPoll(q.id,latest.data.submissionId)
        }
      }catch(e){notifyError(e)}
    }
    const commandQuestions=(data.questions || []).filter((q:PaperQuestion)=>q.type==='COMMAND')
    for(const q of commandQuestions){try{const latest=await api.get(`/attempts/${data.attemptId}/command-submissions/latest`,{params:{paperQuestionId:q.id}});if(latest.data){commandSubmissions[q.id]=latest.data;if(!['GRADED','FAILED'].includes(latest.data.status))scheduleCommandPoll(q.id,latest.data.submissionId)}}catch(e){notifyError(e)}}
  }catch(e){notifyError(e)}
}
async function loadQuestionsForAttempt(examId:number){
  const {data}=await api.get(`/exams/${examId}/questions`)
  examQuestions.value=data
}
async function saveExamAnswers(showToast=true){
  if(!currentExam.value || !attemptId.value)return
  try{
    await api.post(`/exams/${currentExam.value.id}/save`,{answers})
    autosaveStatus.value='已自动保存 '+new Date().toLocaleTimeString()
    if(showToast)ElMessage.success('答题内容已保存')
  }catch(e){autosaveStatus.value='保存失败，请检查网络并重试';if(showToast)notifyError(e)}
}
watch(answers,()=>{
  if(!currentExam.value || !attemptId.value)return
  autosaveStatus.value='有未保存的修改…'
  if(autoSaveTimer)clearTimeout(autoSaveTimer)
  autoSaveTimer=setTimeout(()=>saveExamAnswers(false),1200)
},{deep:true})
onBeforeUnmount(()=>{if(autoSaveTimer)clearTimeout(autoSaveTimer);for(const timer of programPollTimers.values())clearTimeout(timer);programPollTimers.clear();for(const timer of sqlPollTimers.values())clearTimeout(timer);sqlPollTimers.clear();for(const timer of commandPollTimers.values())clearTimeout(timer);commandPollTimers.clear();disposeIdeEditor();disposeMysqlLabEditor()})
async function submitExam(){
  if(!currentExam.value)return
  try{
    await ElMessageBox.confirm('确认提交试卷？提交后不能继续修改答案。','交卷确认',{type:'warning'})
    if(autoSaveTimer){clearTimeout(autoSaveTimer);autoSaveTimer=undefined}
    const {data}=await api.post(`/exams/${currentExam.value.id}/submit`,{answers})
    lastResult.value=data;currentExam.value=null;attemptId.value=null
    const waiting=Object.values(programSubmissions).some(x=>!['GRADED','FAILED'].includes(x.status))
      || Object.values(sqlSubmissions).some(x=>!['GRADED','FAILED'].includes(x.status))
      || Object.values(commandSubmissions).some(x=>!['GRADED','FAILED'].includes(x.status))
    ElMessage.success(waiting?'已交卷，程序、SQL 或命令题正在后台自动评测':'已交卷，自动评分完成；如有主观题请等待教师阅卷')
    for(const timer of programPollTimers.values())clearTimeout(timer)
    programPollTimers.clear()
    for(const timer of sqlPollTimers.values())clearTimeout(timer)
    sqlPollTimers.clear()
    for(const timer of commandPollTimers.values())clearTimeout(timer)
    commandPollTimers.clear()
    activeMenu.value='overview'
  }catch(e:any){if(e!=='cancel')notifyError(e)}
}
async function showResult(exam:Exam){
  try{const {data}=await api.get(`/exams/${exam.id}/my-result`);lastResult.value=data;ElMessage.success('成绩：'+data.score+' 分')}
  catch(e){notifyError(e)}
}
async function openGrading(examId:number){gradingExamId.value=examId;await loadAttempts(examId);activeMenu.value='grading'}
async function loadAttempts(examId:number){
  try{const {data}=await api.get(`/exams/${examId}/attempts`);attempts.value=data}
  catch(e){notifyError(e)}
}
async function selectAttempt(id:number){
  selectedAttempt.value=id
  try{
    const {data}=await api.get(`/attempts/${id}/answers`)
    gradingAnswers.value=data.filter((a:GradeAnswer)=>a.manualPending && !['PROGRAM','SQL','COMMAND'].includes(a.type))
    Object.keys(gradeScores).forEach(k=>delete gradeScores[Number(k)])
    for(const answer of gradingAnswers.value) gradeScores[answer.answerId]=answer.currentScore || 0
  }catch(e){notifyError(e)}
}
async function submitGrade(){
  if(!selectedAttempt.value)return
  try{
    const scores:Record<number,number>={}
    const comments:Record<number,string>={}
    for(const a of gradingAnswers.value){
      scores[a.answerId]=Number(gradeScores[a.answerId] ?? 0)
      comments[a.answerId]=a.teacherComment || ''
    }
    await api.post(`/attempts/${selectedAttempt.value}/grade`,{scores,comments})
    ElMessage.success('阅卷评分已保存');gradingAnswers.value=[]
  }catch(e){notifyError(e)}
}
async function publishScores(examId:number){
  try{await ElMessageBox.confirm('成绩公布后，学生可以查看个人成绩。确定公布吗？','公布成绩');await api.post(`/exams/${examId}/publish-scores`);ElMessage.success('成绩已公布');await loadManagedExams()}
  catch(e:any){if(e!=='cancel')notifyError(e)}
}
async function loadAnalysis(examId:number){
  try{const {data}=await api.get(`/exams/${examId}/analysis`);analysis.value=data}
  catch(e){notifyError(e)}
}
async function loadUsers(){try{const {data}=await api.get('/users');users.value=data}catch(e){notifyError(e)}}
async function createUser(){
  try{
    const {data}=await api.post('/users',userForm)
    const initialPassword=userForm.password
    userForm.password=''
    await loadUsers()
    await ElMessageBox.alert(`用户名：${data.username}\n初始密码：${initialPassword}\\n首次登录必须修改密码。请通过安全渠道交付。`,'账号创建成功',{confirmButtonText:'我已安全保存'})
  }catch(e){notifyError(e)}
}
async function resetUserPassword(row:any){
  try{
    await ElMessageBox.confirm(`确定重置 ${row.username} 的密码吗？旧密码将立即失效。`,'重置密码',{type:'warning'})
    const {data}=await api.post(`/users/${row.id}/reset-password`)
    await ElMessageBox.alert(`用户名：${data.username}\n临时密码：${data.temporaryPassword}\\n该密码仅显示一次，用户首次登录必须修改。`,'临时密码已生成',{confirmButtonText:'已安全保存'})
    await loadUsers()
  }catch(e:any){if(e!=='cancel')notifyError(e)}
}
async function downloadStudentTemplate(){
  try{
    const {data}=await api.get('/users/import-template',{responseType:'blob'})
    const url=URL.createObjectURL(data);const a=document.createElement('a')
    a.href=url;a.download='student-import-template.xlsx';a.click();URL.revokeObjectURL(url)
  }catch(e){notifyError(e)}
}
async function importStudents(upload:any){
  const file=upload?.raw || upload
  if(!file)return
  try{
    const form=new FormData();form.append('file',file)
    const {data}=await api.post('/users/import/students',form)
    const credentials=(data.imported || []).map((x:any)=>`${x.username} / ${x.initialPassword}（${x.className}）`)
    const errors=(data.errors || []).join('\n')
    const message=[`成功导入：${data.importedCount} 人`,credentials.length?'初始账号密码（仅显示本次，请立即安全保存）：':'',...credentials,errors?'导入失败行：':'',errors].filter(Boolean).join('\n')
    await ElMessageBox.alert(message,'Excel 导入结果',{confirmButtonText:'已安全保存凭据',type:data.importedCount?'success':'warning'})
    await loadUsers()
  }catch(e){notifyError(e)}
}
async function loadAudit(){
  try{const {data}=await api.get('/audit-logs',{params:{limit:200}});auditLogs.value=data}
  catch(e){notifyError(e)}
}
function openPasswordChange(force=false){
  forcePasswordChange.value=force
  passwordForm.oldPassword='';passwordForm.newPassword='';passwordForm.confirmPassword=''
  passwordDialogVisible.value=true
}
async function submitPasswordChange(){
  if(passwordForm.newPassword.length<12){ElMessage.warning('新密码至少12位');return}
  if(passwordForm.newPassword!==passwordForm.confirmPassword){ElMessage.warning('两次输入的新密码不一致');return}
  try{
    const {data}=await api.post('/auth/change-password',{oldPassword:passwordForm.oldPassword,newPassword:passwordForm.newPassword})
    token.value=data.token;sessionStorage.setItem('zhixue_token',data.token)
    passwordDialogVisible.value=false;forcePasswordChange.value=false
    passwordForm.oldPassword='';passwordForm.newPassword='';passwordForm.confirmPassword=''
    ElMessage.success('密码修改成功')
    await loadMe()
  }catch(e){notifyError(e)}
}
async function loadCodeLanguages(){
  try{
    const {data}=await api.get('/code/languages')
    runLanguages.value=data
    if(data.length && !data.some((x:CodeLanguage)=>x.key===ideLanguage.value)) changeIdeLanguage(data[0].key)
    if(!data.length) ideStatus.value='执行节点尚未配置语言 ID，请联系管理员'
  }catch(e){ideStatus.value=errorText(e);notifyError(e)}
}
const codeSamples:Record<string,string>={
  c:'#include <stdio.h>\\n\\nint main(void) {\\n    int a, b;\\n    if (scanf("%d %d", &a, &b) != 2) return 0;\\n    printf("%d\\\\n", a + b);\\n    return 0;\\n}',
  cpp:'#include <iostream>\\nusing namespace std;\\n\\nint main() {\\n    int a, b;\\n    if (!(cin >> a >> b)) return 0;\\n    cout << a + b << endl;\\n    return 0;\\n}',
  java:'import java.util.Scanner;\\n\\npublic class Main {\\n    public static void main(String[] args) {\\n        Scanner in = new Scanner(System.in);\\n        int a = in.nextInt();\\n        int b = in.nextInt();\\n        System.out.println(a + b);\\n    }\\n}',
  python:'a, b = map(int, input().split())\\nprint(a + b)\\n',
  csharp:'using System;\\n\\nclass Program {\\n    static void Main() {\\n        var parts = Console.ReadLine()!.Split();\\n        int a = int.Parse(parts[0]);\\n        int b = int.Parse(parts[1]);\\n        Console.WriteLine(a + b);\\n    }\\n}'
}
function mountIdeEditor(){
  if(!ideContainer.value || ideEditor)return
  ideEditor=monaco.editor.create(ideContainer.value,{
    value:ideSource.value,
    language:ideLanguage.value,
    theme:'vs-dark',
    automaticLayout:true,
    fontSize:14,
    lineHeight:22,
    tabSize:4,
    minimap:{enabled:false},
    scrollBeyondLastLine:false,
    fontFamily:'Cascadia Code, Consolas, monospace',
    wordWrap:'on',
    roundedSelection:false,
    readOnly:false
  })
  ideEditor.onDidChangeModelContent(()=>{ideSource.value=ideEditor?.getValue() || ''})
}
function disposeIdeEditor(){
  if(ideEditor){ideSource.value=ideEditor.getValue();ideEditor.dispose();ideEditor=null}
  if(codePollTimer){clearTimeout(codePollTimer);codePollTimer=undefined}
}
function mountMysqlLabEditor(){
  if(!mysqlLabContainer.value || mysqlLabEditor || !mysqlLabEnvironment.value)return
  mysqlLabEditor=monaco.editor.create(mysqlLabContainer.value,{
    value:mysqlLabSource.value,language:'sql',theme:'vs-dark',automaticLayout:true,
    fontSize:14,lineHeight:22,tabSize:4,minimap:{enabled:false},scrollBeyondLastLine:false,
    fontFamily:'Cascadia Code, Consolas, monospace',wordWrap:'on'
  })
  mysqlLabEditor.onDidChangeModelContent(()=>{mysqlLabSource.value=mysqlLabEditor?.getValue() || ''})
}
function disposeMysqlLabEditor(){
  if(mysqlLabEditor){mysqlLabSource.value=mysqlLabEditor.getValue();mysqlLabEditor.dispose();mysqlLabEditor=null}
}
async function openMysqlLab(){
  try{
    const responses=await Promise.all([api.get('/mysql-lab/status'),api.get('/mysql-lab/current')])
    mysqlLabAvailable.value=Boolean(responses[0].data.available)
    mysqlLabEnvironment.value=responses[1].data || null
    mysqlLabStatusMessage.value=mysqlLabAvailable.value
      ? (mysqlLabEnvironment.value?'个人隔离数据库已就绪':'独立实验数据库已配置，可创建个人实验环境')
      : '学校尚未配置独立 MySQL Lab 服务，请联系管理员'
    if(mysqlLabEnvironment.value){await nextTick();mountMysqlLabEditor()}
  }catch(e){mysqlLabAvailable.value=false;mysqlLabStatusMessage.value=errorText(e);notifyError(e)}
}
async function createMysqlLab(){
  try{
    mysqlLabRunning.value=true
    const {data}=await api.post('/mysql-lab',{dataset:mysqlLabDataset.value})
    mysqlLabEnvironment.value=data;mysqlLabResult.value=null;mysqlLabError.value=''
    ElMessage.success('个人隔离数据库已创建')
    await nextTick();mountMysqlLabEditor()
  }catch(e){notifyError(e)}finally{mysqlLabRunning.value=false}
}
async function executeMysqlLab(){
  if(!mysqlLabEnvironment.value || !mysqlLabEditor)return
  mysqlLabRunning.value=true;mysqlLabError.value='';mysqlLabResult.value=null
  try{
    const {data}=await api.post('/mysql-lab/' + mysqlLabEnvironment.value.id + '/execute',{sql:mysqlLabEditor.getValue()})
    mysqlLabResult.value=data
  }catch(e){mysqlLabError.value=errorText(e);notifyError(e)}
  finally{mysqlLabRunning.value=false}
}
async function resetMysqlLab(){
  if(!mysqlLabEnvironment.value)return
  try{
    await ElMessageBox.confirm('重置将删除当前个人实验数据库中的所有表、视图、过程、函数和数据，并恢复所选示例数据。','重置实验环境',{type:'warning'})
    mysqlLabRunning.value=true
    const {data}=await api.post('/mysql-lab/' + mysqlLabEnvironment.value.id + '/reset')
    mysqlLabEnvironment.value=data;mysqlLabResult.value=null;mysqlLabError.value=''
    ElMessage.success('实验数据库已重置')
  }catch(e:any){if(e!=='cancel')notifyError(e)}finally{mysqlLabRunning.value=false}
}
async function closeMysqlLab(){
  if(!mysqlLabEnvironment.value)return
  try{
    await ElMessageBox.confirm('关闭后将删除个人实验数据库及其数据，且不能恢复。','关闭实验环境',{type:'warning'})
    await api.delete('/mysql-lab/' + mysqlLabEnvironment.value.id)
    disposeMysqlLabEditor();mysqlLabEnvironment.value=null;mysqlLabResult.value=null
    ElMessage.success('实验环境已关闭')
  }catch(e:any){if(e!=='cancel')notifyError(e)}
}
async function openIde(){
  await loadCodeLanguages()
  await nextTick()
  mountIdeEditor()
}
function changeIdeLanguage(language:string){
  ideLanguage.value=language
  if(ideEditor){
    const model=ideEditor.getModel()
    if(model)monaco.editor.setModelLanguage(model,language)
    ideSource.value=codeSamples[language] || ''
    ideEditor.setValue(ideSource.value)
  }else ideSource.value=codeSamples[language] || ''
}
async function submitSqlCode(question:PaperQuestion){
  if(!attemptId.value)return
  const sourceSql=answers[question.id] || ''
  if(!sourceSql.trim()){ElMessage.warning('请先编写 SQL 脚本');return}
  try{
    const {data}=await api.post(`/attempts/${attemptId.value}/sql-submissions`,{paperQuestionId:question.id,sourceSql})
    sqlSubmissions[question.id]=data
    ElMessage.success('SQL 已提交，后台正在创建独立数据库并执行测试点')
    if(!['GRADED','FAILED'].includes(data.status))scheduleSqlPoll(question.id,data.submissionId)
  }catch(e){notifyError(e)}
}
function scheduleSqlPoll(questionId:number,submissionId:number){
  const old=sqlPollTimers.get(questionId)
  if(old)clearTimeout(old)
  const timer=setTimeout(()=>{void refreshSqlSubmission(questionId,submissionId)},1500)
  sqlPollTimers.set(questionId,timer)
}
async function refreshSqlSubmission(questionId:number,submissionId:number){
  try{
    const {data}=await api.get(`/sql-submissions/${submissionId}`)
    sqlSubmissions[questionId]=data
    if(!['GRADED','FAILED'].includes(data.status))scheduleSqlPoll(questionId,submissionId)
    else sqlPollTimers.delete(questionId)
  }catch(e){notifyError(e);sqlPollTimers.delete(questionId)}
}

async function submitCommandCode(q:PaperQuestion){if(!attemptId.value)return;const sourceCommand=answers[q.id]||'';if(!sourceCommand.trim()){ElMessage.warning('请先输入命令或脚本');return}
 try{const {data}=await api.post(`/attempts/${attemptId.value}/command-submissions`,{paperQuestionId:q.id,sourceCommand});commandSubmissions[q.id]=data;ElMessage.success('命令已提交，独立运行节点评测中');if(!['GRADED','FAILED'].includes(data.status))scheduleCommandPoll(q.id,data.submissionId)}catch(e){notifyError(e)}}
function scheduleCommandPoll(qid:number,id:number){const old=commandPollTimers.get(qid);if(old)clearTimeout(old);const t=setTimeout(()=>{void refreshCommandSubmission(qid,id)},1500);commandPollTimers.set(qid,t)}
async function refreshCommandSubmission(qid:number,id:number){try{const {data}=await api.get(`/command-submissions/${id}`);commandSubmissions[qid]=data;if(!['GRADED','FAILED'].includes(data.status))scheduleCommandPoll(qid,id);else commandPollTimers.delete(qid)}catch(e){notifyError(e);commandPollTimers.delete(qid)}}
async function submitProgramCode(question:PaperQuestion){
  if(!attemptId.value)return
  const language=programLanguageByQuestion[question.id] || runLanguages.value[0]?.key
  const sourceCode=answers[question.id] || ''
  if(!runLanguages.value.length){ElMessage.warning('学校尚未配置在线执行节点，请联系管理员');return}
  if(!sourceCode.trim()){ElMessage.warning('请先编写程序代码');return}
  try{
    const {data}=await api.post(`/attempts/${attemptId.value}/program-submissions`,{paperQuestionId:question.id,language,sourceCode})
    programSubmissions[question.id]=data
    ElMessage.success('代码已提交，后台正在按隐藏测试点自动评测')
    if(!['GRADED','FAILED'].includes(data.status))scheduleProgramPoll(question.id,data.submissionId)
  }catch(e){notifyError(e)}
}
function scheduleProgramPoll(questionId:number,submissionId:number){
  const old=programPollTimers.get(questionId)
  if(old)clearTimeout(old)
  const timer=setTimeout(()=>{void refreshProgramSubmission(questionId,submissionId)},1500)
  programPollTimers.set(questionId,timer)
}
async function refreshProgramSubmission(questionId:number,submissionId:number){
  try{
    const {data}=await api.get(`/program-submissions/${submissionId}`)
    programSubmissions[questionId]=data
    if(!['GRADED','FAILED'].includes(data.status))scheduleProgramPoll(questionId,submissionId)
  }catch(e){notifyError(e);programPollTimers.delete(questionId)}
}
async function runCode(){
  if(!runLanguages.value.some(x=>x.key===ideLanguage.value)){
    ElMessage.warning('当前语言尚未在学校的 Judge0 执行节点配置')
    return
  }
  try{
    ideRunning.value=true;codeResult.value=null;ideStatus.value='正在提交代码…'
    const {data}=await api.post('/code/submissions',{language:ideLanguage.value,sourceCode:ideEditor?.getValue() ?? ideSource.value,stdin:ideStdin.value})
    codeSubmissionId.value=data.submissionId
    ideStatus.value='代码已提交，等待编译运行…'
    scheduleCodePoll()
  }catch(e){ideRunning.value=false;ideStatus.value=errorText(e);notifyError(e)}
}
function scheduleCodePoll(){
  if(codePollTimer)clearTimeout(codePollTimer)
  codePollTimer=setTimeout(()=>{void refreshCodeResult(true)},1200)
}
async function refreshCodeResult(continuePolling=false){
  if(!codeSubmissionId.value)return
  try{
    const {data}=await api.get(`/code/submissions/${codeSubmissionId.value}`)
    codeResult.value=data;ideStatus.value=data.status
    const pending=['QUEUED','PROCESSING','IN QUEUE','IN_QUEUE'].includes((data.status || '').toUpperCase())
    if(pending && continuePolling){scheduleCodePoll();return}
    ideRunning.value=pending
  }catch(e){ideStatus.value=errorText(e);ideRunning.value=false;if(continuePolling)notifyError(e)}
}
async function loadPracticeTasks(){
  try{const path=isStudent.value?'/practice-tasks/assigned':'/practice-tasks/manage';const {data}=await api.get(path);practiceTasks.value=data || []}
  catch(e){notifyError(e)}
}
function taskStageLabel(stage:string){return ({PLAN:'计划',PRACTICE:'实操',DEBUG:'调试',REFLECTION:'反思',OTHER:'其他'} as Record<string,string>)[stage] || stage}
async function createPracticeTask(){
  try{if(!taskForm.courseId)throw new Error('请选择所属课程');if(taskForm.processMaxScore>taskForm.totalScore)throw new Error('过程分上限不能超过任务总分')
    await api.post('/practice-tasks',{...taskForm,dueAt:taskForm.dueAt || null,classIds:taskForm.classIds})
    ElMessage.success('实训任务草稿已创建');taskForm.title='';await loadPracticeTasks()
  }catch(e){notifyError(e)}
}
async function publishPracticeTask(task:PracticeTask){try{await api.post(\`/practice-tasks/\${task.id}/publish\`);ElMessage.success('任务已发布');await loadPracticeTasks()}catch(e){notifyError(e)}}
async function closePracticeTask(task:PracticeTask){try{await api.post(\`/practice-tasks/\${task.id}/close\`);ElMessage.success('任务已关闭');await loadPracticeTasks()}catch(e){notifyError(e)}}
async function openStudentPracticeTask(task:PracticeTask){
  try{const {data}=await api.get(\`/practice-tasks/\${task.id}/my-work\`);selectedPracticeTask.value=data.task;practiceProgress.value=data.progress || []
    selectedPracticeWork.value=data.submission;taskSubmitForm.workContent=data.submission?.workContent || '';taskSubmitForm.reflection=data.submission?.reflection || ''
  }catch(e){notifyError(e)}
}
async function addPracticeProgress(){
  if(!selectedPracticeTask.value)return
  try{await api.post(\`/practice-tasks/\${selectedPracticeTask.value.id}/progress\`,taskProgressForm);taskProgressForm.content='';taskProgressForm.evidenceReference=''
    await openStudentPracticeTask(selectedPracticeTask.value);ElMessage.success('学习过程记录已保存')
  }catch(e){notifyError(e)}
}
async function submitPracticeWork(){
  if(!selectedPracticeTask.value)return
  try{await api.post(\`/practice-tasks/\${selectedPracticeTask.value.id}/submit\`,taskSubmitForm);await openStudentPracticeTask(selectedPracticeTask.value);await loadPracticeTasks();ElMessage.success('实训成果已提交，等待教师评价')}
  catch(e){notifyError(e)}
}
async function openPracticeSubmissions(task:PracticeTask){
  selectedPracticeTask.value=task;selectedPracticeWork.value=null
  try{const {data}=await api.get(\`/practice-tasks/\${task.id}/submissions\`);practiceSubmissions.value=data || []}catch(e){notifyError(e)}
}
async function openPracticeReview(row:any){
  try{const {data}=await api.get(\`/practice-tasks/submissions/\${row.id}/review\`);selectedPracticeWork.value=data;practiceProgress.value=data.progress || []
    taskGradeForm.processScore=data.submission.processScore || 0;taskGradeForm.resultScore=data.submission.resultScore || 0;taskGradeForm.teacherComment=data.submission.teacherComment || ''
  }catch(e){notifyError(e)}
}
async function gradePracticeWork(){
  if(!selectedPracticeWork.value)return
  try{await api.post(\`/practice-tasks/submissions/\${selectedPracticeWork.value.submission.id}/grade\`,taskGradeForm);ElMessage.success('过程与成果评价已保存');await loadPracticeTasks()
    if(selectedPracticeTask.value)await openPracticeSubmissions(selectedPracticeTask.value);selectedPracticeWork.value=null
  }catch(e){notifyError(e)}
}
async function returnPracticeWork(){
  if(!selectedPracticeWork.value)return
  try{await api.post(\`/practice-tasks/submissions/\${selectedPracticeWork.value.submission.id}/return\`,{teacherComment:taskGradeForm.teacherComment});ElMessage.success('已退回学生修改');await loadPracticeTasks()
    if(selectedPracticeTask.value)await openPracticeSubmissions(selectedPracticeTask.value);selectedPracticeWork.value=null
  }catch(e){notifyError(e)}
}
async function onMenu(key:string){
  activeMenu.value=key
  if(key==='courses')loadCourses()
  if(key==='classes'){await loadClasses();await loadClassStudents()}
  if(key==='tags')loadTags()
  if(key==='questions'){loadCourses();loadTags();loadQuestions()}
  if(key==='papers'){loadCourses();loadQuestions();loadPapers()}
  if(key==='exams'){loadPapers();loadManagedExams()}
  if(key==='practice'){loadCourses();loadClasses();void loadPracticeTasks();selectedPracticeTask.value=null;selectedPracticeWork.value=null}
  if(key==='take')loadAvailableExams()
  if(key==='users'){loadUsers();loadClasses()}
  if(key==='audit')loadAudit()
  if(key==='online-ide'){disposeMysqlLabEditor();void openIde()}
  else disposeIdeEditor()
  if(key==='mysql-lab'){void openMysqlLab()}
  else disposeMysqlLabEditor()
}
onMounted(()=>{if(token.value)loadMe()})
</script>

<template>
  <div v-if="!user" class="login-shell">
    <div class="login-brand">
      <div class="brand-mark">智</div>
      <div><div class="brand-title">智学 · 计算机专业实训平台</div><div class="brand-sub">IT Learning & Practice Platform</div></div>
    </div>
    <el-card class="login-card" shadow="always">
      <h1>欢迎登录</h1><p class="muted">面向计算机专业教学与实训的综合平台</p>
      <el-form label-position="top" @submit.prevent="login">
        <el-form-item label="用户名"><el-input v-model="loginForm.username" size="large" autocomplete="username" placeholder="请输入用户名"/></el-form-item>
        <el-form-item label="密码"><el-input v-model="loginForm.password" type="password" size="large" show-password autocomplete="current-password" placeholder="请输入密码" @keyup.enter="login"/></el-form-item>
        <el-button type="primary" size="large" class="full" :loading="loading" @click="login">登录系统</el-button>
      </el-form>
      <div class="login-hint">管理员账号由部署时的 BOOTSTRAP_ADMIN_USERNAME / PASSWORD 初始化。</div>
    </el-card>
    <div class="login-foot">© 智学计算机专业实训平台 · V1.0</div>
  </div>

  <el-container v-else class="app-shell">
    <el-aside width="242px" class="sidebar">
      <div class="sidebar-brand"><div class="brand-mark small">智</div><div><b>智学实训平台</b><small>COMPUTER PRACTICE</small></div></div>
      <div class="side-caption">工作空间</div>
      <el-menu :default-active="activeMenu" class="side-menu" @select="onMenu">
        <el-menu-item index="overview"><el-icon><DataBoard/></el-icon><span>工作台</span></el-menu-item>
        <template v-if="isTeacher">
          <div class="side-caption">教学资源</div>
          <el-menu-item index="classes"><el-icon><School/></el-icon><span>班级管理</span></el-menu-item>
          <el-menu-item index="courses"><el-icon><Reading/></el-icon><span>课程管理</span></el-menu-item>
          <el-menu-item index="questions"><el-icon><Collection/></el-icon><span>综合题库</span></el-menu-item>
          <el-menu-item index="tags"><el-icon><PriceTag/></el-icon><span>标签管理</span></el-menu-item>
          <el-menu-item index="papers"><el-icon><Files/></el-icon><span>手动组卷</span></el-menu-item>
          <el-menu-item index="exams"><el-icon><Calendar/></el-icon><span>考试管理</span></el-menu-item>
          <el-menu-item index="practice"><el-icon><Notebook/></el-icon><span>实训任务</span></el-menu-item>
          <el-menu-item index="grading"><el-icon><EditPen/></el-icon><span>阅卷中心</span></el-menu-item>
          <el-menu-item index="online-ide"><el-icon><Monitor/></el-icon><span>在线编程 IDE</span></el-menu-item>
          <el-menu-item index="mysql-lab"><el-icon><Coin/></el-icon><span>MySQL 数据库实训</span></el-menu-item>
          

</template>
        <template v-if="isStudent">
          <div class="side-caption">学生学习</div>
          <el-menu-item index="practice"><el-icon><Notebook/></el-icon><span>实训任务</span></el-menu-item>
          <el-menu-item index="take"><el-icon><Notebook/></el-icon><span>参加考试</span></el-menu-item>
          <el-menu-item index="online-ide"><el-icon><Monitor/></el-icon><span>在线编程 IDE</span></el-menu-item>
          <el-menu-item index="mysql-lab"><el-icon><Coin/></el-icon><span>MySQL 数据库实训</span></el-menu-item>
        </template>
        <template v-if="isAdmin">
          <div class="side-caption">系统管理</div>
          <el-menu-item index="users"><el-icon><UserFilled/></el-icon><span>用户管理</span></el-menu-item>
          <el-menu-item index="audit"><el-icon><Files/></el-icon><span>操作审计</span></el-menu-item>
        </template>
      </el-menu>
      <div class="sidebar-bottom"><div class="server-dot"></div><span>平台服务已连接</span><small>Spring Boot 3.5.16</small></div>
    </el-aside>

    <el-container>
      <el-header class="topbar">
        <div><span class="breadcrumb-muted">智学平台</span><span class="breadcrumb-sep">/</span><b>{{ currentMenuLabel }}</b></div>
        <div class="user-area"><el-avatar :size="32">{{ user.displayName.slice(0,1) }}</el-avatar><div><b>{{ user.displayName }}</b><small>{{ user.role }}</small></div><el-button text @click="openPasswordChange(false)">修改密码</el-button><el-button text @click="logout">退出登录</el-button></div>
      </el-header>
      <el-main class="main-content">
        <section v-if="activeMenu==='overview'">
          <div class="page-heading"><div><h1>工作台</h1><p>欢迎回来，{{ user.displayName }}。今天也来完成专业能力训练吧。</p></div><el-tag type="success" effect="light">系统运行中</el-tag></div>
          <div class="welcome-banner"><div><span class="banner-label">ZHIXUE LEARNING PLATFORM</span><h2>让每一次练习，都成为专业能力的积累。</h2><p>题库 · 编程实训 · MySQL Lab · 在线考试</p></div><div class="banner-art">⌘</div></div>
          <el-row :gutter="16" class="stat-row">
            <el-col :span="8"><el-card shadow="never" class="stat-card"><div class="stat-label">课程数量</div><div class="stat-value">{{ courses.length }}</div><div class="stat-note">已建立课程资源</div></el-card></el-col>
            <el-col :span="8"><el-card shadow="never" class="stat-card"><div class="stat-label">题库题目</div><div class="stat-value">{{ questions.length }}</div><div class="stat-note">当前加载的题目</div></el-card></el-col>
            <el-col :span="8"><el-card shadow="never" class="stat-card"><div class="stat-label">{{ isStudent?'可参加考试':'已创建试卷' }}</div><div class="stat-value">{{ isStudent?exams.length:papers.length }}</div><div class="stat-note">平台业务数据</div></el-card></el-col>
          </el-row>
          <div class="section-title">快捷入口</div>
          <el-row :gutter="16">
            <el-col :span="8" v-if="isTeacher"><el-card shadow="hover" class="shortcut" @click="onMenu('questions')"><el-icon><Collection/></el-icon><b>题库管理</b><span>建设和维护专业题库</span></el-card></el-col>
            <el-col :span="8" v-if="isTeacher"><el-card shadow="hover" class="shortcut" @click="onMenu('papers')"><el-icon><Files/></el-icon><b>手动组卷</b><span>从题库选择题目创建试卷</span></el-card></el-col>
            <el-col :span="8" v-if="isTeacher"><el-card shadow="hover" class="shortcut" @click="onMenu('exams')"><el-icon><Calendar/></el-icon><b>考试发布</b><span>安排考试并查看成绩</span></el-card></el-col>
            <el-col :span="8" v-if="isStudent"><el-card shadow="hover" class="shortcut" @click="onMenu('take')"><el-icon><Notebook/></el-icon><b>参加考试</b><span>查看当前可参加的考试</span></el-card></el-col>
            <el-col :span="8" v-if="isAdmin"><el-card shadow="hover" class="shortcut" @click="onMenu('users')"><el-icon><UserFilled/></el-icon><b>用户管理</b><span>创建教师和学生账号</span></el-card></el-col>
          </el-row>
        </section>

        <section v-else-if="activeMenu==='classes'">
          <div class="page-heading"><div><h1>班级管理</h1><p>教师只能管理本人创建的班级；管理员可维护全校班级。可按班级查看学生名单。</p></div></div>
          <el-card shadow="never" class="form-card" v-if="isTeacher">
            <template #header><b>新增班级</b></template>
            <el-form inline>
              <el-form-item label="班级代码"><el-input v-model="classForm.classCode"/></el-form-item>
              <el-form-item label="班级名称"><el-input v-model="classForm.className"/></el-form-item>
              <el-form-item label="年级"><el-input v-model="classForm.gradeName"/></el-form-item>
              <el-button type="primary" @click="createClass">保存班级</el-button>
            </el-form>
          </el-card>
          <el-card shadow="never">
            <template #header><b>班级列表</b></template>
            <el-table :data="classes" highlight-current-row @current-change="onClassRowChange">
              <el-table-column prop="id" label="ID" width="80"/>
              <el-table-column prop="classCode" label="班级代码"/>
              <el-table-column prop="className" label="班级名称"/>
              <el-table-column prop="gradeName" label="年级"/>
            </el-table>
          </el-card>
          <el-card shadow="never" class="form-card">
            <template #header><b>{{classes.find((c:any)=>c.id===selectedClassId)?.className || '班级'}} · 学生花名册</b></template>
            <div class="form-line">
              <el-select v-model="selectedClassId" clearable placeholder="选择班级" style="width:260px" @change="loadClassStudents">
                <el-option v-for="c in classes" :key="c.id" :label="c.className+'（'+c.classCode+'）'" :value="c.id"/>
              </el-select>
              <el-button @click="loadClassStudents">刷新名单</el-button>
              <el-tag>共 {{classStudents.length}} 人</el-tag>
            </div>
            <el-table :data="classStudents" stripe>
              <el-table-column prop="id" label="用户ID" width="90"/>
              <el-table-column prop="username" label="学号/用户名" min-width="150"/>
              <el-table-column prop="displayName" label="学生姓名" min-width="140"/>
              <el-table-column label="账号状态" width="110">
                <template #default="s"><el-tag :type="s.row.enabled?'success':'danger'">{{s.row.enabled?'正常':'停用'}}</el-tag></template>
              </el-table-column>
              <el-table-column label="初始密码状态" width="130">
                <template #default="s"><el-tag :type="s.row.mustChangePassword?'warning':'success'">{{s.row.mustChangePassword?'首次登录待改密':'已完成'}}</el-tag></template>
              </el-table-column>
            </el-table>
            <el-empty v-if="!classStudents.length" description="当前班级暂无学生，或请先选择班级"/>
          </el-card>
        </section>

        <section v-else-if="activeMenu==='courses'">
          <div class="page-heading"><div><h1>课程管理</h1><p>管理计算机专业课程，为题库和考试提供课程归属。</p></div></div>
          <el-card shadow="never" class="form-card"><template #header><b>新增课程</b></template><el-form inline><el-form-item label="课程代码"><el-input v-model="courseForm.code" placeholder="例如 MYSQL-01"/></el-form-item><el-form-item label="课程名称"><el-input v-model="courseForm.name"/></el-form-item><el-form-item label="说明"><el-input v-model="courseForm.description"/></el-form-item><el-button type="primary" @click="createCourse">保存课程</el-button></el-form></el-card>
          <el-card shadow="never"><el-table :data="courses"><el-table-column prop="id" label="ID" width="80"/><el-table-column prop="code" label="课程代码"/><el-table-column prop="name" label="课程名称"/><el-table-column prop="description" label="说明"/></el-table></el-card>
        </section>

        <section v-else-if="activeMenu==='tags'">
          <div class="page-heading"><div><h1>题目标签</h1><p>建立灵活标签，供题库检索、筛选和组卷使用。</p></div></div>
          <el-card shadow="never" class="form-card"><template #header><b>创建标签</b></template><el-form inline><el-form-item label="标签名称"><el-input v-model="tagForm.name"/></el-form-item><el-form-item label="标签类别"><el-input v-model="tagForm.category"/></el-form-item><el-form-item label="颜色"><el-color-picker v-model="tagForm.color"/></el-form-item><el-button type="primary" @click="createTag">新增标签</el-button></el-form></el-card>
          <el-card shadow="never"><el-table :data="tags"><el-table-column prop="id" label="ID" width="80"/><el-table-column prop="name" label="标签"><template #default="s"><el-tag>{{s.row.name}}</el-tag></template></el-table-column><el-table-column prop="category" label="类别"/><el-table-column prop="color" label="颜色"/></el-table></el-card>
        </section>

        <section v-else-if="activeMenu==='questions'">
          <div class="page-heading"><div><h1>综合题库</h1><p>支持多题型维护、课程筛选和 AND / OR 多标签检索。</p></div></div>
          <el-card shadow="never" class="form-card"><template #header><b>新增题目</b></template>
            <el-form label-position="top">
              <el-row :gutter="12"><el-col :span="6"><el-form-item label="所属课程"><el-select v-model="questionForm.courseId" placeholder="请选择课程"><el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id"/></el-select></el-form-item></el-col>
              <el-col :span="6"><el-form-item label="题型"><el-select v-model="questionForm.type"><el-option v-for="t in [{v:'SINGLE_CHOICE',l:'单选题'},{v:'MULTIPLE_CHOICE',l:'多选题'},{v:'TRUE_FALSE',l:'判断题'},{v:'FILL_BLANK',l:'填空题'},{v:'COMMAND',l:'命令练习'},{v:'SQL',l:'SQL练习'},{v:'PROGRAM',l:'程序设计'},{v:'SHORT_ANSWER',l:'简答题'}]" :key="t.v" :label="t.l" :value="t.v"/></el-select></el-form-item></el-col>
              <el-col :span="6"><el-form-item label="难度"><el-select v-model="questionForm.difficulty"><el-option label="简单" value="EASY"/><el-option label="中等" value="MEDIUM"/><el-option label="困难" value="HARD"/></el-select></el-form-item></el-col>
              <el-col :span="6"><el-form-item label="默认分值"><el-input-number v-model="questionForm.defaultScore" :min="1" :max="100"/></el-form-item></el-col></el-row>
              <el-form-item label="题目标题"><el-input v-model="questionForm.title" placeholder="请输入题目标题"/></el-form-item>
              <el-form-item label="题目内容"><el-input v-model="questionForm.content" type="textarea" :rows="3"/></el-form-item>
              <el-row :gutter="12"><el-col :span="12"><el-form-item label="选项 JSON（选择题使用）"><el-input v-model="questionForm.optionsJson" type="textarea" :rows="3"/></el-form-item></el-col><el-col :span="12"><el-form-item label="标准答案 JSON（必须是合法 JSON）"><el-input v-model="questionForm.answerJson" type="textarea" :rows="3"/></el-form-item></el-col></el-row>
              <el-form-item label="解析"><el-input v-model="questionForm.analysis"/></el-form-item>
              <el-form-item label="题目标签"><el-select v-model="questionForm.tagIds" multiple collapse-tags placeholder="选择多个标签"><el-option v-for="t in tags" :key="t.id" :label="t.name" :value="t.id"/></el-select></el-form-item>
              <el-button type="primary" @click="createQuestion">保存题目</el-button>
            </el-form>
          </el-card>
          <el-card shadow="never"><template #header><div class="card-header"><b>题目检索</b><el-button @click="loadQuestions">查询</el-button></div></template>
            <el-form inline><el-form-item label="课程"><el-select v-model="questionFilter.courseId" clearable><el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id"/></el-select></el-form-item><el-form-item label="题型"><el-select v-model="questionFilter.type" clearable><el-option v-for="t in ['SINGLE_CHOICE','MULTIPLE_CHOICE','TRUE_FALSE','FILL_BLANK','COMMAND','SQL','PROGRAM','SHORT_ANSWER']" :key="t" :label="questionTypeLabel(t)" :value="t"/></el-select></el-form-item><el-form-item label="关键词"><el-input v-model="questionFilter.keyword" placeholder="题目标题关键词"/></el-form-item></el-form>
            <el-form inline><el-form-item label="标签"><el-select v-model="questionFilter.tagIds" multiple collapse-tags><el-option v-for="t in tags" :key="t.id" :label="t.name" :value="t.id"/></el-select></el-form-item><el-form-item label="匹配关系"><el-radio-group v-model="questionFilter.tagMode"><el-radio-button label="any">任一标签</el-radio-button><el-radio-button label="all">全部标签</el-radio-button></el-radio-group></el-form-item></el-form>
            <el-table :data="questions"><el-table-column prop="id" label="ID" width="70"/><el-table-column prop="title" label="题目标题" min-width="220"/><el-table-column prop="type" label="题型"><template #default="s">{{questionTypeLabel(s.row.type)}}</template></el-table-column><el-table-column prop="difficulty" label="难度" width="90"/><el-table-column prop="defaultScore" label="分值" width="70"/><el-table-column label="标签" min-width="180"><template #default="s"><el-tag v-for="id in s.row.tagIds" :key="id" size="small" class="tag-gap">{{tags.find(t=>t.id===id)?.name || id}}</el-tag></template></el-table-column><el-table-column label="自动评测测试点" width="160"><template #default="s"><el-button v-if="s.row.type==='PROGRAM'" size="small" @click="openProgramCases(s.row)">程序测试点</el-button><el-button v-else-if="s.row.type==='SQL'" size="small" @click="openSqlCases(s.row)">SQL 测试点</el-button><el-button v-else-if="s.row.type==='COMMAND'" size="small" @click="openCommandCases(s.row)">命令测试点</el-button><span v-else class="muted">—</span></template></el-table-column></el-table>
          </el-card>
          <el-dialog v-model="programCaseDialogVisible" title="程序设计题 · 自动评测测试点" width="860px">
            <el-alert type="info" :closable="false" show-icon title="测试点会随试卷一起保存快照。隐藏测试点不会向学生返回输入数据和标准答案；每个测试点按权重分配题目分值。"/>
            <div v-for="(item,index) in programCases" :key="index" class="grade-item">
              <div class="card-header"><b>测试点 {{index+1}}</b><el-button type="danger" text @click="removeProgramCase(index)">删除</el-button></div>
              <el-row :gutter="12">
                <el-col :span="12"><el-form-item label="标准输入（stdin）"><el-input v-model="item.inputText" type="textarea" :rows="3" placeholder="本测试点的标准输入，可留空"/></el-form-item></el-col>
                <el-col :span="12"><el-form-item label="期望输出（stdout）"><el-input v-model="item.expectedOutput" type="textarea" :rows="3" placeholder="程序应输出的内容；允许为空"/></el-form-item></el-col>
              </el-row>
              <div class="form-line"><span>评分权重</span><el-input-number v-model="item.weight" :min="1" :max="1000"/><el-checkbox v-model="item.hidden">隐藏测试点</el-checkbox></div>
            </div>
            <el-button plain @click="addProgramCase">新增测试点</el-button>
            <template #footer><el-button @click="programCaseDialogVisible=false">取消</el-button><el-button type="primary" @click="saveProgramCases">保存测试点</el-button></template>
          </el-dialog>
          <el-dialog v-model="sqlCaseDialogVisible" title="SQL 题 · 数据库自动评测测试点" width="920px">
            <el-alert type="info" :closable="false" show-icon title="每个测试点都会创建独立临时数据库。先执行初始化脚本，再执行学生 SQL，最后运行验证查询并比对结果。期望结果为 JSON 二维数组，例如 [[1,&quot;张三&quot;],[2,&quot;李四&quot;]]。"/>
            <div v-for="(item,index) in sqlCases" :key="index" class="grade-item">
              <div class="card-header"><b>测试点 {{index+1}}</b><el-button type="danger" text @click="removeSqlCase(index)">删除</el-button></div>
              <el-form label-position="top">
                <el-form-item label="初始化 SQL（创建表、插入测试数据；每个测试点独立执行）"><el-input v-model="item.setupSql" type="textarea" :rows="4" placeholder="CREATE TABLE ...; INSERT INTO ...;"/></el-form-item>
                <el-form-item label="验证 SQL（必须是 SELECT 查询）"><el-input v-model="item.validationSql" type="textarea" :rows="2" placeholder="SELECT id, name FROM result_table ORDER BY id;"/></el-form-item>
                <el-form-item label="期望结果 JSON（二维数组，列顺序按验证查询）"><el-input v-model="item.expectedResultJson" type="textarea" :rows="3" placeholder='例如 [[1,"张三"],[2,"李四"]]'/></el-form-item>
              </el-form>
              <div class="form-line"><span>评分权重</span><el-input-number v-model="item.weight" :min="1" :max="1000"/><el-checkbox v-model="item.hidden">隐藏测试点</el-checkbox></div>
            </div>
            <el-button plain @click="addSqlCase">新增测试点</el-button>
            <template #footer><el-button @click="sqlCaseDialogVisible=false">取消</el-button><el-button type="primary" @click="saveSqlCases">保存 SQL 测试点</el-button></template>
          </el-dialog>
          <el-dialog v-model="commandCaseDialogVisible" title="命令练习题 · 隔离自动评测测试点" width="960px">
            <el-alert type="warning" :closable="false" show-icon title="支持 Linux Bash、PowerShell 7 及独立 Hyper-V Windows Server 虚拟机。Windows 脚本只在一次性虚拟机中执行，不在宿主机执行。"/>
            <div v-for="(item,index) in commandCases" :key="index" class="grade-item"><div class="card-header"><b>测试点 {{index+1}}</b><el-button type="danger" text @click="removeCommandCase(index)">删除</el-button></div>
              <el-form label-position="top"><el-row :gutter="12">
                <el-col :span="8"><el-form-item label="命令环境"><el-select v-model="item.shell"><el-option label="Linux Bash" value="BASH"/><el-option label="PowerShell 7（Linux）" value="POWERSHELL"/><el-option label="Windows PowerShell（Hyper-V）" value="WINDOWS_POWERSHELL"/></el-select></el-form-item></el-col>
                <el-col :span="8"><el-form-item label="学生命令期望退出码"><el-input-number v-model="item.expectedExitCode" :min="0" :max="255"/></el-form-item></el-col>
                <el-col :span="8"><el-form-item label="每阶段时限（秒）"><el-input-number v-model="item.timeoutSeconds" :min="1" :max="15"/></el-form-item></el-col></el-row>
                <el-form-item label="初始化脚本（每测试点独立目录）"><el-input v-model="item.setupScript" type="textarea" :rows="3"/></el-form-item>
                <el-form-item label="教师验证脚本（检查文件/状态并输出结果）"><el-input v-model="item.validationScript" type="textarea" :rows="3"/></el-form-item>
                <el-form-item label="验证脚本期望输出"><el-input v-model="item.expectedOutput" type="textarea" :rows="2"/></el-form-item></el-form>
              <div class="form-line"><span>权重</span><el-input-number v-model="item.weight" :min="1" :max="1000"/><el-checkbox v-model="item.hidden">隐藏测试点</el-checkbox></div>
            </div>
            <el-button plain @click="addCommandCase">新增测试点</el-button>
            <template #footer><el-button @click="commandCaseDialogVisible=false">取消</el-button><el-button type="primary" @click="saveCommandCases">保存测试点</el-button></template>
          </el-dialog>
        </section>

        <section v-else-if="activeMenu==='papers'">
          <div class="page-heading"><div><h1>手动组卷</h1><p>先检索题目，再勾选题目组成试卷。每题使用题库默认分值。</p></div></div>
          <el-card shadow="never" class="form-card"><template #header><b>试卷基本信息</b></template><el-form inline><el-form-item label="试卷名称"><el-input v-model="paperForm.title"/></el-form-item><el-form-item label="所属课程"><el-select v-model="paperForm.courseId"><el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id"/></el-select></el-form-item><el-form-item label="说明"><el-input v-model="paperForm.description"/></el-form-item></el-form></el-card>
          <el-card shadow="never"><template #header><div class="card-header"><b>从题库选择题目</b><el-button @click="loadQuestions">刷新题库</el-button></div></template><el-table :data="questions" @selection-change="onPaperSelectionChange"><el-table-column type="selection" width="50"/><el-table-column prop="id" label="ID" width="80"/><el-table-column prop="title" label="题目" min-width="250"/><el-table-column prop="type" label="题型"><template #default="s">{{questionTypeLabel(s.row.type)}}</template></el-table-column><el-table-column prop="defaultScore" label="默认分值"/></el-table><div class="paper-footer"><span>已选择 {{paperForm.questionIds.length}} 道题</span><el-button type="primary" @click="createPaper">生成试卷并保存</el-button></div></el-card>
          <el-card shadow="never"><template #header><b>已建试卷</b></template><el-table :data="papers"><el-table-column prop="id" label="ID" width="80"/><el-table-column prop="title" label="试卷名称"/><el-table-column prop="totalScore" label="总分"/><el-table-column prop="status" label="状态"/></el-table></el-card>
        </section>


        <section v-else-if="activeMenu==='practice'">
          <div class="page-heading"><div><h1>实训任务中心</h1><p>以真实任务驱动学习，保留计划、实操、调试和反思记录，形成过程与成果评价闭环。</p></div><el-button @click="loadPracticeTasks">刷新任务</el-button></div>
          <template v-if="isTeacher">
            <el-card shadow="never" class="form-card"><template #header><b>创建实训任务</b></template>
              <el-form label-position="top">
                <el-row :gutter="14">
                  <el-col :span="8"><el-form-item label="所属课程"><el-select v-model="taskForm.courseId" placeholder="选择课程"><el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id"/></el-select></el-form-item></el-col>
                  <el-col :span="10"><el-form-item label="任务名称"><el-input v-model="taskForm.title" maxlength="200"/></el-form-item></el-col>
                  <el-col :span="6"><el-form-item label="截止时间"><el-date-picker v-model="taskForm.dueAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" clearable/></el-form-item></el-col>
                </el-row>
                <el-form-item label="任务说明"><el-input v-model="taskForm.description" type="textarea" :rows="3" maxlength="12000"/></el-form-item>
                <el-form-item label="学习目标"><el-input v-model="taskForm.objectives" type="textarea" :rows="2" maxlength="6000"/></el-form-item>
                <el-form-item label="评价标准"><el-input v-model="taskForm.rubricText" type="textarea" :rows="2" maxlength="6000"/></el-form-item>
                <el-row :gutter="14">
                  <el-col :span="6"><el-form-item label="总分"><el-input-number v-model="taskForm.totalScore" :min="1" :max="1000"/></el-form-item></el-col>
                  <el-col :span="6"><el-form-item label="过程分上限"><el-input-number v-model="taskForm.processMaxScore" :min="0" :max="taskForm.totalScore"/></el-form-item></el-col>
                  <el-col :span="12"><el-form-item label="布置班级"><el-select v-model="taskForm.classIds" multiple collapse-tags placeholder="未选时教师分配给本人管理班级"><el-option v-for="c in classes" :key="c.id" :label="c.className" :value="c.id"/></el-select></el-form-item></el-col>
                </el-row>
                <el-button type="primary" @click="createPracticeTask">保存为草稿</el-button>
              </el-form>
            </el-card>
            <el-card shadow="never"><template #header><b>任务列表</b></template>
              <el-table :data="practiceTasks" stripe>
                <el-table-column prop="title" label="任务名称" min-width="180"/><el-table-column prop="courseName" label="课程" width="150"/>
                <el-table-column prop="dueAt" label="截止时间" min-width="160"/><el-table-column prop="status" label="状态" width="100"/>
                <el-table-column label="班级范围" min-width="130"><template #default="s">{{s.row.classIds.length?s.row.classIds.length+' 个班级':'全校范围'}}</template></el-table-column>
                <el-table-column label="操作" width="220"><template #default="s"><el-button v-if="s.row.status==='DRAFT'" size="small" type="success" @click="publishPracticeTask(s.row)">发布</el-button><el-button v-if="s.row.status==='PUBLISHED'" size="small" type="warning" @click="closePracticeTask(s.row)">关闭</el-button><el-button size="small" @click="openPracticeSubmissions(s.row)">查看提交</el-button></template></el-table-column>
              </el-table>
            </el-card>
            <el-card v-if="selectedPracticeTask" shadow="never" class="form-card"><template #header><b>{{selectedPracticeTask.title}} · 学生提交</b></template>
              <el-table :data="practiceSubmissions" stripe>
                <el-table-column prop="studentName" label="学生" width="140"/><el-table-column prop="status" label="状态" width="110"/>
                <el-table-column prop="submittedAt" label="提交时间" min-width="170"/><el-table-column prop="score" label="总分" width="80"/>
                <el-table-column label="操作" width="100"><template #default="s"><el-button size="small" @click="openPracticeReview(s.row)">查看过程</el-button></template></el-table-column>
              </el-table>
            </el-card>
            <el-card v-if="selectedPracticeWork" shadow="never" class="form-card"><template #header><b>{{selectedPracticeWork.submission.studentName}} · 过程与成果评价</b></template>
              <div class="section-title">学习过程记录（按时间排序）</div>
              <el-timeline><el-timeline-item v-for="item in selectedPracticeWork.progress" :key="item.id" :timestamp="item.createdAt"><b>{{taskStageLabel(item.stage)}}</b><p>{{item.content}}</p><small v-if="item.evidenceReference" class="muted">佐证材料：{{item.evidenceReference}}</small></el-timeline-item></el-timeline>
              <el-divider/><b>学生提交成果</b><pre class="practice-work">{{selectedPracticeWork.submission.workContent}}</pre>
              <div class="muted">学生反思：{{selectedPracticeWork.submission.reflection || '未填写'}}</div>
              <el-row :gutter="16" class="task-score-row">
                <el-col :span="8"><el-form-item label="过程分"><el-input-number v-model="taskGradeForm.processScore" :min="0" :max="selectedPracticeTask.processMaxScore"/></el-form-item></el-col>
                <el-col :span="8"><el-form-item label="成果分"><el-input-number v-model="taskGradeForm.resultScore" :min="0" :max="selectedPracticeTask.totalScore-selectedPracticeTask.processMaxScore"/></el-form-item></el-col>
                <el-col :span="8"><el-form-item label="总分上限">{{selectedPracticeTask.totalScore}} 分</el-form-item></el-col>
              </el-row>
              <el-form-item label="教师评语"><el-input v-model="taskGradeForm.teacherComment" type="textarea" :rows="3" maxlength="3000"/></el-form-item>
              <el-button type="primary" @click="gradePracticeWork">完成评价</el-button><el-button type="warning" @click="returnPracticeWork">退回修改</el-button><el-button @click="selectedPracticeWork=null">关闭</el-button>
            </el-card>
          </template>
          <template v-else>
            <el-card shadow="never"><template #header><b>分配给我的实训任务</b></template>
              <el-table :data="practiceTasks" stripe>
                <el-table-column prop="title" label="任务名称" min-width="200"/><el-table-column prop="courseName" label="课程" width="150"/>
                <el-table-column prop="dueAt" label="截止时间" min-width="170"/><el-table-column prop="submissionStatus" label="我的状态" width="120"/>
                <el-table-column prop="score" label="成绩" width="80"/><el-table-column label="操作" width="120"><template #default="s"><el-button type="primary" size="small" @click="openStudentPracticeTask(s.row)">进入任务</el-button></template></el-table-column>
              </el-table>
              <el-empty v-if="!practiceTasks.length" description="当前没有待完成的实训任务"/>
            </el-card>
            <el-card v-if="selectedPracticeTask" shadow="never" class="form-card"><template #header><b>{{selectedPracticeTask.title}}</b></template>
              <p>{{selectedPracticeTask.description}}</p><p><b>学习目标：</b>{{selectedPracticeTask.objectives || '按任务要求完成实践'}}</p>
              <p><b>评价标准：</b>{{selectedPracticeTask.rubricText || '教师根据过程表现和成果质量综合评价'}}</p>
              <el-alert v-if="selectedPracticeWork?.status==='RETURNED'" type="warning" :closable="false" title="教师已退回，请根据评语完善后重新提交"><template #default>{{selectedPracticeWork.teacherComment}}</template></el-alert>
              <el-alert v-if="selectedPracticeWork?.status==='GRADED'" type="success" :closable="false" title="教师已完成评价"><template #default>过程分 {{selectedPracticeWork.processScore}} · 成果分 {{selectedPracticeWork.resultScore}} · 总分 {{selectedPracticeWork.score}} / {{selectedPracticeTask.totalScore}}。{{selectedPracticeWork.teacherComment || ''}}</template></el-alert>
              <el-divider/><div class="section-title">我的学习过程</div>
              <el-timeline><el-timeline-item v-for="item in practiceProgress" :key="item.id" :timestamp="item.createdAt"><b>{{taskStageLabel(item.stage)}}</b><p>{{item.content}}</p><small v-if="item.evidenceReference" class="muted">佐证材料：{{item.evidenceReference}}</small></el-timeline-item></el-timeline>
              <el-form v-if="selectedPracticeTask.status==='PUBLISHED' && ['DRAFT','RETURNED',undefined].includes(selectedPracticeWork?.status)" label-position="top" class="form-card">
                <el-form-item label="记录阶段"><el-select v-model="taskProgressForm.stage"><el-option label="计划" value="PLAN"/><el-option label="实操" value="PRACTICE"/><el-option label="调试" value="DEBUG"/><el-option label="反思" value="REFLECTION"/><el-option label="其他" value="OTHER"/></el-select></el-form-item>
                <el-form-item label="过程记录"><el-input v-model="taskProgressForm.content" type="textarea" :rows="3" maxlength="2000" placeholder="记录你做了什么、遇到了什么问题、如何解决"/></el-form-item>
                <el-form-item label="佐证材料说明（选填）"><el-input v-model="taskProgressForm.evidenceReference" maxlength="500" placeholder="可填写截图文件名、实验结果位置或参考链接"/></el-form-item>
                <el-button type="primary" @click="addPracticeProgress">保存过程记录</el-button>
              </el-form>
              <el-divider/>
              <el-form v-if="selectedPracticeTask.status==='PUBLISHED' && ['DRAFT','RETURNED',undefined].includes(selectedPracticeWork?.status)" label-position="top">
                <el-form-item label="实训成果"><el-input v-model="taskSubmitForm.workContent" type="textarea" :rows="8" maxlength="50000" placeholder="提交 SQL、程序、命令、配置说明或实践结果。请勿填写账号密码等敏感信息。"/></el-form-item>
                <el-form-item label="学习反思"><el-input v-model="taskSubmitForm.reflection" type="textarea" :rows="3" maxlength="5000"/></el-form-item>
                <el-button type="success" @click="submitPracticeWork">提交实训成果</el-button>
              </el-form>
            </el-card>
          </template>
        </section>

        <section v-else-if="activeMenu==='exams'">
          <div class="page-heading"><div><h1>考试管理</h1><p>将试卷发布为测试，管理考试进度、阅卷与成绩公布。</p></div></div>
          <el-card shadow="never" class="form-card"><template #header><b>发布新考试</b></template>
            <el-form label-position="top"><el-row :gutter="14"><el-col :span="8"><el-form-item label="关联试卷"><el-select v-model="examForm.paperId"><el-option v-for="p in papers" :key="p.id" :label="p.title+'（'+p.totalScore+'分）'" :value="p.id"/></el-select></el-form-item></el-col><el-col :span="8"><el-form-item label="考试名称"><el-input v-model="examForm.title"/></el-form-item></el-col><el-col :span="8"><el-form-item label="考试时长（分钟）"><el-input-number v-model="examForm.durationMinutes" :min="1" :max="300"/></el-form-item></el-col></el-row>
              <el-row :gutter="14"><el-col :span="8"><el-form-item label="开始时间"><el-date-picker v-model="examForm.startTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="开始时间"/></el-form-item></el-col><el-col :span="8"><el-form-item label="结束时间"><el-date-picker v-model="examForm.endTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="结束时间"/></el-form-item></el-col><el-col :span="8"><el-form-item label="最多考试次数"><el-input-number v-model="examForm.maxAttempts" :min="1" :max="5"/></el-form-item></el-col></el-row>
              <el-form-item label="考试班级"><el-select v-model="examForm.classIds" multiple collapse-tags placeholder="不选择表示全校学生可见"><el-option v-for="c in classes" :key="c.id" :label="c.className" :value="c.id"/></el-select><div class="muted">指定班级后，仅关联班级的学生可参加。</div></el-form-item>
              <el-button type="primary" @click="createExam">发布考试</el-button>
            </el-form>
          </el-card>
          <el-card shadow="never"><template #header><b>考试列表</b></template><el-table :data="exams"><el-table-column prop="id" label="ID" width="70"/><el-table-column prop="title" label="考试名称"/><el-table-column prop="startTime" label="开始时间"/><el-table-column prop="endTime" label="结束时间"/><el-table-column prop="durationMinutes" label="时长"/><el-table-column prop="status" label="状态"/><el-table-column label="操作" width="230"><template #default="s"><el-button size="small" @click="openGrading(s.row.id)">答卷/阅卷</el-button><el-button size="small" type="success" @click="publishScores(s.row.id)">公布成绩</el-button><el-button size="small" @click="loadAnalysis(s.row.id)">分析</el-button></template></el-table-column></el-table></el-card>
          <el-card v-if="analysis" shadow="never" class="analysis-card"><template #header><b>考试统计</b></template><el-row :gutter="16"><el-col :span="4">参考人数：<b>{{analysis.participants}}</b></el-col><el-col :span="4">平均分：<b>{{analysis.average}}</b></el-col><el-col :span="4">最高分：<b>{{analysis.highest}}</b></el-col><el-col :span="4">最低分：<b>{{analysis.lowest}}</b></el-col><el-col :span="4">及格人数：<b>{{analysis.passCount}}</b></el-col><el-col :span="4">及格率：<b>{{analysis.passRate}}%</b></el-col></el-row><el-divider/><div class="score-bands"><b>成绩分段</b><el-tag v-for="(count,band) in analysis.scoreBands" :key="band" effect="plain">{{band}}分：{{count}}人</el-tag></div></el-card>
        </section>

        <section v-else-if="activeMenu==='mysql-lab'">
          <div class="page-heading"><div><h1>MySQL 数据库实训中心</h1><p>每名学生使用独立数据库账号和 schema；SQL 通过受限数据库账号执行，不连接平台业务数据库。</p></div><el-tag :type="mysqlLabEnvironment?'success':mysqlLabAvailable?'warning':'danger'">{{mysqlLabEnvironment?'实验环境已就绪':mysqlLabAvailable?'等待创建实验环境':'服务未配置'}}</el-tag></div>
          <el-alert v-if="!mysqlLabAvailable" type="warning" :closable="false" show-icon title="独立 MySQL Lab 服务尚未配置">
            管理员需在学校服务器部署 mysql-lab 容器，并设置 MYSQL_LAB_ROOT_PASSWORD 和 MYSQL_LAB_CREDENTIAL_SECRET。该实验数据库与平台业务数据库分离。
          </el-alert>
          <el-card v-if="!mysqlLabEnvironment" shadow="never" class="form-card">
            <div class="lab-create-panel">
              <div><b>创建个人数据库实验环境</b><p class="muted">{{mysqlLabStatusMessage}}</p></div>
              <el-select v-model="mysqlLabDataset" :disabled="!mysqlLabAvailable" style="width:220px">
                <el-option label="学校教学示例数据库" value="SCHOOL"/>
                <el-option label="空白数据库" value="EMPTY"/>
              </el-select>
              <el-button type="primary" :disabled="!mysqlLabAvailable" :loading="mysqlLabRunning" @click="createMysqlLab">创建实验环境</el-button>
            </div>
          </el-card>
          <template v-else>
            <el-card shadow="never" class="form-card">
              <div class="lab-toolbar">
                <div><b>个人实验数据库 #{{mysqlLabEnvironment.id}}</b><div class="muted">数据集：{{mysqlLabEnvironment.dataset==='SCHOOL'?'学校教学示例':'空白数据库'}} · 状态：{{mysqlLabEnvironment.status}}</div></div>
                <div class="ide-actions"><el-button type="primary" :loading="mysqlLabRunning" @click="executeMysqlLab">执行 SQL</el-button><el-button @click="resetMysqlLab" :disabled="mysqlLabRunning">重置数据</el-button><el-button type="danger" plain @click="closeMysqlLab">关闭环境</el-button></div>
              </div>
              <div ref="mysqlLabContainer" class="monaco-container sql-editor-container"></div>
              <div class="ide-output">
                <div class="ide-output-head"><b>SQL 执行结果</b><el-tag v-if="mysqlLabResult" type="success">{{mysqlLabResult.statementType}} · {{mysqlLabResult.elapsedMs}} ms</el-tag></div>
                <el-alert v-if="mysqlLabError" type="error" :closable="false" :title="mysqlLabError"/>
                <template v-if="mysqlLabResult">
                  <div v-if="mysqlLabResult.columns.length" class="sql-result-table">
                    <el-table :data="mysqlLabResult.rows" stripe border height="320">
                      <el-table-column v-for="col in mysqlLabResult.columns" :key="col" :prop="col" :label="col" min-width="140" show-overflow-tooltip/>
                    </el-table>
                  </div>
                  <div v-else class="sql-update-result">执行成功，影响行数：{{mysqlLabResult.affectedRows ?? 0}}</div>
                  <el-alert v-if="mysqlLabResult.truncated" type="warning" :closable="false" title="结果已按安全限制截断，最多返回配置的行数。"/>
                </template>
                <el-empty v-else-if="!mysqlLabError" :image-size="48" description="执行 SQL 后，查询结果或影响行数将在这里显示"/>
              </div>
            </el-card>
          </template>
        </section>

        <section v-else-if="activeMenu==='online-ide'">
          <div class="page-heading"><div><h1>在线编程 IDE</h1><p>基于 Monaco Editor 的浏览器代码编辑器，代码运行由独立 Judge0 执行节点负责。</p></div><el-tag :type="runLanguages.length?'success':'warning'">{{runLanguages.length?'执行节点已配置':'执行节点未配置'}}</el-tag></div>
          <el-alert v-if="!runLanguages.length" type="warning" :closable="false" show-icon title="在线执行服务尚未配置">
            请管理员部署独立 Judge0 CE 节点，并在服务器 .env 配置 JUDGE0_BASE_URL 及 C、C++、Java、Python、C# 的语言 ID。编辑器可先用于编写代码，配置完成后即可运行。
          </el-alert>
          <el-card shadow="never" class="ide-card">
            <div class="ide-toolbar">
              <div class="ide-language"><span>编程语言</span><el-select v-model="ideLanguage" @change="changeIdeLanguage" style="width:150px"><el-option v-for="lang in runLanguages" :key="lang.key" :label="lang.key.toUpperCase()" :value="lang.key"/></el-select></div>
              <div class="ide-actions"><el-button type="primary" :loading="ideRunning" :disabled="!runLanguages.length" @click="runCode">运行代码</el-button><el-button :disabled="!codeSubmissionId" @click="refreshCodeResult(false)">刷新结果</el-button></div>
            </div>
            <div ref="ideContainer" class="monaco-container"></div>
            <div class="ide-input"><b>标准输入（stdin）</b><el-input v-model="ideStdin" type="textarea" :rows="3" placeholder="例如：10 20"/></div>
            <div class="ide-output">
              <div class="ide-output-head"><b>运行控制台</b><el-tag :type="ideRunning?'warning':codeResult?.status==='Accepted'?'success':'info'">{{ideStatus}}</el-tag></div>
              <div v-if="codeResult" class="ide-output-grid">
                <div><span>标准输出</span><pre>{{codeResult.stdout || '（无标准输出）'}}</pre></div>
                <div v-if="codeResult.compileOutput || codeResult.stderr"><span>编译信息 / 错误输出</span><pre>{{codeResult.compileOutput || codeResult.stderr}}</pre></div>
                <div v-if="codeResult.message"><span>运行信息</span><pre>{{codeResult.message}}</pre></div>
                <small v-if="codeResult.time || codeResult.memory">运行时间：{{codeResult.time ?? '-'}} 秒 · 内存：{{codeResult.memory ?? '-'}} KB</small>
              </div>
              <el-empty v-else :image-size="48" description="运行结果将在这里显示"/>
            </div>
          </el-card>
        </section>

        <section v-else-if="activeMenu==='take'">
          <div class="page-heading"><div><h1>参加考试</h1><p>考试开始后进入答题，作答过程可手动保存。</p></div><el-button @click="loadAvailableExams">刷新考试</el-button></div>
          <el-card shadow="never"><el-table :data="exams"><el-table-column prop="title" label="考试名称"/><el-table-column prop="startTime" label="开始时间"/><el-table-column prop="endTime" label="结束时间"/><el-table-column prop="durationMinutes" label="时长（分钟）"/><el-table-column label="操作"><template #default="s"><el-button type="primary" @click="startExam(s.row)">进入考试</el-button><el-button @click="showResult(s.row)">查看成绩</el-button></template></el-table-column></el-table></el-card>
        </section>

        <section v-else-if="activeMenu==='take' || activeMenu==='exam-paper'">
          <el-empty description="请选择一场考试"/>
        </section>

        <section v-else-if="activeMenu==='grading'">
          <div class="page-heading"><div><h1>阅卷中心</h1><p>查看答卷并处理程序设计、SQL 和简答类待人工阅卷题目。</p></div></div>
          <el-card shadow="never"><template #header><b>答卷列表</b></template><el-table :data="attempts"><el-table-column prop="id" label="答卷ID"/><el-table-column prop="userId" label="学生ID"/><el-table-column prop="status" label="状态"/><el-table-column prop="objectiveScore" label="客观题得分"/><el-table-column prop="finalScore" label="当前总分"/><el-table-column label="操作"><template #default="s"><el-button size="small" type="primary" @click="selectAttempt(s.row.id)">阅卷</el-button></template></el-table-column></el-table></el-card>
          <el-card v-if="selectedAttempt" shadow="never" class="form-card"><template #header><b>答卷 {{selectedAttempt}} · 主观题评分</b></template><div v-for="a in gradingAnswers" :key="a.answerId" class="grade-item"><b>{{a.title}}</b><div class="muted">学生答案：{{a.answerText || '未作答'}}</div><div class="grade-line"><span>满分 {{a.maxScore}} 分</span><el-input-number v-model="gradeScores[a.answerId]" :min="0" :max="a.maxScore"/></div></div><el-empty v-if="!gradingAnswers.length" description="当前答卷没有待阅主观题"/><el-button type="primary" :disabled="!gradingAnswers.length" @click="submitGrade">提交阅卷评分</el-button></el-card>
        </section>

        <section v-else-if="activeMenu==='users'">
          <div class="page-heading"><div><h1>用户管理</h1><p>管理教师与学生账号。新建和重置的临时密码仅显示一次，首次登录必须修改。</p></div></div>
          <el-card shadow="never" class="form-card">
            <template #header><b>创建用户</b></template>
            <el-form inline>
              <el-form-item label="用户名"><el-input v-model="userForm.username"/></el-form-item>
              <el-form-item label="初始密码"><el-input v-model="userForm.password" type="password" show-password placeholder="至少12位"/></el-form-item>
              <el-form-item label="显示名称"><el-input v-model="userForm.displayName"/></el-form-item>
              <el-form-item label="角色"><el-select v-model="userForm.role"><el-option label="教师" value="TEACHER"/><el-option label="学生" value="STUDENT"/><el-option label="管理员" value="ADMIN"/></el-select></el-form-item>
              <el-form-item v-if="userForm.role==='STUDENT'" label="所属班级"><el-select v-model="userForm.classId" clearable placeholder="选择学生班级"><el-option v-for="c in classes" :key="c.id" :label="c.className" :value="c.id"/></el-select></el-form-item>
              <el-button type="primary" @click="createUser">创建账号</el-button>
            </el-form>
          </el-card>
          <el-card shadow="never" class="form-card">
            <template #header><b>Excel 批量导入学生</b></template>
            <el-space wrap>
              <el-button @click="downloadStudentTemplate">下载 Excel 模板</el-button>
              <el-upload accept=".xlsx" :auto-upload="false" :show-file-list="false" :on-change="importStudents">
                <el-button type="success">选择 Excel 并导入</el-button>
              </el-upload>
            </el-space>
            <p class="muted">模板列：username、displayName、classCode、password（可留空自动生成）。文件最大5MB。导入成功后会一次性显示初始密码，请立即安全保存并单独交付学生。</p>
          </el-card>
          <el-card shadow="never">
            <el-table :data="users">
              <el-table-column prop="id" label="ID" width="70"/>
              <el-table-column prop="username" label="用户名"/>
              <el-table-column prop="displayName" label="姓名"/>
              <el-table-column prop="role" label="角色" width="100"/>
              <el-table-column prop="classId" label="班级ID" width="90"/>
              <el-table-column label="首次改密" width="110"><template #default="s"><el-tag :type="s.row.mustChangePassword?'warning':'success'">{{s.row.mustChangePassword?'待修改':'已完成'}}</el-tag></template></el-table-column>
              <el-table-column prop="enabled" label="启用" width="80"/>
              <el-table-column label="操作" width="120"><template #default="s"><el-button size="small" type="warning" @click="resetUserPassword(s.row)">重置密码</el-button></template></el-table-column>
            </el-table>
          </el-card>
        </section>

        <section v-else-if="activeMenu==='audit'">
          <div class="page-heading"><div><h1>操作审计</h1><p>查看账号登录、用户导入、密码重置以及班级和课程维护记录。</p></div><el-button @click="loadAudit">刷新</el-button></div>
          <el-card shadow="never"><el-table :data="auditLogs" stripe>
            <el-table-column prop="createdAt" label="时间" min-width="170"/>
            <el-table-column prop="actorUsername" label="操作人" width="120"/>
            <el-table-column prop="action" label="动作" width="150"/>
            <el-table-column prop="module" label="模块" width="100"/>
            <el-table-column prop="targetId" label="对象ID" width="90"/>
            <el-table-column prop="detail" label="详情" min-width="260"/>
            <el-table-column prop="ipAddress" label="来源IP" width="130"/>
          </el-table></el-card>
        </section>

        <section v-else-if="activeMenu==='take' && currentExam">
          <el-empty description="正在准备试卷"/>
        </section>

        <section v-if="lastResult" class="result-panel">
          <el-alert title="答卷处理结果" type="success" :closable="true"><template #default>答卷状态：{{lastResult.status}}；当前得分：{{lastResult.score}} 分。若有主观题，最终成绩以教师阅卷并公布为准。</template></el-alert>
        </section>
      </el-main>
    </el-container>
  </el-container>

  <div v-if="user && currentExam && activeMenu==='take'" class="exam-overlay">
    <div class="exam-head"><div><b>{{currentExam.title}}</b><small>答卷编号 {{attemptId}} · 请合理安排时间</small></div><el-button @click="saveExamAnswers">保存答案</el-button></div>
    <div class="exam-body">
      <div v-for="q in examQuestions" :key="q.id" class="exam-question">
        <div class="question-title"><b>{{q.sortNo}}. {{q.title}}</b><el-tag>{{q.score}} 分 · {{questionTypeLabel(q.type)}}</el-tag></div>
        <p>{{q.content}}</p>
        <div v-if="['SINGLE_CHOICE','TRUE_FALSE'].includes(q.type)">
          <el-radio-group v-model="answers[q.id]" class="answer-options"><el-radio v-for="o in parseOptions(q.optionsJson)" :key="o.key || o.value" :value="o.key || o.value">{{o.key || o.value}}. {{o.text || o.label}}</el-radio><el-radio v-if="q.type==='TRUE_FALSE' && !parseOptions(q.optionsJson).length" value="true">正确</el-radio><el-radio v-if="q.type==='TRUE_FALSE' && !parseOptions(q.optionsJson).length" value="false">错误</el-radio></el-radio-group>
        </div>
        <div v-else-if="q.type==='MULTIPLE_CHOICE'"><el-input v-model="answers[q.id]" placeholder='请输入 JSON 数组，例如 ["A","C"]'/></div>
        <div v-else-if="q.type==='PROGRAM'" class="program-answer">
          <div class="form-line"><span>编程语言</span><el-select v-model="programLanguageByQuestion[q.id]" style="width:160px" :disabled="!runLanguages.length"><el-option v-for="lang in runLanguages" :key="lang.key" :label="lang.key.toUpperCase()" :value="lang.key"/></el-select><el-button type="primary" :disabled="!runLanguages.length" @click="submitProgramCode(q)">提交代码并自动评测</el-button><el-tag :type="programSubmissions[q.id]?.status==='GRADED'?'success':programSubmissions[q.id]?'warning':'info'">{{programSubmissions[q.id]?.status || '尚未评测'}}</el-tag></div>
          <el-input v-model="answers[q.id]" type="textarea" :rows="10" placeholder="请在此编写完整程序源码。运行时将使用教师配置的测试点，隐藏测试数据不会显示。"/>
          <div v-if="programSubmissions[q.id]" class="muted">最近一次评测：{{programSubmissions[q.id].passedCases}} / {{programSubmissions[q.id].totalCases}} 个测试点通过；得分 {{programSubmissions[q.id].score}} / {{programSubmissions[q.id].maxScore}}。{{['GRADED','FAILED'].includes(programSubmissions[q.id].status)?'评测已结束。':'后台评测进行中，请稍候。'}}</div>
          <el-alert v-if="!runLanguages.length" type="warning" :closable="false" title="在线执行节点未配置，暂时无法进行程序自动评测，请联系教师或管理员。"/>
        </div>
        <div v-else-if="q.type==='SQL'" class="program-answer">
          <div class="form-line"><el-button type="primary" @click="submitSqlCode(q)">提交 SQL 并自动评测</el-button><el-tag :type="sqlSubmissions[q.id]?.status==='GRADED'?'success':sqlSubmissions[q.id]?'warning':'info'">{{sqlSubmissions[q.id]?.status || '尚未评测'}}</el-tag></div>
          <el-input v-model="answers[q.id]" type="textarea" :rows="10" placeholder="请填写 SQL 脚本。支持多条 SQL 语句；创建存储过程、函数或触发器时，请在定义前使用 DELIMITER //，定义结束后写 //，最后切回 DELIMITER ;。"/>
          <div v-if="sqlSubmissions[q.id]" class="muted">最近一次评测：{{sqlSubmissions[q.id].passedCases}} / {{sqlSubmissions[q.id].totalCases}} 个测试点通过；得分 {{sqlSubmissions[q.id].score}} / {{sqlSubmissions[q.id].maxScore}}。{{['GRADED','FAILED'].includes(sqlSubmissions[q.id].status)?'评测已结束。':'正在独立数据库中执行，请稍候。'}}</div>
        </div>
        <div v-else-if="q.type==='COMMAND'" class="program-answer">
          <div class="form-line"><el-button type="primary" @click="submitCommandCode(q)">提交命令并自动评测</el-button><el-tag :type="commandSubmissions[q.id]?.status==='GRADED'?'success':commandSubmissions[q.id]?'warning':'info'">{{commandSubmissions[q.id]?.status || '尚未评测'}}</el-tag></div>
          <el-input v-model="answers[q.id]" type="textarea" :rows="8" placeholder="输入 Linux Bash、PowerShell 7 或 Windows PowerShell 脚本。Windows 测试点在一次性 Hyper-V 虚拟机中执行。"/>
          <div v-if="commandSubmissions[q.id]" class="muted">最近评测：{{commandSubmissions[q.id].passedCases}} / {{commandSubmissions[q.id].totalCases}} 个测试点通过；得分 {{commandSubmissions[q.id].score}} / {{commandSubmissions[q.id].maxScore}}。{{['GRADED','FAILED'].includes(commandSubmissions[q.id].status)?'评测已结束。':'独立运行节点评测中。'}}</div>
        </div>
        <div v-else><el-input v-model="answers[q.id]" type="textarea" :rows="5" placeholder="请输入答案；简答题提交后由教师人工阅卷。"/></div>
      </div>
    </div>
    <div class="exam-foot"><span>共 {{examQuestions.length}} 题 · 已填写 {{Object.values(answers).filter(Boolean).length}} 题 · {{autosaveStatus}}</span><div><el-button @click="saveExamAnswers">保存进度</el-button><el-button type="danger" @click="submitExam">提交试卷</el-button></div></div>
  </div>
  <el-dialog v-model="passwordDialogVisible" title="修改登录密码" width="460px" :close-on-click-modal="!forcePasswordChange" :show-close="!forcePasswordChange" :close-on-press-escape="!forcePasswordChange">
    <el-alert v-if="forcePasswordChange" title="首次登录安全要求" description="此账号使用初始或临时密码，请先设置新密码后再使用平台。" type="warning" :closable="false" show-icon/>
    <el-form label-position="top" class="form-card">
      <el-form-item label="当前密码"><el-input v-model="passwordForm.oldPassword" type="password" show-password autocomplete="current-password"/></el-form-item>
      <el-form-item label="新密码"><el-input v-model="passwordForm.newPassword" type="password" show-password autocomplete="new-password" placeholder="至少12位"/></el-form-item>
      <el-form-item label="确认新密码"><el-input v-model="passwordForm.confirmPassword" type="password" show-password autocomplete="new-password"/></el-form-item>
    </el-form>
    <template #footer><el-button v-if="!forcePasswordChange" @click="passwordDialogVisible=false">取消</el-button><el-button type="primary" @click="submitPasswordChange">确认修改</el-button></template>
  </el-dialog>
</template>