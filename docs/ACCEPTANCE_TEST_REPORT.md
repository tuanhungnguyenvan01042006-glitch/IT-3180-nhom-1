# Báo cáo Acceptance Testing BlueMoon v1.0

**Ngày kiểm tra:** 2026-12-17<br>
**Nhánh:** `feature/codex-current`<br>
**Phạm vi:** Đối chiếu US01–US28 trong [Release Plan v1.0](planning/Release_Plan_v1.0.md) với mã hiện hành và minh chứng kiểm thử. Đây là xác minh local, không thay thế nghiệm thu của khách hàng hoặc nhóm dự án.

## Môi trường và minh chứng

- Frontend: `npm.cmd run build` và `npm.cmd run lint` — thành công; kiểm thử thống kê liên quan **6/6 PASS**.
- Unit: **80/80 PASS** (68 backend, 12 frontend), theo [Unit Test Report](UNIT_TEST_REPORT.md).
- Integration: **107 PASS, 0 FAIL, 1 SKIPPED** (MySQL 8.4 và frontend contract mocks), theo [Integration Test Report](INTEGRATION_TEST_REPORT.md). Ca browser có điều kiện đã được chạy riêng bên dưới.
- E2E: **16/16 kịch bản có minh chứng PASS**: 15 kịch bản từ lượt browser đầy đủ trước đó và E2E-16 được chạy lại cùng luồng báo cáo trong MySQL test bên dưới. Xem [E2E Test Report](E2E_TEST_REPORT.md).
- Chạy runner MySQL cô lập theo README trên MySQL 8.4.13 hai lần: `ReportingIntegrationTests#browserStatisticsAndContributionWorkflow` trên Edge headless và `ReportingIntegrationTests#validationAndPermissionsAreEnforcedAtBackend`; cả **2/2 test PASS, 0 FAIL, 0 SKIPPED; BUILD SUCCESS**. Browser đăng nhập MANAGER, xác nhận nút hiện diện và tải workbook công nợ; Apache POI xác minh đúng ba hộ của loại phí/kỳ đã chọn, số phải thu 100 mỗi hộ, đã thu lần lượt 50/100/0, còn thiếu 50/0/100 và trạng thái tương ứng. Browser cũng kiểm tra query `mandatory`, `feeTypeId`, `collectionPeriodId`; workbook đóng góp và nhân khẩu cũng được kiểm tra. Test quyền xác nhận ADMIN được phép, anonymous/tài khoản không vai trò bị từ chối. Mỗi lần chạy dùng MySQL tmpfs riêng và runner đã dừng container.
- MySQL workbook/API evidence trước đó có trong [Sprint 05 Acceptance Report](planning/sprints/Sprint_05_Acceptance_Report.md). Không chạy lại toàn bộ các suite đã có minh chứng phù hợp.

## Đối chiếu sau Final Review

Số liệu trên là mốc nghiệm thu US28. Hồi quy Final Review đạt 16/16 kịch bản nghiệp vụ và ca XSS riêng trên Edge/MySQL cô lập, gồm tải và đọc lại cả ba workbook. Sign-off nghiệp vụ vẫn đang chờ. [Tổng kết phát hành](FINAL_TESTING_SUMMARY.md) · [Báo cáo hồi quy](REGRESSION_TEST_REPORT.md)

## Đối chiếu User Stories

