package cn.zhixue.platform.controller;

import cn.zhixue.platform.entity.*;
import cn.zhixue.platform.mapper.*;
import cn.zhixue.platform.security.UserPrincipal;
import cn.zhixue.platform.service.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;

@RestController
@RequestMapping("/api/users")
public class UserController {
 public record CreateUserRequest(@NotBlank String username,@NotBlank @Size(min=12,max=128) String password,
  @NotBlank String displayName,@NotBlank String role,Long classId){}
 public record UserView(Long id,String username,String displayName,String role,Long classId,Boolean enabled,Boolean mustChangePassword){}
 public record ImportStudentResult(int importedCount,List<Map<String,Object>> imported,List<String> errors){}
 private final UserMapper users;
 private final SchoolClassMapper classes;
 private final PasswordEncoder encoder;
 private final SchoolClassAccessService classAccess;
 private final PasswordGenerator passwords;
 private final AuditService audit;

 public UserController(UserMapper users,SchoolClassMapper classes,PasswordEncoder encoder,
   SchoolClassAccessService classAccess,PasswordGenerator passwords,AuditService audit){
  this.users=users;this.classes=classes;this.encoder=encoder;this.classAccess=classAccess;this.passwords=passwords;this.audit=audit;
 }

 @GetMapping @PreAuthorize("hasRole('ADMIN')")
 public List<UserView> list(){
  return users.selectList(new LambdaQueryWrapper<User>().orderByDesc(User::getId))
   .stream().map(this::view).toList();
 }

