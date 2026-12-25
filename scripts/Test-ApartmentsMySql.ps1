param([string]$Tests = '*', [string]$MavenExecutable = '.\mvnw.cmd')
$ErrorActionPreference = 'Stop'
$taskContainer = 'bluemoon-us05-' + [guid]::NewGuid().ToString('N').Substring(0,12)
$taskPassword = [guid]::NewGuid().ToString('N')
$taskRootPassword = [guid]::NewGuid().ToString('N')
$taskVariables = @('TEST_DB_URL','TEST_DB_USERNAME','TEST_DB_PASSWORD','APARTMENTS_TEST_DB_URL','APARTMENTS_TEST_DB_USERNAME','APARTMENTS_TEST_DB_PASSWORD','APARTMENTS_SCHEMA_DB_URL','ACCOUNT_V2_MIGRATION_DB_URL','ACCOUNT_BASELINE_MIGRATION_DB_URL','FEE_TEST_DB_URL','FEE_TEST_DB_USER','FEE_TEST_DB_PASSWORD','FEE_BROWSER_DB_URL','FEE_BROWSER_DB_USER','FEE_BROWSER_DB_PASSWORD','FEE_MIGRATION_DB_URL','FEE_MIGRATION_DB_USER','FEE_MIGRATION_DB_PASSWORD')
$taskExtraDatabases = @{
    PAYMENT_REMOVAL_DB_URL = 'payment_removal_test'
    ROLE_UPGRADE_DB_URL = 'role_upgrade_test'
    APARTMENT_GUARD_DB_URL = 'apartment_guard_test'
    REPORTING_MIGRATION_DB_URL = 'reporting_migration_test'
    OFFICIAL_HOUSEHOLD_DB_URL = 'official_household_test'
}
$taskVariables += @($taskExtraDatabases.Keys)
$taskPrevious = @{}
foreach ($name in $taskVariables) { $taskPrevious[$name] = [Environment]::GetEnvironmentVariable($name,'Process') }
$taskExit = 1
try {
    docker run --detach --rm --name $taskContainer --tmpfs /var/lib/mysql --env "MYSQL_ROOT_PASSWORD=$taskRootPassword" --env MYSQL_DATABASE=apartments_test --env MYSQL_USER=us05 --env "MYSQL_PASSWORD=$taskPassword" --publish '127.0.0.1::3306' mysql:8.4 | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Cannot start isolated MySQL test container.' }
    Write-Output "Isolated MySQL: $taskContainer (tmpfs, no shared volumes)"
    $taskReady = $false
    for ($attempt = 0; $attempt -lt 25; $attempt++) {
        # Native stderr is redirected outside the pipeline to support Windows PowerShell 5.
        $taskOldPreference = $ErrorActionPreference
        $ErrorActionPreference = 'Continue'
        'SELECT 1;' | docker exec -i $taskContainer sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql --protocol=TCP --host=127.0.0.1 --user=$MYSQL_USER --database=$MYSQL_DATABASE --batch' 2>$null | Out-Null
        $taskProbeExit = $LASTEXITCODE
        $ErrorActionPreference = $taskOldPreference
        if ($taskProbeExit -eq 0) { $taskReady = $true; break }
        Start-Sleep -Seconds 2
    }
    if (-not $taskReady) { throw 'MySQL test container did not become ready.' }
    'CREATE DATABASE fee_test; CREATE DATABASE fee_browser_test; CREATE DATABASE fee_migration_test; GRANT ALL ON fee_test.* TO us05; GRANT ALL ON fee_browser_test.* TO us05; GRANT ALL ON fee_migration_test.* TO us05; CREATE DATABASE baseline_test; CREATE DATABASE schema_test; CREATE DATABASE account_v2_test; CREATE DATABASE account_baseline_test; GRANT ALL ON baseline_test.* TO us05; GRANT ALL ON schema_test.* TO us05; GRANT ALL ON account_v2_test.* TO us05; GRANT ALL ON account_baseline_test.* TO us05;' | docker exec -i $taskContainer sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysql --user=root --batch'
    if ($LASTEXITCODE -ne 0) { throw 'Cannot create isolated test databases.' }
    $taskPort = (docker port $taskContainer 3306/tcp).Trim().Split(':')[-1]
    foreach ($taskVariable in $taskExtraDatabases.Keys) {
        $taskDatabase = $taskExtraDatabases[$taskVariable]
        "CREATE DATABASE $taskDatabase; GRANT ALL ON $taskDatabase.* TO us05;" | docker exec -i $taskContainer sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysql --user=root --batch'
        if ($LASTEXITCODE -ne 0) { throw "Cannot create isolated test database $taskDatabase." }
        [Environment]::SetEnvironmentVariable($taskVariable, "jdbc:mysql://127.0.0.1:$taskPort/$taskDatabase", 'Process')
    }
    $env:TEST_DB_URL = "jdbc:mysql://127.0.0.1:$taskPort/baseline_test"
    $env:APARTMENTS_TEST_DB_URL = "jdbc:mysql://127.0.0.1:$taskPort/apartments_test"
    $env:APARTMENTS_SCHEMA_DB_URL = "jdbc:mysql://127.0.0.1:$taskPort/schema_test"
    $env:ACCOUNT_V2_MIGRATION_DB_URL = "jdbc:mysql://127.0.0.1:$taskPort/account_v2_test"
    $env:ACCOUNT_BASELINE_MIGRATION_DB_URL = "jdbc:mysql://127.0.0.1:$taskPort/account_baseline_test"
    $env:TEST_DB_USERNAME = 'us05'; $env:APARTMENTS_TEST_DB_USERNAME = 'us05'
    $env:TEST_DB_PASSWORD = $taskPassword; $env:APARTMENTS_TEST_DB_PASSWORD = $taskPassword
    $env:FEE_TEST_DB_URL = "jdbc:mysql://127.0.0.1:$taskPort/fee_test"
    $env:FEE_BROWSER_DB_URL = "jdbc:mysql://127.0.0.1:$taskPort/fee_browser_test"
    $env:FEE_MIGRATION_DB_URL = "jdbc:mysql://127.0.0.1:$taskPort/fee_migration_test"
    $env:FEE_TEST_DB_USER = 'us05'; $env:FEE_BROWSER_DB_USER = 'us05'; $env:FEE_MIGRATION_DB_USER = 'us05'
    $env:FEE_TEST_DB_PASSWORD = $taskPassword; $env:FEE_BROWSER_DB_PASSWORD = $taskPassword; $env:FEE_MIGRATION_DB_PASSWORD = $taskPassword
    Push-Location (Join-Path $PSScriptRoot '../backend')
    try {
        # Windows PowerShell turns native stderr warnings into errors when output is redirected.
        $taskNativePreference = $ErrorActionPreference
        $ErrorActionPreference = 'Continue'
        try { & $MavenExecutable --batch-mode "-Dtest=$Tests" verify; $taskExit = $LASTEXITCODE }
        finally { $ErrorActionPreference = $taskNativePreference }
    } finally { Pop-Location }
    if ($taskExit -eq 0) {
        'SELECT VERSION(); SELECT table_schema AS migrated_database FROM information_schema.tables WHERE table_name="flyway_schema_history" AND table_schema IN ("apartments_test","schema_test","fee_test","fee_browser_test","fee_migration_test");' | docker exec -i $taskContainer sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql --user=$MYSQL_USER --database=$MYSQL_DATABASE --batch'
    }
} finally {
    docker stop $taskContainer | Out-Null
    foreach ($name in $taskVariables) { [Environment]::SetEnvironmentVariable($name,$taskPrevious[$name],'Process') }
}
if ($taskExit -ne 0) { throw "Maven failed: exit $taskExit" }
