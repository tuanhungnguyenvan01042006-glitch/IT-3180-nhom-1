# Sprint 06 — Báo cáo xác minh local

**Ngày:** 2026-12-18  
**Nhánh local:** `feature/sprint-06` tại commit `439c1e1`; chưa push.  
**Kết luận:** kiểm thử frontend và backend đã chạy local thành công trong cấu hình cô lập. Sprint chưa đủ điều kiện nghiệm thu hoặc phát hành vì còn E2E trình duyệt, review độc lập, benchmark, UAT, backup/restore và kiểm tra triển khai.

## Thay đổi thực hiện trên nhánh local

- Đồng bộ `HouseholdApiTests` với API thực tế: API tạo hộ chính thức sinh mã và tạo chủ hộ; test hộ nháp dựng fixture qua repository.
- Đổi `OfficialHouseholdApiTests` sang database có thể cấu hình và dùng CCCD duy nhất; test không còn phụ thuộc dữ liệu cũ hoặc mã hộ bắt đầu tại `H0001`.
- Tách schema DB của `ApartmentSchemaTests` và `ReportingMigrationTests`; bổ sung database riêng cho nâng cấp vai trò để không chạy migration MySQL trên H2.
- Cập nhật `scripts/Test-ApartmentsMySql.ps1` và workflow CI với các URL/database test tách biệt.
- Thêm Dockerfile backend/frontend, cấu hình Nginx chuyển `/api`, Compose profile `app`, và hướng dẫn local.

## Kết quả kiểm thử local

| Hạng mục | Kết quả | Phạm vi/giới hạn |
|---|---|---|
| Frontend `npm test` | **29/29 đạt** | Chạy bằng Node 24 container; cảnh báo port 24678 đang được sử dụng không làm test thất bại |
| Frontend `npm run lint` | **Đạt** | 50 file, 0 warning, 0 error |
| Frontend `npm run build` | **Đạt** | TypeScript và Vite build |
| Backend `mvn verify` | **117 test, 0 failure, 0 error, 3 skipped; BUILD SUCCESS** | Maven 3.10.2/JDK 25 trong container; MySQL 8.4 trên Docker network riêng, data tmpfs; các DB kiểm thử tách biệt; không dùng database app |
| Migration/Flyway | **Đạt trong backend verify** | MySQL 8.4 kiểm tra migration sạch và nâng cấp; các test migration có database riêng |
| Docker Compose | **Build và smoke-test đạt** | Stack riêng `bluemoon-s06-localcheck`: MySQL healthy, frontend HTTP 200, CSRF API HTTP 200; cổng 15173/18080/33306, thông tin DB ngẫu nhiên, project/volume tách biệt với app đang dùng |
| Browser E2E | **Chưa chạy** | Ba test backend phụ thuộc `APARTMENTS_UI_DIST` bị skip; chưa chạy Edge/Playwright trên app stack |

## Đối chiếu các task còn lại

- **S06-T01:** Có thiết kế và triển khai hiện tại dùng sổ thanh toán chung; chưa có review độc lập.
- **S06-T02–T04:** Chưa có biên bản review business logic/API hoặc xác nhận refactor từ người review khác.
- **S06-T05–T08:** Unit/integration/regression backend và frontend chạy đạt như trên; E2E trình duyệt chưa chạy.
- **S06-T09–T12:** Có báo cáo bảo mật tài khoản bước đầu từ nhánh cũ; cần rà soát lại quyền, dữ liệu cư dân, API, CSRF/XSS trên toàn bộ nhánh hiện tại.
- **S06-T13–T15:** Chưa có benchmark API trên dữ liệu đại diện hoặc báo cáo truy vấn/index; test đồng thời có trong backend suite nhưng chưa thay thế benchmark.
- **S06-T16–T18:** Chưa tổ chức UAT hoặc ghi nhận phản hồi đại diện nghiệm thu.
- **S06-T19:** Dockerfile/Compose/Nginx đã build và smoke-test local đạt như bảng trên.
- **S06-T20:** Có cấu hình local qua `.env`; cấu hình production/HTTPS chưa được xác minh.
- **S06-T21:** Workflow CI đã được cập nhật local để tạo database test cô lập; chưa chạy trên GitHub Actions.
- **S06-T22–T23:** Chưa triển khai/tag/release; chưa có kiểm tra phục hồi backup. Chỉ làm sau nghiệm thu và khi được yêu cầu.
- **S06-T24–T26, T28:** SRS/ERD/API và hướng dẫn local hiện diện; cần review độ đầy đủ sau khi chốt.
- **S06-T27:** Báo cáo này ghi kết quả kiểm thử local; còn bổ sung E2E/UAT/deployment khi có bằng chứng.

Không đánh dấu backlog là Done chỉ từ kết quả local này. Không thực hiện V2 trong Sprint 6. Không có thay đổi nào được gửi lên GitHub.
