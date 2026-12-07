$ErrorActionPreference = 'Stop'
$runnerPath = Join-Path $PSScriptRoot '..\runner.ps1'
$tokens = $null
$parseErrors = $null
[System.Management.Automation.Language.Parser]::ParseFile($runnerPath,[ref]$tokens,[ref]$parseErrors) | Out-Null
if($parseErrors.Count -gt 0){$parseErrors|ForEach-Object{Write-Error $_.Message};throw 'Windows runner PowerShell syntax validation failed.'}
$content=Get-Content -Raw -LiteralPath $runnerPath
foreach($required in @('New-VHD','-Differencing','New-VM','-Generation 2','Remove-VM','Remove-VMNetworkAdapter','New-PSSession -VMName','Invoke-Command','FixedTimeEquals','https://')){
 if($content -notmatch [regex]::Escape($required)){throw "Required isolation marker missing: $required"}
}
foreach($forbidden in @('Add-VMNetworkAdapter','Invoke-Expression','docker.sock','Process.Start(')){
 if($content -match [regex]::Escape($forbidden)){throw "Unexpected host execution marker found: $forbidden"}
}
Write-Host 'Windows runner syntax and static isolation checks passed.'