| Mã | Tiêu chí chấp nhận | Kết quả thực tế và minh chứng | Trạng thái |
|---|---|---|---|
| US01 | Đăng ký, kiểm tra dữ liệu/trùng; tài khoản mới chờ Admin và không tự có quyền. | Luồng tài khoản chờ duyệt/khóa được kiểm tra trên browser E2E-07; API và cạnh tranh đăng ký có kiểm thử MySQL. | PASS |
| US02 | Đăng nhập/đăng xuất an toàn; từ chối thông tin sai. | E2E-01, E2E-07 và kiểm thử xác thực/CSRF trong Integration. | PASS |
| US03 | Admin quản lý tài khoản; backend và route áp dụng vai trò. | E2E-07 kiểm tra tài khoản không có quyền và luồng Admin; kiểm thử security API có trong Integration. | PASS |
| US04 | Sửa hồ sơ, xác minh mật khẩu hiện tại khi đổi mật khẩu. | E2E-01 thử mật khẩu hiện tại sai rồi đổi đúng và đăng nhập lại. | PASS |
| US05 | Tạo, sửa, tra cứu và ngừng sử dụng căn hộ; dữ liệu diện tích hợp lệ. | E2E-02 xác minh CRUD, căn hộ trùng, diện tích và trạng thái ngừng. | PASS |
| US06 | Quản lý hộ, căn hộ liên kết và chủ hộ. | E2E-03 tạo hộ có chủ hộ; API MySQL xác minh hộ ACTIVE và quan hệ HEAD. | PASS |
| US07 | Tìm hộ theo mã, chủ hộ, căn hộ và đặt lại bộ lọc. | E2E-04 xác minh lọc qua giao diện và kết quả khớp. | PASS |
| US08 | Quản lý nhân khẩu, quan hệ hộ; xác thực dữ liệu cá nhân. | E2E-04 thêm/sửa nhân khẩu và từ chối ngày sinh/CCCD không hợp lệ. | PASS |
| US09 | Ghi nhận chuyển đến/đi, đổi chủ hộ, chuyển/tách hộ và lịch sử. | E2E-06 thao tác qua UI; API/MySQL xác minh trạng thái và lịch sử. | PASS |
| US10 | Quản lý tạm trú/tạm vắng, ngày, chồng lấn, kết thúc/hủy. | E2E-05 kiểm tra cả hai loại hồ sơ, lỗi ngày/chồng lấn và lịch sử. | PASS |
| US11 | Cấu hình loại phí, phân biệt bắt buộc/tự nguyện và cách tính. | E2E-08, E2E-11 kiểm tra phí bắt buộc và đợt tự nguyện; Unit/Integration có kiểm tra tính phí. | PASS |
| US12 | Tạo kỳ thu bắt buộc, hạn đóng và đơn giá. | E2E-08 tạo kỳ thu và phát hành trên PaymentPage. | PASS |
| US13 | Tạo đợt đóng góp tự nguyện mà không tạo công nợ bắt buộc. | E2E-11 và kiểm thử MySQL xác minh đợt tự nguyện không sinh nghĩa vụ. | PASS |
| US14 | Preview/tính tiền theo diện tích × đơn giá; lưu căn cứ khi phát hành. | E2E-08 xác minh 80,50 m² × 2.500 = 201.250; Unit/Integration kiểm tra nghiệp vụ tính phí và lưu dữ liệu phát hành. | PASS |
| US15 | Xem, lọc và quản lý khoản thu; bảo vệ khoản đã có giao dịch. | E2E-08, E2E-11 và kiểm thử API khoản thu/Payment xác minh luồng phát hành và quy tắc liên quan. | PASS |
| US16 | Lập thông báo thu với số tiền đúng hộ; có thể in/xuất thông báo. | E2E-08 xác minh nội dung thông báo trên UI theo hộ sau phát hành; [FeePage.tsx](../frontend/src/fees/FeePage.tsx), được mount trong [PaymentPage.tsx](../frontend/src/payments/PaymentPage.tsx), có nút “In thông báo”. Không xác minh máy in vật lý. | PASS |
| US17 | Hiển thị phải thu, đã thu, còn thiếu và lọc công nợ. | E2E-09 lọc danh sách phải thu; E2E-12 đối chiếu tổng nghĩa vụ và số dư. | PASS |
| US18 | Ghi nhận thanh toán chính xác, chống vượt nợ/request trùng và xử lý đồng thời. | E2E-09 xác minh từ chối vượt nợ và thanh toán một phần; Integration kiểm tra idempotency, transaction và thanh toán đồng thời. | PASS |
| US19 | Theo dõi trạng thái và số còn thiếu theo hộ/khoản thu. | E2E-09 kiểm tra trạng thái công nợ sau thanh toán; E2E-12 xác minh nhóm hộ và drill-down. | PASS |
| US20 | Tra cứu lịch sử theo hộ/ngày/khoản thu, xem chi tiết giao dịch. | E2E-10 kiểm tra lọc lịch sử, chi tiết và các trạng thái giao dịch. | PASS |
| US21 | Điều chỉnh/hủy giao dịch, cập nhật công nợ và giữ audit. | E2E-10 và MySQL xác minh số dư, trạng thái, lịch sử ADJUST/CANCEL. | PASS |
| US22 | Tạo và in biên nhận thanh toán. | E2E-10 mở/xác minh biên nhận; [PaymentPage.tsx](../frontend/src/payments/PaymentPage.tsx) có thao tác “In biên nhận”. Không xác minh máy in vật lý. | PASS |
| US23 | Dashboard tổng hợp hộ, cư dân và tình hình thu phí. | E2E-15 mở Dashboard; Integration/Sprint 05 đối chiếu số liệu tổng hợp với nguồn MySQL. | PASS |
| US24 | Thống kê theo khoản/loại thu, số đã thu và tình trạng hộ. | E2E-12 kiểm tra thống kê bắt buộc theo tháng/loại phí và drill-down; Integration đối chiếu số liệu. | PASS |
| US25 | Đối chiếu phí và đóng góp theo từng hộ. | E2E-09 xác minh công nợ hộ; E2E-13 xác minh lọc đóng góp theo hộ và giao dịch; API thống kê hộ có kiểm thử MySQL. | PASS |
| US26 | Thống kê theo thời gian để so sánh các kỳ. | E2E-12 xác minh kỳ tháng; trang bắt buộc có chuyển tháng/năm và biểu đồ năm. Integration kiểm tra API khoảng thời gian. | PASS |
| US27 | Thống kê dân cư/cư trú/biến động; bảo vệ dữ liệu nhận dạng khi xuất. | E2E-15 mở thống kê dân cư và kiểm tra workbook không chứa CCCD; Integration cũng đọc workbook thực. | PASS |
| US28 | Xuất Excel công nợ, đóng góp và nhân khẩu theo quyền. | Nguyên nhân FAIL trước đó là nút nằm trong [FeeStatisticsPage.tsx](../frontend/src/statistics/FeeStatisticsPage.tsx), component không được mount; màn thực tế [MandatoryOverview.tsx](../frontend/src/statistics/MandatoryOverview.tsx) chưa có nút. Selector browser đúng với UI thực tế. Đã thêm nút vào màn đang mount, gọi API Excel hiện có với `mandatory=true`, loại phí và kỳ thu đang chọn; không đổi backend hay phân quyền. E2E-14/15 và E2E-16 tải file từ Edge; Apache POI đối chiếu nội dung workbook công nợ trên MySQL cô lập. API chỉ hỗ trợ một `collectionPeriodId`, nên nút được bật theo chế độ tháng và hướng dẫn chuyển về tháng khi đang xem năm, tránh xuất phạm vi rộng hơn bộ lọc đang xem. | **PASS** |

