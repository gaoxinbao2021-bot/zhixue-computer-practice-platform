#requires -Version 7.0
#requires -RunAsAdministrator
[CmdletBinding()]
param()
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$script:Token = $env:WINDOWS_RUNNER_TOKEN
$script:BaseVhdx = $env:WINDOWS_RUNNER_BASE_VHDX
$script:WorkRoot = if ($env:WINDOWS_RUNNER_WORK_ROOT) { $env:WINDOWS_RUNNER_WORK_ROOT } else { 'D:\Zhixue\HyperVJobs' }
$script:GuestUser = if ($env:WINDOWS_RUNNER_GUEST_USER) { $env:WINDOWS_RUNNER_GUEST_USER } else { 'ZhixueStudent' }
$script:GuestPassword = $env:WINDOWS_RUNNER_GUEST_PASSWORD
$script:Prefix = if ($env:WINDOWS_RUNNER_HTTPS_PREFIX) { $env:WINDOWS_RUNNER_HTTPS_PREFIX } else { 'https://+:8091/' }
$script:VmMemoryBytes = 2GB
$script:VmCpuCount = 2
$script:VmBootTimeoutSeconds = 180
$script:MaxTimeoutSeconds = 15
$script:MaxBodyBytes = 150000
$script:MaxOutputChars = 12000

