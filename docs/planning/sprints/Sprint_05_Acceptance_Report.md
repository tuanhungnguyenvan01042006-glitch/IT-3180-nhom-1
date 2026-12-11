# Sprint 05 — Xác minh và bàn giao local

**Ngày:** 2026-12-11. **Kết quả:** hoàn thiện chức năng và kiểm thử local cho S05-T01–T18; sẵn sàng review. **Chưa commit, push hoặc merge.** Không khẳng định GitHub Project đã Done.

Các báo cáo Phase 01–05 giữ trạng thái lịch sử tại thời điểm lập; báo cáo này thay thế kết luận NOT TESTED/PARTIAL/PENDING của các báo cáo đó cho bản local hiện tại.

## Phần hoàn thiện

| Task | Kết quả local |
|---|---|
| T01–T03 | Dashboard API/UI, KPI và biểu đồ tổng quan; đối chiếu tổng bắt buộc với nguồn và kiểm tra trình duyệt |
| T04–T06 | Thống kê động theo khoản/loại/kỳ, không tính trùng nghĩa vụ khi có nhiều payment; tách công nợ khỏi đóng góp |
| T07–T09 | Chi tiết hộ, lịch sử thanh toán và tổng/lịch sử đóng góp thực; giao diện ghi nhận đóng góp có xác nhận và chống gửi lặp |
| T10–T11 | Bộ lọc/nhóm thời gian, dữ liệu rỗng và biên ngày Việt Nam/UTC; biểu đồ được kiểm tra qua trình duyệt |
| T12–T14 | Giới tính, độ tuổi, cư trú và biến động; đối chiếu tổng dân cư và kiểm tra bố cục 320 px |
| T15–T17 | Tải Excel công nợ/đóng góp/nhân khẩu qua HTTP; đọc lại workbook, kiểm tra bộ lọc, Unicode, tiền lớn, công thức và dữ liệu cá nhân |
| T18 | Bộ kiểm thử MySQL và trình duyệt thực, nâng cấp V17→V18, phân quyền và đối chiếu nguồn đạt |

## Nguồn dữ liệu đóng góp

- V18 mở rộng sổ `payments` bằng nguồn tự nguyện `(voluntary_fee_id, voluntary_household_id)`, loại trừ nguồn này với `household_fee_id` bằng CHECK; các FK giữ lịch sử và không xóa dây chuyền.
- Cho phép phát hành đợt tự nguyện với `[]`, không tạo nghĩa vụ/công nợ; sau phát hành không sửa/xóa đợt. POST `/api/payments/contributions` dùng Payment Service chung, phiên/CSRF/ADMIN/MANAGER, tiền chính xác và idempotency.
- Điều chỉnh/hủy dùng API và audit chung. Báo cáo cộng giá trị hiệu lực, giữ giao dịch hủy trong lịch sử nhưng loại khỏi tổng và Excel. Số hộ góp đếm distinct theo đợt.
- Dashboard tài chính và chuỗi thời gian tiếp tục phản ánh khoản bắt buộc; đóng góp có số liệu riêng theo khoản/hộ và Excel. Chi tiết: [contract đóng góp](../../api/Sprint_05_Contribution_Integration_API.md).

## Lỗi đã xử lý khi kiểm thử

- Ghép điều kiện với `GROUP BY`/`ORDER BY` thiếu khoảng trắng gây SQL lỗi ở thống kê khoản thu/hộ/biến động.
- Tìm kiếm literal `%`, `_` trong Excel thiếu `ESCAPE '!'`.
- Báo cáo nhân khẩu bị lặp hàng vì nối toàn bộ hồ sơ cư trú: hiện chỉ chọn một hồ sơ đang hiệu lực tại ngày hiện tại.
- Lọc/nhóm ngày thu tiền theo UTC thay vì lịch Việt Nam; thời điểm lịch sử theo hộ thiếu hậu tố `Z`.
- Excel chuyển tiền sang `double`, gây mất chính xác khi vượt 15 chữ số; hiện xuất văn bản thập phân chính xác. Không tạo CellStyle cho từng ô để tránh chạm giới hạn workbook.
- Dữ liệu tự nguyện trước đây trả NOT_TRACKED/sheet rỗng; hiện dùng giao dịch thực và áp dụng bộ lọc loại/kỳ.