## Kiểm tra phát hành Sprint 06

| Mã/nội dung | Kết quả |
|---|---|
| S06-T05–T08 — Unit, MySQL Integration, E2E, Regression | PASS trong phạm vi các suite và kịch bản đã liệt kê ở trên; một browser case từng được conditional-skip trong lượt Integration tổng thể đã chạy riêng thành công. |
| S06-T09–T10 — Authentication/Authorization | PASS theo kiểm thử account/security, role và E2E-01/E2E-07. |
| S06-T11–T12 — SQLi/XSS/CSRF, bảo vệ dữ liệu cá nhân/cấu hình bí mật | NOT TESTED đầy đủ. Có kiểm thử CSRF/quyền và kiểm tra workbook không xuất CCCD, nhưng chưa có đánh giá chuyên biệt SQLi/XSS, secrets và toàn bộ bề mặt dữ liệu cá nhân. |
| S06-T13–T14 — Hiệu năng API, truy vấn/index | NOT TESTED. |
| S06-T15 — Thanh toán đồng thời | PASS ở kiểm thử chức năng với MySQL; không phải kiểm thử tải. |
| S06-T16–T18 — UAT, phản hồi đại diện, sửa lỗi trước nghiệm thu | NOT TESTED bởi khách hàng/đại diện dự án; báo cáo này không thay thế sign-off. |
| S06-T19–T23 — Docker production, CI/CD, triển khai, backup/restore | NOT TESTED. Docker trong lượt kiểm tra chỉ chạy MySQL test cô lập, không phải triển khai production. |
| S06-T24–T26, T28 — SRS, thiết kế/ERD, tài liệu API, hướng dẫn sử dụng | NOT TESTED đầy đủ trong lượt acceptance này. |
| S06-T27 — Test Report | PASS; các báo cáo Unit, Integration, E2E và Acceptance đã có. |

## Kết luận

**Chưa đủ cơ sở xác nhận nghiệm thu v1.0.** US28 đã PASS trong xác minh local sau khi bổ sung nút xuất trên luồng UI đang được mount và kiểm tra workbook thực. Các kiểm tra hiệu năng, security chuyên biệt, triển khai/khôi phục và UAT còn thiếu; báo cáo này không tự xác nhận nghiệm thu hoặc sign-off của nhóm dự án.
