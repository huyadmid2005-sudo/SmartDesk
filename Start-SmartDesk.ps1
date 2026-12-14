$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
function Check-Exit { if ($LASTEXITCODE -ne 0) { throw "Command failed (exit $LASTEXITCODE). Check the messages above." } }
function New-Secret { $bytes = New-Object byte[] 32; $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create(); try { $rng.GetBytes($bytes); return [Convert]::ToBase64String($bytes) } finally { $rng.Dispose() } }
docker info --format '{{.ServerVersion}}'; Check-Exit
docker compose version; Check-Exit
if (!(Test-Path '.env')) {
  $root = (New-Secret).Replace('+','-').Replace('/','_').TrimEnd('=')
  $db = (New-Secret).Replace('+','-').Replace('/','_').TrimEnd('=')
  $jwt = New-Secret
  $ai = (New-Secret).Replace('+','-').Replace('/','_').TrimEnd('=')
  $demo = 'Demo-' + (New-Secret).Replace('+','-').Replace('/','_').TrimEnd('=').Substring(0,16)
  @("MYSQL_ROOT_PASSWORD=$root", "DB_PASSWORD=$db", "JWT_SECRET=$jwt", "AI_SERVICE_TOKEN=$ai", 'AI_REQUESTS_PER_MINUTE=120', 'AI_CHAT_MODE=extractive', 'AI_SUMMARY_MODE=extractive', 'DEV_INIT_ACCOUNTS=true', "DEV_PASSWORD=$demo") | Set-Content -Encoding ASCII '.env'
  Write-Host 'Generated .env for local demo.'
}
docker compose config --quiet; Check-Exit
docker compose up -d --build --wait --wait-timeout 300; Check-Exit
docker compose ps; Check-Exit
Write-Host 'SmartDesk: http://localhost:3000/login'
Write-Host 'Demo email: employee@smartdesk.example (also manager, agent, director, admin)'
$pw = Get-Content '.env' | Where-Object { $_ -match '^DEV_PASSWORD=' } | Select-Object -First 1
if ($pw) { Write-Host ('Initial demo password: ' + $pw.Substring(13)) }
Write-Host 'If you changed account passwords, use the changed passwords instead.'
Start-Process 'http://localhost:3000/login'
