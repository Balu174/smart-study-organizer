# Builds dist\smart-study-organizer-v1.0.0-source.zip from the files Git tracks (plus new, non-ignored files).
# .gitignore hides .env, node_modules, target, storage, logs and reports, so none of those can enter the ZIP.
param([string]$Version = "1.0.0")
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")
New-Item -ItemType Directory -Force dist | Out-Null
$out = "dist\smart-study-organizer-v$Version-source.zip"
if (Test-Path $out) { Remove-Item $out }
$skip = '^(backend/)?storage/|(^|/)(node_modules|target|dist|release|\.git|\.idea|\.vscode|playwright-report|test-results)/|(^|/)\.env$|\.log$|\.DS_Store$|Thumbs\.db$'
$files = git ls-files -co --exclude-standard | Where-Object { $_ -and ($_ -notmatch $skip) -and ($_ -notmatch '(^|/)\.env\.(?!example$)') }
# Compress-Archive flattens folders for file lists, so use .NET directly to keep the paths.
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open((Join-Path (Get-Location) $out), 'Create')
foreach ($f in $files) { [void][System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, (Join-Path (Get-Location) $f), $f) }
$zip.Dispose()
Write-Host "Created $out"
