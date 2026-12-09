mvn clean spring-boot:run

$env:BLUEMOON_APARTMENTS_DATA_ENABLED="true"
$env:BLUEMOON_APARTMENTS_API_ENABLED="true"

mvn spring-boot:run
-----------------------------------------------
docker compose up -d
docker compose ps

npm run dev

khởi động docker desktop : Start-Process "C:\Program Files\Docker\Docker\Docker Desktop.exe"

khởi động docker compose : docker compose --env-file .env up -d

kiểm tra trạng thái container : docker compose ps


http://localhost:8080/swagger-ui/index.html?utm_source=chatgpt.com

