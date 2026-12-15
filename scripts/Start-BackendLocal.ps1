param([string]$MavenExecutable = '.\mvnw.cmd', [switch]$Demo)
$ErrorActionPreference = 'Stop'
$taskRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$taskEnvPath = Join-Path $taskRoot '.env'
$taskVariables = @('DB_URL', 'DB_USERNAME', 'DB_PASSWORD')
$taskPrevious = @{}
foreach ($taskName in $taskVariables) {
    $taskPrevious[$taskName] = [Environment]::GetEnvironmentVariable($taskName, 'Process')
}
try {
    $taskConfig = @{}
    if (Test-Path -LiteralPath $taskEnvPath) {
        foreach ($taskLine in [IO.File]::ReadAllLines($taskEnvPath)) {
            if ($taskLine -match '^\s*(MYSQL_USER|MYSQL_PASSWORD)\s*=(.*)$') {
                $taskKey = $Matches[1]
                $taskValue = $Matches[2].Trim()
                if ($taskValue.Length -ge 2 -and (($taskValue.StartsWith('"') -and $taskValue.EndsWith('"')) -or ($taskValue.StartsWith("'") -and $taskValue.EndsWith("'")))) {
                    $taskValue = $taskValue.Substring(1, $taskValue.Length - 2)
                }
                $taskConfig[$taskKey] = $taskValue
            }
        }
    }
    if ($Demo) { $env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/bluemoon_demo' }
    elseif (-not $env:DB_URL) { $env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/bluemoon' }
    if (-not $env:DB_USERNAME) { $env:DB_USERNAME = $taskConfig['MYSQL_USER'] }
    if (-not $env:DB_PASSWORD) { $env:DB_PASSWORD = $taskConfig['MYSQL_PASSWORD'] }
    if (-not $env:DB_USERNAME -or -not $env:DB_PASSWORD) {
        throw 'Set DB_USERNAME/DB_PASSWORD or MYSQL_USER/MYSQL_PASSWORD in the root .env file. Values are never printed.'
    }
    Push-Location (Join-Path $taskRoot 'backend')
    try {
        $taskNativePreference = $ErrorActionPreference
        $ErrorActionPreference = 'Continue'
        try {
            $taskProfiles = if ($Demo) { '-Dspring-boot.run.profiles=apartments,local-demo' } else { '-Dspring-boot.run.profiles=apartments' }
            & $MavenExecutable --batch-mode $taskProfiles spring-boot:run; $taskExit = $LASTEXITCODE
        }
        finally { $ErrorActionPreference = $taskNativePreference }
        if ($taskExit -ne 0) { throw "Backend exited with code $taskExit" }
    } finally { Pop-Location }
} finally {
    foreach ($taskName in $taskVariables) {
        [Environment]::SetEnvironmentVariable($taskName, $taskPrevious[$taskName], 'Process')
    }
}
