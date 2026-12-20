@echo off
setlocal
cd /d "%~dp0"
powershell.exe -NoProfile -Command "Get-NetTCPConnection -State Listen -LocalAddress 127.0.0.1 -LocalPort 18442 -ErrorAction SilentlyContinue | ForEach-Object { $server=Get-CimInstance Win32_Process -Filter ('ProcessId='+$_.OwningProcess); if($server.Name -eq 'java.exe' -and $server.CommandLine -match 'app\.saakshi\.laptop\.RunnerKt$'){Stop-Process -Id $server.ProcessId} }"
