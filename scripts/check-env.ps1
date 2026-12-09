# Checks that everything needed to run Smart Study Organizer is installed and reachable (Windows PowerShell).
# Usage (from the project folder):   powershell -ExecutionPolicy Bypass -File scripts\check-env.ps1
# It only reads; it never installs or changes anything.

Set-Location (Join-Path $PSScriptRoot '..')
$script:ok = 0; $script:warn = 0; $script:fail = 0
function Pass($m) { Write-Host "  [OK]   $m" -ForegroundColor Green; $script:ok++ }
function Note($m) { Write-Host "  [WARN] $m" -ForegroundColor Yellow; $script:warn++ }
function Bad($m)  { Write-Host "  [FAIL] $m" -ForegroundColor Red; $script:fail++ }
function Test-Port($p) {
  try { $c = New-Object Net.Sockets.TcpClient; $c.Connect('127.0.0.1', $p); $c.Close(); return $true } catch { return $false }
}

Write-Host '== Tools =='
if (Get-Command java -ErrorAction SilentlyContinue) {
  $jv = (& java -version 2>&1 | Where-Object { $_ -match 'version' } | Select-Object -First 1).ToString()
  if ($jv -match 'version "(\d+)') { if ([int]$Matches[1] -ge 21) { Pass "Java: $jv" } else { Bad "Java 21 or newer needed, found: $jv" } }
} else { Bad "Java not found. Install JDK 21 (Temurin) and check JAVA_HOME and PATH." }
if (Test-Path backend\mvnw.cmd) { Pass 'Maven wrapper: backend\mvnw.cmd' } else { Bad 'backend\mvnw.cmd is missing' }
if (Get-Command node -ErrorAction SilentlyContinue) {
  $nv = (& node --version); $nvp = $nv.TrimStart('v').Split('.'); $nmaj = [int]$nvp[0]; $nmin = [int]$nvp[1]
  # react-router 8 needs Node.js 22.22 or newer
  if ($nmaj -gt 22 -or ($nmaj -eq 22 -and $nmin -ge 22)) { Pass "Node.js $nv" } else { Bad "Node.js 22.22 or newer needed, found $nv" }
} else { Bad 'Node.js not found. Install the LTS version from nodejs.org.' }
if (Get-Command docker -ErrorAction SilentlyContinue) {
  & docker info *> $null; if ($LASTEXITCODE -eq 0) { Pass 'Docker is running' } else { Note 'Docker is installed but not running (start Docker Desktop).' }
} else { Note 'Docker not found. Optional: needed for the Docker database option and backend integration tests.' }

Write-Host '== Configuration =='
$envVars = @{}
if (Test-Path .env) {
  Pass '.env file exists'
  Get-Content .env | Where-Object { $_ -match '^\s*[A-Z_]+=' } | ForEach-Object { $k, $v = $_ -split '=', 2; $envVars[$k.Trim()] = $v.Trim() }
  if ($envVars['DB_URL']) { Pass 'DB_URL is set' } else { Bad 'DB_URL is empty in .env' }
  if ($envVars['DB_PASSWORD'] -eq 'change_me_locally') { Note 'DB_PASSWORD still has the example value - choose your own.' }
  if (-not $envVars['AI_PROVIDER'] -or $envVars['AI_PROVIDER'] -eq 'none') { Note 'AI_PROVIDER=none: AI features are off (see README > Configure AI).' } else { Pass "AI_PROVIDER=$($envVars['AI_PROVIDER'])" }
} else { Bad '.env not found. Create it with:  Copy-Item .env.example .env   and then edit the values.' }

Write-Host '== Ports =='
if (Test-Port 5432) { Pass 'Something is listening on 5432 (PostgreSQL?)' } else { Bad 'Nothing on port 5432. Start PostgreSQL: docker compose up -d postgres' }
if (Test-Port 8080) {
  try { Invoke-WebRequest -UseBasicParsing http://localhost:8080/actuator/health -TimeoutSec 3 | Out-Null; Pass 'Backend is running on 8080 and healthy' }
  catch { Note 'Port 8080 is used by something that is not this backend.' }
} else { Pass 'Port 8080 is free for the backend' }
if (Test-Port 5173) { Note 'Port 5173 is in use (the frontend may already be running).' } else { Pass 'Port 5173 is free for the frontend' }

Write-Host ''
Write-Host "Summary: $script:ok OK, $script:warn warnings, $script:fail problems."
if ($script:fail -gt 0) { exit 1 }
