param(
    [switch]$SkipRepositoryCheck
)

$ErrorActionPreference = 'Stop'
$repoRoot = (git rev-parse --show-toplevel).Trim()

if (-not $SkipRepositoryCheck) {
    & powershell -ExecutionPolicy Bypass -File (Join-Path $repoRoot 'scripts/Verify-Repository.ps1')
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

Push-Location (Join-Path $repoRoot 'android')
try {
    & .\gradlew.bat test lint :app:assembleDebug :app:assembleRelease --stacktrace
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
} finally {
    Pop-Location
}

Write-Output 'Android verification passed.'