function Assert-Configuration {
 if ([string]::IsNullOrWhiteSpace($script:Token) -or $script:Token.Length -lt 32) { throw 'WINDOWS_RUNNER_TOKEN must contain at least 32 characters.' }
 if ([string]::IsNullOrWhiteSpace($script:GuestPassword)) { throw 'WINDOWS_RUNNER_GUEST_PASSWORD is required.' }
 if (-not (Test-Path -LiteralPath $script:BaseVhdx -PathType Leaf)) { throw 'WINDOWS_RUNNER_BASE_VHDX must point to a sealed Windows Server guest VHDX.' }
 if (-not $script:Prefix.StartsWith('https://',[StringComparison]::OrdinalIgnoreCase)) { throw 'The Windows runner listener must use HTTPS.' }
 Import-Module Hyper-V -ErrorAction Stop
 New-Item -ItemType Directory -Path $script:WorkRoot -Force | Out-Null
}
function Send-JsonResponse {
 param([System.Net.HttpListenerResponse]$Response,[int]$StatusCode,[object]$Value)
 $bytes=[System.Text.Encoding]::UTF8.GetBytes(($Value | ConvertTo-Json -Depth 8 -Compress))
 $Response.StatusCode=$StatusCode;$Response.ContentType='application/json; charset=utf-8';$Response.ContentLength64=$bytes.Length
 $Response.OutputStream.Write($bytes,0,$bytes.Length);$Response.OutputStream.Close()
}
function Test-RunnerToken {
 param([string]$Supplied)
 if ([string]::IsNullOrEmpty($Supplied)) { return $false }
 $a=[System.Text.Encoding]::UTF8.GetBytes($script:Token);$b=[System.Text.Encoding]::UTF8.GetBytes($Supplied)
 if($a.Length -ne $b.Length){return $false}
 return [System.Security.Cryptography.CryptographicOperations]::FixedTimeEquals($a,$b)
}
function Limit-Text {
 param([AllowNull()][string]$Value)
 if($null -eq $Value){return ''}
 if($Value.Length -le $script:MaxOutputChars){return $Value}
 return $Value.Substring(0,$script:MaxOutputChars)+[Environment]::NewLine+'[output truncated]'
}
function Invoke-GuestStage {
 param([System.Management.Automation.Runspaces.PSSession]$Session,[string]$ScriptText,[string]$WorkingDirectory,[int]$TimeoutSeconds)
 if([string]::IsNullOrWhiteSpace($ScriptText)){return [pscustomobject]@{exitCode=0;output='';errorMessage=$null;timedOut=$false;elapsedMs=0}}
 $guestScript={
  param([string]$Text,[string]$Directory)
  $ErrorActionPreference='Stop';Set-Location -LiteralPath $Directory
  try{
   $items=@(& ([scriptblock]::Create($Text)) *>&1)
   $nativeCode=if($null -eq $LASTEXITCODE){0}else{[int]$LASTEXITCODE}
   $output=($items|ForEach-Object{[string]$_}) -join [Environment]::NewLine
   [pscustomobject]@{exitCode=$nativeCode;output=$output;errorMessage=$null;timedOut=$false}
  }catch{[pscustomobject]@{exitCode=1;output='';errorMessage=$_.Exception.Message;timedOut=$false}}
 }
 $clock=[System.Diagnostics.Stopwatch]::StartNew();$job=$null
 try{
  $job=Invoke-Command -Session $Session -ScriptBlock $guestScript -ArgumentList $ScriptText,$WorkingDirectory -AsJob -ErrorAction Stop
  $finished=Wait-Job -Job $job -Timeout $TimeoutSeconds
  if(-not $finished){Stop-Job -Job $job -ErrorAction SilentlyContinue;return [pscustomobject]@{exitCode=-1;output='';errorMessage='Execution timed out.';timedOut=$true;elapsedMs=[long]$clock.ElapsedMilliseconds}}
  $result=Receive-Job -Job $job -ErrorAction Stop | Select-Object -Last 1
  if($null -eq $result){return [pscustomobject]@{exitCode=1;output='';errorMessage='Guest returned no result.';timedOut=$false;elapsedMs=[long]$clock.ElapsedMilliseconds}}
  return [pscustomobject]@{exitCode=[int]$result.exitCode;output=(Limit-Text ([string]$result.output));errorMessage=$result.errorMessage;timedOut=$false;elapsedMs=[long]$clock.ElapsedMilliseconds}
 }finally{if($job){Remove-Job -Job $job -Force -ErrorAction SilentlyContinue};$clock.Stop()}
}
function New-IsolatedGuest {
 param([string]$VmName,[string]$JobPath)
 $childDisk=Join-Path $JobPath 'guest-differencing.vhdx'
 New-VHD -Path $childDisk -ParentPath $script:BaseVhdx -Differencing | Out-Null
 New-VM -Name $VmName -Generation 2 -NoVHD -Path $JobPath -MemoryStartupBytes $script:VmMemoryBytes | Out-Null
 Add-VMHardDiskDrive -VMName $VmName -Path $childDisk
 Set-VMProcessor -VMName $VmName -Count $script:VmCpuCount
 Set-VMMemory -VMName $VmName -DynamicMemoryEnabled $false -StartupBytes $script:VmMemoryBytes
 Set-VM -VMName $VmName -AutomaticStopAction TurnOff -CheckpointType Disabled -AutomaticCheckpointsEnabled $false | Out-Null
 Get-VM -Name $VmName | Get-VMNetworkAdapter | Remove-VMNetworkAdapter -Confirm:$false -ErrorAction SilentlyContinue
 if(@(Get-VM -Name $VmName | Get-VMNetworkAdapter).Count -gt 0){throw 'The evaluation VM still has a virtual network adapter.'}
 Start-VM -Name $VmName | Out-Null
}
function New-GuestSession {
 param([string]$VmName,[pscredential]$Credential)
 $deadline=[DateTime]::UtcNow.AddSeconds($script:VmBootTimeoutSeconds)
 do{try{return New-PSSession -VMName $VmName -Credential $Credential -ErrorAction Stop}
  catch{if([DateTime]::UtcNow -ge $deadline){throw 'PowerShell Direct could not connect before the VM startup deadline.'};Start-Sleep -Seconds 3}
 }while($true)
}
function Invoke-WindowsEvaluation {
 param([hashtable]$Request)
 if($Request.shell -ne 'WINDOWS_POWERSHELL'){throw 'Unsupported shell for the Windows Hyper-V runner.'}
 if(-not ($Request.timeoutSeconds -is [int]) -or $Request.timeoutSeconds -lt 1 -or $Request.timeoutSeconds -gt $script:MaxTimeoutSeconds){throw 'timeoutSeconds must be between 1 and 15.'}
 foreach($name in @('setupScript','commandScript','validationScript')){if(-not ($Request[$name] -is [string]) -or $Request[$name].Length -gt 30000){throw 'A script is invalid or exceeds the limit.'}}
 if([string]::IsNullOrWhiteSpace($Request.commandScript) -or [string]::IsNullOrWhiteSpace($Request.validationScript)){throw 'commandScript and validationScript are required.'}
 $jobId=[guid]::NewGuid().ToString('N');$vmName="ZhixueEval-$jobId";$jobPath=Join-Path $script:WorkRoot $jobId
 New-Item -ItemType Directory -Path $jobPath -Force | Out-Null
 $session=$null;$result=[ordered]@{phase='';setupExitCode=0;commandExitCode=-1;validationExitCode=-1;commandOutput='';commandStderr='';validationOutput='';validationStderr='';timedOut=$false;errorMessage=$null;elapsedMs=0}
 try{
  New-IsolatedGuest -VmName $vmName -JobPath $jobPath
  $credential=[pscredential]::new(".\$($script:GuestUser)",(ConvertTo-SecureString $script:GuestPassword -AsPlainText -Force))
  $session=New-GuestSession -VmName $vmName -Credential $credential
  $guestWork=Invoke-Command -Session $session -ScriptBlock {param($Id)$d=Join-Path $env:TEMP "Zhixue-$Id";New-Item -ItemType Directory -Path $d -Force|Out-Null;return $d} -ArgumentList $jobId -ErrorAction Stop
  $setup=Invoke-GuestStage -Session $session -ScriptText ([string]$Request.setupScript) -WorkingDirectory ([string]$guestWork) -TimeoutSeconds $Request.timeoutSeconds
  $result.setupExitCode=$setup.exitCode
  if($setup.timedOut -or $setup.exitCode -ne 0){$result.phase='setup';$result.timedOut=$setup.timedOut;$result.errorMessage=if($setup.errorMessage){$setup.errorMessage}else{'Guest setup failed.'};return [pscustomobject]$result}
  $command=Invoke-GuestStage -Session $session -ScriptText ([string]$Request.commandScript) -WorkingDirectory ([string]$guestWork) -TimeoutSeconds $Request.timeoutSeconds
  $result.commandExitCode=$command.exitCode;$result.commandOutput=$command.output;$result.commandStderr=$command.errorMessage
  if($command.timedOut){$result.phase='command';$result.timedOut=$true;$result.errorMessage='Student command exceeded the time limit.';return [pscustomobject]$result}
  $validation=Invoke-GuestStage -Session $session -ScriptText ([string]$Request.validationScript) -WorkingDirectory ([string]$guestWork) -TimeoutSeconds $Request.timeoutSeconds
  $result.validationExitCode=$validation.exitCode;$result.validationOutput=$validation.output;$result.validationStderr=$validation.errorMessage
  if($validation.timedOut){$result.phase='validation';$result.timedOut=$true;$result.errorMessage='Teacher validation script exceeded the time limit.'}
  return [pscustomobject]$result
 }catch{$result.phase='runner';$result.errorMessage='Windows Hyper-V runner error: '+$_.Exception.Message;return [pscustomobject]$result}
 finally{
  if($session){Remove-PSSession -Session $session -ErrorAction SilentlyContinue}
  $vm=Get-VM -Name $vmName -ErrorAction SilentlyContinue
  if($vm){if($vm.State -ne 'Off'){Stop-VM -VM $vm -TurnOff -Force -ErrorAction SilentlyContinue|Out-Null};Remove-VM -VM $vm -Force -ErrorAction SilentlyContinue}
  Remove-Item -LiteralPath $jobPath -Recurse -Force -ErrorAction SilentlyContinue
 }
}
function Start-RunnerListener {
 Assert-Configuration
 $listener=[System.Net.HttpListener]::new();$listener.Prefixes.Add($script:Prefix);$listener.Start()
 Write-Host "Zhixue Windows Hyper-V runner listening on $script:Prefix"
 while($listener.IsListening){
  $context=$null
  try{
   $context=$listener.GetContext();$request=$context.Request
   if($request.HttpMethod -eq 'GET' -and $request.Url.AbsolutePath -eq '/health'){Send-JsonResponse $context.Response 200 @{status='UP';shells=@('WINDOWS_POWERSHELL');isolation='one-hyperv-vm-per-testcase'};continue}
   if($request.HttpMethod -ne 'POST' -or $request.Url.AbsolutePath -ne '/evaluate'){Send-JsonResponse $context.Response 404 @{message='not found'};continue}
   if(-not (Test-RunnerToken $request.Headers['X-Runner-Token'])){Send-JsonResponse $context.Response 401 @{message='unauthorized'};continue}
   if($request.ContentLength64 -lt 1 -or $request.ContentLength64 -gt $script:MaxBodyBytes){Send-JsonResponse $context.Response 413 @{message='request body invalid'};continue}
   $reader=[System.IO.StreamReader]::new($request.InputStream,$request.ContentEncoding);try{$body=$reader.ReadToEnd()}finally{$reader.Dispose()}
   $payload=ConvertFrom-Json -InputObject $body -AsHashtable
   $result=Invoke-WindowsEvaluation -Request $payload
   Send-JsonResponse $context.Response 200 $result
  }catch{
   if($context -and $context.Response.OutputStream.CanWrite){try{Send-JsonResponse $context.Response 500 @{message='Windows runner internal error'}}catch{}}
   Write-Warning ('Runner request failed: '+$_.Exception.Message)
  }
 }
 $listener.Stop();$listener.Close()
}
Start-RunnerListener
