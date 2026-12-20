$ErrorActionPreference = 'Stop'
$targets = @(
    @{ Port=15175; Name='node.exe'; Pattern='serve-resident-preview.mjs' },
    @{ Port=18082; Name='java.exe'; Pattern='bluemoon.jar' }
)
$ids = @()
foreach ($target in $targets) {
    $listener = Get-NetTCPConnection -LocalPort $target.Port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
    if (!$listener) { continue }
    $process = Get-CimInstance Win32_Process -Filter "ProcessId=$($listener.OwningProcess)"
    if ($process.Name -ne $target.Name -or $process.CommandLine -notmatch $target.Pattern) {
        throw "Cổng $($target.Port) thuộc tiến trình khác. Dừng thủ công nếu phù hợp."
    }
    $ids += $process.ProcessId
}
foreach ($id in $ids) { Stop-Process -Id $id }
Write-Host 'Đã dừng preview. MySQL và volume được giữ nguyên.'