 @GetMapping("/students") @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 public List<UserView> students(@RequestParam(required=false) Long classId,@AuthenticationPrincipal UserPrincipal actor){
  LambdaQueryWrapper<User> query=new LambdaQueryWrapper<User>().eq(User::getRole,"STUDENT").orderByAsc(User::getUsername);
  if("TEACHER".equals(actor.getRole())){
   List<Long> visible=classAccess.visibleClassIds(actor);
   if(classId!=null && !visible.contains(classId))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"无权查看该班级学生");
   if(visible.isEmpty())return List.of();
   query.in(User::getClassId,classId==null?visible:List.of(classId));
  } else if(classId!=null) query.eq(User::getClassId,classId);
  return users.selectList(query).stream().map(this::view).toList();
 }

 @PostMapping @PreAuthorize("hasRole('ADMIN')")
 public UserView create(@Valid @RequestBody CreateUserRequest req,@AuthenticationPrincipal UserPrincipal actor){
  if(!List.of("ADMIN","TEACHER","STUDENT").contains(req.role()))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"角色只能是 ADMIN、TEACHER 或 STUDENT");
  if(users.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername,req.username()))>0)
   throw new ResponseStatusException(HttpStatus.CONFLICT,"用户名已存在");
  if(req.classId()!=null){
   if(!"STUDENT".equals(req.role()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"只有学生账号可以关联班级");
   if(classes.selectById(req.classId())==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"班级不存在");
  }
  User u=new User();u.setUsername(req.username());u.setPasswordHash(encoder.encode(req.password()));
  u.setDisplayName(req.displayName());u.setRole(req.role());u.setClassId(req.classId());u.setEnabled(true);
  u.setMustChangePassword(true);users.insert(u);
  audit.record(actor,"USER_CREATED","USER","USER",u.getId(),"创建账号，role="+u.getRole());
  return view(u);
 }

 @PostMapping("/{id}/reset-password") @PreAuthorize("hasRole('ADMIN')")
 @Transactional
 public Map<String,Object> resetPassword(@PathVariable Long id,@AuthenticationPrincipal UserPrincipal actor){
  User u=users.selectById(id);if(u==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"用户不存在");
  String temporary=passwords.generate();
  u.setPasswordHash(encoder.encode(temporary));u.setMustChangePassword(true);
  u.setTokenVersion((u.getTokenVersion()==null?0:u.getTokenVersion())+1);users.updateById(u);
  audit.record(actor,"PASSWORD_RESET","USER","USER",id,"管理员重置用户密码，要求首次登录修改");
  return Map.of("userId",id,"username",u.getUsername(),"temporaryPassword",temporary,"mustChangePassword",true);
 }

 @GetMapping(value="/import-template",produces="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
 @PreAuthorize("hasRole('ADMIN')")
 public ResponseEntity<byte[]> importTemplate() throws IOException {
  try(XSSFWorkbook workbook=new XSSFWorkbook();ByteArrayOutputStream out=new ByteArrayOutputStream()){
   Sheet sheet=workbook.createSheet("学生导入模板");
   Row head=sheet.createRow(0);
   String[] headers={"username","displayName","classCode","password（可留空自动生成）"};
   for(int i=0;i<headers.length;i++){head.createCell(i).setCellValue(headers[i]);sheet.setColumnWidth(i,22*256);}
   Row sample=sheet.createRow(1);sample.createCell(0).setCellValue("stu2026001");
   sample.createCell(1).setCellValue("张三");sample.createCell(2).setCellValue("JSJ-2026-01");sample.createCell(3).setCellValue("");
   workbook.write(out);
   return ResponseEntity.ok().contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
    .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=student-import-template.xlsx").body(out.toByteArray());
  }
 }

 @PostMapping(value="/import/students",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
 @PreAuthorize("hasRole('ADMIN')")
 @Transactional
 public ImportStudentResult importStudents(@RequestParam("file") MultipartFile file,@AuthenticationPrincipal UserPrincipal actor){
  if(file==null||file.isEmpty())throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"请选择 Excel 文件");
  if(file.getSize()>5*1024*1024)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Excel 文件不能超过 5MB");
  List<Map<String,Object>> imported=new ArrayList<>();List<String> errors=new ArrayList<>();
  Map<String,SchoolClass> classByCode=new HashMap<>();
  for(SchoolClass c:classes.selectList(new LambdaQueryWrapper<SchoolClass>().eq(SchoolClass::getEnabled,true)))
   classByCode.put(c.getClassCode(),c);
  try(Workbook workbook=WorkbookFactory.create(file.getInputStream())){
   if(workbook.getNumberOfSheets()==0)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"工作簿没有工作表");
   Sheet sheet=workbook.getSheetAt(0);
   if(sheet.getLastRowNum()<1)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Excel 至少需要一行表头和一行学生数据");
   DataFormatter formatter=new DataFormatter(Locale.CHINA);
   Row header=sheet.getRow(0);Map<String,Integer> columns=headerMap(header,formatter);
   int usernameCol=column(columns,"username","用户名");
   int nameCol=column(columns,"displayname","displayName","姓名");
   int classCol=column(columns,"classcode","classCode","班级代码");
   int passwordCol=column(columns,"password","初始密码");
   if(usernameCol<0||nameCol<0||classCol<0)
    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"表头必须包含 username、displayName、classCode（或对应中文列名）");
   Set<String> seen=new HashSet<>();
   for(int r=1;r<=sheet.getLastRowNum();r++){
    Row row=sheet.getRow(r);if(row==null)continue;
    String username=cell(row,usernameCol,formatter);
    String displayName=cell(row,nameCol,formatter);
    String classCode=cell(row,classCol,formatter);
    String suppliedPassword=passwordCol<0?"":cell(row,passwordCol,formatter);
    if(username.isBlank()&&displayName.isBlank()&&classCode.isBlank())continue;
    int excelRow=r+1;
    if(username.isBlank()||displayName.isBlank()||classCode.isBlank()){errors.add("第"+excelRow+"行：用户名、姓名、班级代码不能为空");continue;}
    if(!username.matches("[A-Za-z0-9_.-]{3,64}")){errors.add("第"+excelRow+"行：用户名须为3-64位字母、数字或 . _ -");continue;}
    if(!seen.add(username)){errors.add("第"+excelRow+"行：文件内用户名重复 "+username);continue;}
    if(users.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername,username))>0){errors.add("第"+excelRow+"行：用户名已存在 "+username);continue;}
    SchoolClass schoolClass=classByCode.get(classCode);
    if(schoolClass==null){errors.add("第"+excelRow+"行：班级代码不存在或已停用 "+classCode);continue;}
    if(!suppliedPassword.isBlank()&&suppliedPassword.length()<12){errors.add("第"+excelRow+"行：自定义初始密码至少12位");continue;}
    String initialPassword=suppliedPassword.isBlank()?passwords.generate():suppliedPassword;
    User student=new User();student.setUsername(username);student.setPasswordHash(encoder.encode(initialPassword));
    student.setDisplayName(displayName);student.setRole("STUDENT");student.setClassId(schoolClass.getId());
    student.setEnabled(true);student.setMustChangePassword(true);users.insert(student);
    Map<String,Object> one=new LinkedHashMap<>();one.put("username",username);one.put("displayName",displayName);
    one.put("className",schoolClass.getClassName());one.put("initialPassword",initialPassword);imported.add(one);
   }
  }catch(ResponseStatusException ex){throw ex;}
   catch(Exception ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"无法读取 Excel 文件，请使用 .xlsx 模板");}
  audit.record(actor,"STUDENT_IMPORT","USER","BATCH",null,"导入成功 "+imported.size()+" 人，失败 "+errors.size()+" 行");
  return new ImportStudentResult(imported.size(),imported,errors);
 }

 private Map<String,Integer> headerMap(Row row,DataFormatter formatter){
  Map<String,Integer> map=new HashMap<>();if(row==null)return map;
  for(Cell cell:row){String key=formatter.formatCellValue(cell).trim().toLowerCase(Locale.ROOT).replace("（可留空自动生成）","");map.put(key,cell.getColumnIndex());}
  return map;
 }
 private int column(Map<String,Integer> columns,String... aliases){
  for(String a:aliases){Integer i=columns.get(a.toLowerCase(Locale.ROOT));if(i!=null)return i;}return -1;
 }
 private String cell(Row row,int index,DataFormatter formatter){
  if(index<0)return "";Cell c=row.getCell(index,Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
  return c==null?"":formatter.formatCellValue(c).trim();
 }
 private UserView view(User u){
  return new UserView(u.getId(),u.getUsername(),u.getDisplayName(),u.getRole(),u.getClassId(),u.getEnabled(),u.getMustChangePassword());
 }
}
