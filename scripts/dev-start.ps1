# Optional helper (Windows): starts PostgreSQL (Docker), the backend and the frontend.
# Usage: powershell -ExecutionPolicy Bypass -File scripts\dev-start.ps1
Set-Location (Join-Path $PSScriptRoot '..')
if (-not (Test-Path .env)) { Write-Host 'Create .env first:  Copy-Item .env.example .env'; exit 1 }
if (Get-Command docker -ErrorAction SilentlyContinue) { docker compose up -d postgres }
$backend = Start-Process -PassThru -FilePath 'cmd.exe' -ArgumentList '/c', 'mvnw.cmd spring-boot:run' -WorkingDirectory (Resolve-Path backend)
Write-Host 'Waiting for the backend on http://localhost:8080 ...'
for ($i = 0; $i -lt 90; $i++) {
  try { Invoke-WebRequest -UseBasicParsing http://localhost:8080/actuator/health -TimeoutSec 2 | Out-Null; break } catch { Start-Sleep 2 }
}
Set-Location frontend
if (-not (Test-Path node_modules)) { npm install }
Write-Host 'Open http://localhost:5173 in your browser. Close the backend window to stop it.'
try { npm run dev } finally { Stop-Process -Id $backend.Id -ErrorAction SilentlyContinue }
