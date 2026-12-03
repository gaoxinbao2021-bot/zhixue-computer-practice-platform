#!/usr/bin/env python3
import hmac,json,os,random,re,resource,shutil,signal,subprocess,tempfile,time
from http.server import BaseHTTPRequestHandler,HTTPServer
TOKEN=os.environ.get("COMMAND_RUNNER_TOKEN","");PORT=int(os.environ.get("COMMAND_RUNNER_PORT","8090"));ROOT=os.environ.get("COMMAND_RUNNER_WORKSPACE","/workspace")
MAX_BODY=140000;MAX_SCRIPT=30000;MAX_OUTPUT=12000;SHELLS={"BASH","POWERSHELL"}
class RequestError(ValueError):pass
def validate(d):
 if not isinstance(d,dict):raise RequestError("JSON object required")
 shell=str(d.get("shell","")).upper();timeout=d.get("timeoutSeconds",5)
 if shell not in SHELLS:raise RequestError("unsupported shell")
 if not isinstance(timeout,int) or not 1<=timeout<=15:raise RequestError("timeout must be 1..15 seconds")
 for k in ("setupScript","commandScript","validationScript"):
  if not isinstance(d.get(k,""),str) or len(d.get(k,""))>MAX_SCRIPT:raise RequestError("script invalid or too large")
 if not d["commandScript"].strip() or not d["validationScript"].strip():raise RequestError("command and validation scripts required")
 return shell,timeout
def network_guard():
 subprocess.run(["iptables","-I","OUTPUT","1","-m","owner","!","--uid-owner","0","-j","REJECT"],check=True)
 subprocess.run(["ip6tables","-I","OUTPUT","1","-m","owner","!","--uid-owner","0","-j","REJECT"],check=True)
def child_setup(uid,shell):
 resource.setrlimit(resource.RLIMIT_CPU,(15,15));resource.setrlimit(resource.RLIMIT_FSIZE,(2*1024*1024,2*1024*1024))
 # PowerShell's .NET runtime needs more descriptors than a minimal Bash process.
 nofile_limit=256 if shell=="POWERSHELL" else 32
 resource.setrlimit(resource.RLIMIT_NOFILE,(nofile_limit,nofile_limit))
 if os.geteuid()==0:
  # The production runner uses a unique UID per job, so NPROC is scoped to that job.
  # CI/unit tests run unprivileged under a shared runner UID; container pids_limit remains the outer guard there.
  try:resource.setrlimit(resource.RLIMIT_NPROC,(24,24))
  except (ValueError,OSError):pass
  os.setgroups([]);os.setgid(uid);os.setuid(uid)
def capture(f):
 f.flush();f.seek(0);raw=f.read(MAX_OUTPUT+1);return raw[:MAX_OUTPUT].decode("utf-8",errors="replace")+("\n[output truncated]" if len(raw)>MAX_OUTPUT else "")
def stage(shell,script,cwd,uid,timeout):
 if not script.strip():return {"exit":0,"out":"","err":"","timeout":False,"ms":0}
 if shell=="BASH":cmd=["/bin/bash","--noprofile","--norc","-s"];source=script
 else:cmd=["/usr/bin/pwsh","-NoLogo","-NoProfile","-NonInteractive","-Command","-"];source="$ErrorActionPreference='Stop'\n$PSNativeCommandUseErrorActionPreference=$true\n"+script
 env={"PATH":"/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin","HOME":cwd,"TMPDIR":cwd,"LANG":"C.UTF-8","LC_ALL":"C.UTF-8"};started=time.monotonic()
 with tempfile.TemporaryFile() as out,tempfile.TemporaryFile() as err:
  p=subprocess.Popen(cmd,cwd=cwd,env=env,stdin=subprocess.PIPE,stdout=out,stderr=err,close_fds=True,start_new_session=True,preexec_fn=lambda:child_setup(uid,shell))
  try:p.communicate(input=source.encode(),timeout=max(.2,timeout));timed=False
  except subprocess.TimeoutExpired:
   timed=True
   try:os.killpg(p.pid,signal.SIGKILL)
   except ProcessLookupError:pass
   try:p.wait(timeout=1)
   except subprocess.TimeoutExpired:p.kill();p.wait(timeout=1)
  return {"exit":-1 if timed else int(p.returncode or 0),"out":capture(out),"err":capture(err),"timeout":timed,"ms":int((time.monotonic()-started)*1000)}
