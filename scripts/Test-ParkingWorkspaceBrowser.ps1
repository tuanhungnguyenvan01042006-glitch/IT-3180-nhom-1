param([string]$FrontendDist,[string]$Artifacts)
$ErrorActionPreference='Stop'
$taskRoot=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$taskContainer='parking-no-cutoff-'+[guid]::NewGuid().ToString('N').Substring(0,10)
$taskPassword=[guid]::NewGuid().ToString('N')
$taskRuntime=if($Artifacts) {[IO.Path]::GetFullPath($Artifacts)} else {Join-Path ([IO.Path]::GetTempPath()) ('bluemoon-parking-ui-'+[guid]::NewGuid().ToString('N'))}
if(!$FrontendDist) {$FrontendDist=Join-Path $taskRoot 'frontend\dist'}
$FrontendDist=[IO.Path]::GetFullPath($FrontendDist)
New-Item -ItemType Directory -Path $taskRuntime -Force | Out-Null
$taskPrevious=@{}
foreach($taskKey in @('DB_URL','DB_USERNAME','DB_PASSWORD','SPRING_PROFILES_ACTIVE','SERVER_PORT')) {$taskPrevious[$taskKey]=[Environment]::GetEnvironmentVariable($taskKey,'Process')}
$taskJava=$null
try {
 docker run --detach --rm --name $taskContainer --tmpfs /var/lib/mysql --env "MYSQL_ROOT_PASSWORD=$taskPassword" --env MYSQL_DATABASE=bluemoon_demo --env MYSQL_USER=parkingtest --env "MYSQL_PASSWORD=$taskPassword" --publish '127.0.0.1::3306' mysql:8.4 | Out-Null
 if($LASTEXITCODE -ne 0) {throw 'Cannot start disposable database'}
 $taskReady=$false
 for($taskAttempt=0;$taskAttempt -lt 30;$taskAttempt++) {
  $taskOldPreference=$ErrorActionPreference;$ErrorActionPreference='Continue'
  'SELECT 1;' | docker exec -i $taskContainer sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql --protocol=TCP --host=127.0.0.1 --user=$MYSQL_USER --database=$MYSQL_DATABASE --batch' 2>$null | Out-Null
  $taskExit=$LASTEXITCODE;$ErrorActionPreference=$taskOldPreference
  if($taskExit -eq 0) {$taskReady=$true;break};Start-Sleep -Seconds 2
 }
 if(!$taskReady) {throw 'Disposable database not ready'}
 $taskPort=(docker port $taskContainer 3306/tcp).Trim().Split(':')[-1]
 $env:DB_URL="jdbc:mysql://127.0.0.1:$taskPort/bluemoon_demo?allowPublicKeyRetrieval=true&useSSL=false"
 $env:DB_USERNAME='parkingtest';$env:DB_PASSWORD=$taskPassword;$env:SPRING_PROFILES_ACTIVE='apartments,local-demo';$env:SERVER_PORT='18081'
 if(Get-NetTCPConnection -LocalPort 18081 -State Listen -ErrorAction SilentlyContinue) {throw 'Test port already occupied'}
 $taskJava=Start-Process -FilePath (Get-Command java).Source -ArgumentList @('-jar',(Join-Path $taskRoot 'backend\target\bluemoon-0.0.1-SNAPSHOT.jar')) -WorkingDirectory $taskRoot -WindowStyle Hidden -RedirectStandardOutput (Join-Path $taskRuntime 'backend.log') -RedirectStandardError (Join-Path $taskRuntime 'backend-error.log') -PassThru
 $taskReady=$false
 for($taskAttempt=0;$taskAttempt -lt 40;$taskAttempt++) {
  if($taskJava.HasExited) {throw 'Disposable backend exited; inspect its log'}
  try {$taskResponse=Invoke-WebRequest -Uri 'http://127.0.0.1:18081/api/auth/csrf' -UseBasicParsing -TimeoutSec 2;if($taskResponse.StatusCode -eq 200) {$taskReady=$true;break}} catch {}
  Start-Sleep -Seconds 1
 }
 if(!$taskReady) {throw 'Disposable backend did not start'}
 @'
INSERT INTO users(username,full_name,phone_number,password_hash,status) SELECT 'e2e_parking_manager','Synthetic garage manager','0900000099',password_hash,'ACTIVE' FROM users WHERE username='demo_manager';
INSERT INTO user_roles(user_id,role_id) SELECT u.id,r.id FROM users u JOIN roles r ON r.name='PARKING_MANAGER' WHERE u.username='e2e_parking_manager';
INSERT INTO apartments(code,apartment_number,floor,area,status,created_at,updated_at) VALUES ('E2E-PARK','E2E-PARK',6,75,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP);
INSERT INTO households(code,apartment_id,status,created_at,updated_at) VALUES ('E2E-PARK',LAST_INSERT_ID(),'DRAFT',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP);
SET @house=LAST_INSERT_ID();
INSERT INTO residents(household_id,full_name,date_of_birth,gender,relationship,status,created_at,updated_at) VALUES (@house,'Synthetic parking resident','1990-01-01','OTHER','HEAD','ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP);
UPDATE households SET status='ACTIVE',head_resident_id=LAST_INSERT_ID(),started_on='2026-01-01' WHERE id=@house;
INSERT INTO parking_vehicles(household_id,plate,vehicle_type,starts_on,ends_on,active_plate) VALUES (@house,'E2E-BIKE','MOTORBIKE','2046-08-01',NULL,'E2E-BIKE'),(@house,'E2E-CAR','CAR','2046-08-01',NULL,'E2E-CAR'),(@house,'E2E-FUTURE','CAR','2046-09-01',NULL,'E2E-FUTURE'),(@house,'E2E-ENDED','MOTORBIKE','2046-07-01','2046-08-01',NULL);
'@ | docker exec -i $taskContainer sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql --user=$MYSQL_USER --database=$MYSQL_DATABASE --batch'
 if($LASTEXITCODE -ne 0) {throw 'Cannot seed synthetic test data'}
 Push-Location (Join-Path $taskRoot 'frontend')
 try {
  & node tests/parking-billing-live-browser.mjs $FrontendDist $taskRuntime http://127.0.0.1:18081
  if($LASTEXITCODE -ne 0) {throw 'Real browser parking test failed'}
 } finally {Pop-Location}
 'SELECT COUNT(*) AS obligations, SUM(amount) AS total_due FROM household_fees; SELECT vehicle_type,vehicle_count,unit_price FROM parking_snapshots ORDER BY vehicle_type;' | docker exec -i $taskContainer sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql --user=$MYSQL_USER --database=$MYSQL_DATABASE --batch'
} finally {
 if($taskJava -and !$taskJava.HasExited) {Stop-Process -Id $taskJava.Id}
 docker stop $taskContainer | Out-Null
 foreach($taskKey in $taskPrevious.Keys) {[Environment]::SetEnvironmentVariable($taskKey,$taskPrevious[$taskKey],'Process')}
}
