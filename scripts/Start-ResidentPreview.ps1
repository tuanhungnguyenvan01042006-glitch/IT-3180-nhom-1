param([switch]$Rebuild, [string]$MavenExecutable = '.\mvnw.cmd', [string]$NpmExecutable = 'npm.cmd')
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$runtime = Join-Path $root 'local-data/runtime'
$jar = Join-Path $runtime 'bluemoon.jar'
$container = 'bluemoon-resident-persistent'
foreach ($port in @(15175,18082)) {
    if (Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue) {
        throw "Cổng $port đang được sử dụng. Bản preview có thể đã chạy tại http://127.0.0.1:15175."
    }
}
$names = @(docker ps -a --format '{{.Names}}')
if ($LASTEXITCODE -ne 0 -or $names -notcontains $container) { throw "Không tìm thấy $container. Kiểm tra Docker Desktop." }
docker start $container | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'Không khởi động được MySQL preview.' }
$ready = $false
for ($i=0; $i -lt 60; $i++) {
    docker exec $container sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot -h127.0.0.1 -e "SELECT 1"' 2>$null | Out-Null
    if ($LASTEXITCODE -eq 0) { $ready=$true; break }
    Start-Sleep -Seconds 2
}
if (!$ready) { throw 'MySQL chưa sẵn sàng.' }
New-Item -ItemType Directory -Path $runtime -Force | Out-Null
if ($Rebuild -or !(Test-Path -LiteralPath $jar)) {
    Push-Location (Join-Path $root 'backend')
    try {
        & $MavenExecutable --batch-mode -q -DskipTests package
        if ($LASTEXITCODE -ne 0) { throw 'Build backend thất bại.' }
        Copy-Item -LiteralPath 'target/bluemoon-0.0.1-SNAPSHOT.jar' -Destination $jar -Force
    } finally { Pop-Location }
}
$frontend = Join-Path $root 'frontend'
$uiDist = Join-Path $runtime 'ui-dist'
if ($Rebuild -or !(Test-Path -LiteralPath (Join-Path $uiDist 'index.html'))) {
    Push-Location $frontend
    try {
        if (!(Test-Path -LiteralPath 'node_modules/vite/bin/vite.js')) {
            & $NpmExecutable ci
            if ($LASTEXITCODE -ne 0) { throw 'Cài frontend thất bại.' }
        }
        & $NpmExecutable run build
        if ($LASTEXITCODE -ne 0) { throw 'Build frontend thất bại.' }
        New-Item -ItemType Directory -Path $uiDist -Force | Out-Null
        Copy-Item -Path 'dist/*' -Destination $uiDist -Recurse -Force
    } finally { Pop-Location }
}
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'serve-resident-preview.mjs') -Destination $runtime -Force
$settings = @{}
foreach ($item in (docker inspect $container --format '{{json .Config.Env}}' | ConvertFrom-Json)) {
    $key,$value = $item -split '=',2
    $settings[$key] = $value
}
if ($settings['MYSQL_DATABASE'] -ne 'bluemoon_demo') { throw 'Database preview không đúng cấu hình.' }
$variables = @('DB_URL','DB_USERNAME','DB_PASSWORD','SPRING_PROFILES_ACTIVE','SERVER_PORT')
$previous = @{}
foreach ($key in $variables) { $previous[$key] = [Environment]::GetEnvironmentVariable($key,'Process') }
try {
    $env:DB_URL = 'jdbc:mysql://127.0.0.1:61291/bluemoon_demo?allowPublicKeyRetrieval=true&useSSL=false'
    $env:DB_USERNAME = $settings['MYSQL_USER']
    $env:DB_PASSWORD = $settings['MYSQL_PASSWORD']
    $env:SPRING_PROFILES_ACTIVE = 'apartments'
    $env:SERVER_PORT = '18082'
    $backend = Start-Process -FilePath (Get-Command java -ErrorAction Stop).Source -ArgumentList '-jar','bluemoon.jar' -WorkingDirectory $runtime -WindowStyle Hidden -RedirectStandardOutput (Join-Path $runtime 'backend.log') -RedirectStandardError (Join-Path $runtime 'backend-error.log') -PassThru
} finally {
    foreach ($key in $variables) { [Environment]::SetEnvironmentVariable($key,$previous[$key],'Process') }
}
$ready = $false
for ($i=0; $i -lt 60; $i++) {
    if ($backend.HasExited) { break }
    try { $null=Invoke-WebRequest 'http://127.0.0.1:18082/api/auth/csrf' -TimeoutSec 2; $ready=$true; break } catch {}
    Start-Sleep -Seconds 2
}
if (!$ready) { throw "Backend chưa sẵn sàng. Xem log trong $runtime" }
$ui = Start-Process -FilePath (Get-Command node -ErrorAction Stop).Source -ArgumentList 'serve-resident-preview.mjs' -WorkingDirectory $runtime -WindowStyle Hidden -RedirectStandardOutput (Join-Path $runtime 'frontend.log') -RedirectStandardError (Join-Path $runtime 'frontend-error.log') -PassThru
$ready = $false
for ($i=0; $i -lt 30; $i++) {
    if ($ui.HasExited) { break }
    try { $null=Invoke-WebRequest 'http://127.0.0.1:15175/api/auth/csrf' -TimeoutSec 2; $ready=$true; break } catch {}
    Start-Sleep -Seconds 1
}
if (!$ready) { throw "Frontend chưa sẵn sàng. Xem log trong $runtime" }
Write-Host "Preview: http://127.0.0.1:15175/ (backend PID $($backend.Id), frontend PID $($ui.Id))"