def cleanup_uid(uid):
 if os.geteuid()!=0:return
 for name in os.listdir("/proc"):
  if not name.isdigit():continue
  pid=int(name)
  if pid<=1 or pid==os.getpid():continue
  try:
   status=open(f"/proc/{pid}/status",encoding="utf-8").read();m=re.search(r"^Uid:\s+(\d+)",status,re.M)
   if m and int(m.group(1))==uid:os.kill(pid,signal.SIGKILL)
  except (FileNotFoundError,PermissionError,ProcessLookupError,ValueError):pass
def evaluate(d):
 shell,timeout=validate(d);os.makedirs(ROOT,exist_ok=True);work=tempfile.mkdtemp(prefix="job-",dir=ROOT);uid=random.SystemRandom().randint(100000,2000000000) if os.geteuid()==0 else os.getuid()
 if os.geteuid()==0:os.chown(work,uid,uid);os.chmod(work,0o700)
 elapsed=0
 result={"phase":"","setupExitCode":0,"commandExitCode":-1,"validationExitCode":-1,"commandOutput":"","commandStderr":"","validationOutput":"","validationStderr":"","timedOut":False,"errorMessage":None,"elapsedMs":0}
 try:
  setup=stage(shell,d.get("setupScript",""),work,uid,timeout);elapsed+=setup["ms"];result["setupExitCode"]=setup["exit"]
  if setup["timeout"] or setup["exit"]!=0:result.update(phase="setup",timedOut=setup["timeout"],errorMessage="setup failed or timed out",elapsedMs=elapsed);return result
  run=stage(shell,d["commandScript"],work,uid,timeout);elapsed+=run["ms"];result.update(commandExitCode=run["exit"],commandOutput=run["out"],commandStderr=run["err"])
  if run["timeout"]:result.update(phase="command",timedOut=True,errorMessage="command timed out",elapsedMs=elapsed);return result
  check=stage(shell,d["validationScript"],work,uid,timeout);elapsed+=check["ms"];result.update(validationExitCode=check["exit"],validationOutput=check["out"],validationStderr=check["err"],timedOut=check["timeout"],elapsedMs=elapsed)
  if check["timeout"]:result.update(phase="validation",errorMessage="validation timed out")
  return result
 except Exception as exc:result.update(phase=result["phase"] or "runner",errorMessage="runner error: "+type(exc).__name__,elapsedMs=elapsed);return result
 finally:
  cleanup_uid(uid)
  try:os.chmod(work,0o700);shutil.rmtree(work,ignore_errors=True)
  except OSError:pass
class Handler(BaseHTTPRequestHandler):
 server_version="ZhixueCommandRunner"
 def send_json(self,status,data):
  body=json.dumps(data,ensure_ascii=False).encode();self.send_response(status);self.send_header("Content-Type","application/json; charset=utf-8");self.send_header("Content-Length",str(len(body)));self.end_headers();self.wfile.write(body)
 def do_GET(self):
  if self.path=="/health":self.send_json(200,{"status":"UP","shells":sorted(SHELLS)})
  else:self.send_json(404,{"message":"not found"})
 def do_POST(self):
  if self.path!="/evaluate":self.send_json(404,{"message":"not found"});return
  if not hmac.compare_digest(self.headers.get("X-Runner-Token",""),TOKEN):self.send_json(401,{"message":"unauthorized"});return
  try:
   size=int(self.headers.get("Content-Length","0"))
   if not 0<size<=MAX_BODY:raise RequestError("invalid request size")
   data=json.loads(self.rfile.read(size).decode());validate(data);self.send_json(200,evaluate(data))
  except (RequestError,json.JSONDecodeError,UnicodeDecodeError) as exc:self.send_json(400,{"message":str(exc)})
  except Exception:self.send_json(500,{"message":"runner error"})
 def log_message(self,*args):return
if __name__=="__main__":
 if not TOKEN:raise SystemExit("COMMAND_RUNNER_TOKEN is required")
 os.makedirs(ROOT,exist_ok=True);network_guard();HTTPServer(("0.0.0.0",PORT),Handler).serve_forever()