## Kiểm chứng

- **MySQL 8.4.13: 10/10 PASS, 0 skipped** trong `ReportingIntegrationTests` (9) và `ReportingMigrationTests` (1), gồm một luồng Edge headless qua phiên thật và proxy không thêm quyền giả.
- Kiểm thử bao gồm nhiều lần nộp, điều chỉnh/hủy, không tính trùng nghĩa vụ, idempotency replay/xung đột/gửi đồng thời, tiền âm/0/quá precision, không tạo công nợ tự nguyện, hồi quy hạn mức bắt buộc, từ chối chưa đăng nhập/thiếu CSRF/không có quyền, thu hồi quyền, biên ngày UTC+7, rỗng và đọc lại Excel.
- Migration sạch V1→V18 và nâng V17→V18 có giao dịch mẫu: giữ số tiền/liên kết, validate lịch sử, chặn payment không có nguồn hoặc có đồng thời hai nguồn, chặn xóa nghĩa vụ có payment.
- **Frontend: 23/23 kiểm thử PASS; lint và build PASS.**
- Browser: Dashboard, bộ lọc khoản thu, tải `.xlsx`, chọn hộ/ghi nhận đóng góp và đọc số liệu thật, trang thời gian/dân cư, kiểm tra không tràn viewport 320 px; đã xem ảnh 320 px và 1440 px.
- Đã sao lưu database local vào thư mục `backend/target` bị Git bỏ qua; khởi động lại backend và nâng local V17→V18 thành công. Kiểm tra bằng Admin qua Vite: 8 endpoint thống kê/báo cáo đều HTTP 200. Phiên kiểm tra đã logout; không thêm dữ liệu kiểm thử vào database local.

Lệnh tái lập MySQL tại root, sau khi build frontend:

```powershell
$env:APARTMENTS_UI_DIST = (Resolve-Path frontend/dist).Path
$taskMaven = Get-ChildItem "$env:USERPROFILE/.m2/wrapper/dists/apache-maven-3.10.2" -Filter mvn.cmd -Recurse |
  Select-Object -First 1 -ExpandProperty FullName
./scripts/Test-ApartmentsMySql.ps1 -Tests 'ReportingIntegrationTests,ReportingMigrationTests' -MavenExecutable $taskMaven
```

Runner dùng container tmpfs/cổng/credential riêng và tự dừng container; không dùng volume/database local. Có thể đặt `MAVEN_ARGS=--offline` khi dependencies đã được tải.

Bằng chứng local bị Git bỏ qua: `backend/target/sprint05-verified.log`, `backend/target/surefire-reports`, `backend/target/statistics-browser/browser.log`, `residents-320.png`, `dashboard-1440.png` và file Excel đã tải; log backend đang chạy: `backend-sprint05.log`.

## Giới hạn và bước tiếp theo

- H2 không qua khởi tạo vì migration **V17 có sẵn** dùng cú pháp MySQL `DROP CHECK`/ALTER nhiều mệnh đề; lần thử được lưu tại `backend/target/sprint05-h2.log`. Không sửa migration đã áp dụng hoặc dùng clean/repair để làm test qua. Kết quả nghiệm thu tài chính/migration dựa trên MySQL thật.
- Không chạy lại toàn bộ regression các sprint trước; đã kiểm tra các nhánh thanh toán bắt buộc chịu ảnh hưởng và 23 kiểm thử frontend hiện có. Không khẳng định đã nghiệm thu toàn bộ v1.0/Sprint 06.
- Không mở file bằng Microsoft Excel desktop; file được tải bởi Edge và đọc/đối chiếu bằng Apache POI. Các ô tiền cố ý là văn bản để bảo toàn precision.
- Chưa có review độc lập hoặc cập nhật Issue/Project trong phiên này; môi trường không có connector GitHub/`gh` để xác minh và cập nhật. Tiếp theo: chủ dự án review diff và thực hiện quy trình GitHub khi cho phép commit; không tự đóng Issue/chuyển Done.
