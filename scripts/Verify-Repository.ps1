$ErrorActionPreference = 'Stop'

$repoRoot = (git rev-parse --show-toplevel).Trim()
Push-Location $repoRoot
try {
    $tracked = @(git ls-files)
    $forbiddenPath = '(^|/)(local\.properties|.*\.(apk|aab|jks|keystore|p12|pem|der|mht|mhtml)|1\.txt|google-services\.json)$'
    $failed = $false

    $forbiddenFiles = @($tracked | Where-Object { $_ -match $forbiddenPath })
    if ($forbiddenFiles.Count -gt 0) {
        Write-Error 'Tracked files include a local, credential, capture, signing, or build artifact.'
        $forbiddenFiles | ForEach-Object { Write-Error $_ }
        $failed = $true
    }

    $secretPattern = '(ghp_[A-Za-z0-9]{36}|github_pat_[A-Za-z0-9_]{40,}|sk-[A-Za-z0-9_-]{24,}|AKIA[0-9A-Z]{16}|账号[：:][^;\s]+;密码[：:])'
    $matches = @(git grep -n -I -E $secretPattern -- . ':(exclude)scripts/verify-repository.sh' ':(exclude)scripts/Verify-Repository.ps1' 2>$null)
    if ($LASTEXITCODE -eq 0 -and $matches.Count -gt 0) {
        Write-Error 'Tracked text appears to contain a credential. Remove it before committing.'
        $matches | ForEach-Object { Write-Error $_ }
        $failed = $true
    }

    if ($failed) { exit 1 }

    Write-Output 'Repository file and credential check passed.'
} finally {
    Pop-Location
}

exit 0
