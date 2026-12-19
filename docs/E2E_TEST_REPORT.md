# Báo cáo System/E2E Testing BlueMoon

**Nhánh** `feature/codex-current` · **Cập nhật** 17/12/2026

Kết quả dưới đây là mốc trước hồi quy toàn hệ thống. Các lỗi fixture/phân trang, bản sửa và lần chạy mới nhất nằm trong [báo cáo sửa lỗi](BUG_FIX_REPORT.md) và [báo cáo hồi quy](REGRESSION_TEST_REPORT.md).

## Môi trường và cách chạy

- Microsoft Edge 159.0.4402.55 chạy headless qua Chrome DevTools Protocol. Node.js 24.22.0 phục vụ bản build Vite 8.4.2 và chuyển tiếp `/api` tới Spring Boot thật trên cổng loopback ngẫu nhiên. Backend chạy Temurin JDK 25.0.5.1, Maven Surefire và Flyway.
- Docker Engine 29.9.1 chạy MySQL 8.4.13 với cổng thử nghiệm ngẫu nhiên và `tmpfs`. Runner cấp schema và tài khoản thử riêng rồi dừng container. Tài khoản và dữ liệu fixture được tạo riêng cho test. Không dùng H2 hay database Compose đang phát triển.
- Các bước nghiệp vụ thao tác trên biểu mẫu và màn hình thật. Một số bước dựng dữ liệu và đối chiếu gọi API thật hoặc truy vấn MySQL. Không thay API bằng mock. Kịch bản tự chấp nhận hộp xác nhận cư trú và chặn hộp thoại in của hệ điều hành để kiểm tra lệnh in mà không mở trình in.

```powershell
Push-Location frontend
npm.cmd run build
Pop-Location

$env:APARTMENTS_UI_DIST = (Resolve-Path .\frontend\dist).Path
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Test-ApartmentsMySql.ps1 -Tests 'ApartmentBrowserTests,FeeBrowserTests,ReportingIntegrationTests#browserStatisticsAndContributionWorkflow'
```

## Kết quả cuối

Lượt browser đầy đủ trước đó đạt **3 PASS, 0 FAIL, 0 SKIPPED** và 15 kịch bản con. Ngày 17/12, chạy lại riêng `ReportingIntegrationTests#browserStatisticsAndContributionWorkflow` trên MySQL 8.4.13 cô lập với Edge headless: **1 PASS, 0 FAIL, 0 SKIPPED; BUILD SUCCESS**. Lượt này chạy lại E2E-12–16 và xác minh nội dung workbook công nợ bằng Apache POI. Frontend build, lint và 6 kiểm thử thống kê liên quan đều PASS. Tổng minh chứng hiện có: **16/16 kịch bản PASS**; không chạy lại ba ca browser đầy đủ trong lượt cập nhật này.

| Ca Maven | Kịch bản | Kết quả |
| --- | --- | --- |
| `ApartmentBrowserTests.browserCrudAgainstRealBackendAndDatabase` | E2E-01 đến E2E-07 | PASS |
| `FeeBrowserTests.feeWorkflowInBrowser` | E2E-08 đến E2E-11 | PASS |
| `ReportingIntegrationTests.browserStatisticsAndContributionWorkflow` | E2E-12 đến E2E-16. Ca đã SKIPPED ở lượt Integration được chạy với `APARTMENTS_UI_DIST`; E2E-16 được bổ sung ở lượt xác minh US28. | PASS |

## Kịch bản

| ID | Chức năng | Bước thực hiện | Mong đợi | Thực tế | Kết quả |
| --- | --- | --- | --- | --- | --- |
| E2E-01 | Đăng nhập và phiên | Đăng nhập Quản trị viên, mở hồ sơ, nhập sai mật khẩu hiện tại, đổi đúng rồi đăng nhập lại | Dashboard mở, từ chối lần sai, đăng nhập được bằng mật khẩu mới | Các kiểm tra trên form và phiên đều đạt. | PASS |
| E2E-02 | Căn hộ | Tạo căn hộ, thử trùng số, sửa tầng/diện tích, ngừng sử dụng, mở viewport 320 px | Giữ bản ghi, hiển thị diện tích 80,25 và trạng thái ngừng, không tràn ngang | Cảnh báo trùng, hàng đã sửa và trạng thái ngừng hiện đúng. Viewport 320 px đạt. | PASS |
| E2E-03 | HouseholdPage — tạo hộ và chủ hộ | Mở dialog thêm hộ, thử CCCD ngắn, sửa CCCD rồi lưu | Từ chối CCCD sai, sinh mã hộ, tạo hộ ACTIVE và chủ hộ HEAD | API thật trả hộ ACTIVE có mã H0001 và chủ hộ HEAD, ghi chú được lưu. | PASS |
| E2E-04 | HouseholdPage — tìm kiếm và nhân khẩu | Lọc theo mã hộ, chủ hộ, căn hộ. Mở chi tiết, thử ngày sinh tương lai và CCCD sai, sửa hợp lệ. Thử lọc rỗng rồi đặt lại | Chỉ một hộ khớp, chỉ một dialog, thông tin nhân khẩu hợp lệ được lưu và bộ lọc đặt lại | Form báo lỗi đúng trường, API thật trả tên nhân khẩu mới, tìm kiếm và đặt lại hoạt động. | PASS |
| E2E-05 | Cư trú | Đăng ký tạm trú, thử trùng, kết thúc, đăng ký tạm vắng tương lai, hủy và lọc | Ngày sai và chồng lấn bị từ chối, hồ sơ kết thúc/hủy có lịch sử | Cả hai loại hồ sơ chạy qua form. Kết thúc, hủy, lọc và bố cục 320 px đạt. | PASS |
| E2E-06 | Biến động nhân khẩu | Thêm, chuyển đi/đến, đổi chủ hộ, chuyển hộ rồi tách hộ qua form | Trạng thái và chủ hộ thay đổi đúng, nhật ký tách hộ có hai dòng | API thật xác nhận nhân khẩu nguồn/đích, chủ hộ, căn hộ tách và lịch sử. | PASS |
| E2E-07 | Phiên hết hạn và điều hướng | Kết thúc phiên, thử tài khoản không được cấp quyền quản lý, chờ duyệt/khóa, đăng nhập Admin | Quay về đăng nhập khi hết phiên, áp dụng giới hạn quyền, Admin mở quản lý tài khoản | Các bước phiên, đăng nhập và điều hướng đạt. | PASS |
| E2E-08 | Tính và phát hành phí | Tạo kỳ phí trên PaymentPage, nhập đơn giá 2.500, xem trước, phát hành và mở thông báo | 80,50 m² × 2.500 = 201.250, phí được phát hành, thông báo đúng hộ | Preview và thông báo hiển thị đúng, API xác nhận đã phát hành. | PASS |
| E2E-09 | PaymentPage — bộ lọc và thanh toán | Lọc hộ, thử nộp 201.250,01, sau đó nộp 50.000,25 | Từ chối vượt nợ và hiển thị còn 151.249,75 sau nộp | Form từ chối số vượt nợ, hàng công nợ cập nhật đúng và hiện thanh toán một phần. | PASS |
| E2E-10 | PaymentPage — lịch sử, biên nhận, điều chỉnh và hủy | Lọc lịch sử, xem giao dịch và biên nhận, sửa thành 60.000,25, rồi hủy | Hiển thị đúng tiền, phục hồi nợ 201.250, giữ audit ADJUST và CANCEL | Giao diện và MySQL xác nhận nợ phục hồi, giao dịch hủy còn lưu số gốc, đủ hai loại audit. | PASS |
| E2E-11 | Loại phí và đợt đóng góp | Tạo loại phí, tạo/phát hành đợt đóng góp, quay lại phí bắt buộc | Hiển thị loại phí mới, đợt tự nguyện có ngày và không tạo khoản phải thu | API xác nhận đợt đã phát hành, preview rỗng và đợt không xuất hiện trong danh sách phí bắt buộc. | PASS |
| E2E-12 | Thống kê phí bắt buộc | Chọn tháng fixture và nhóm hộ nộp một phần | Tổng phải thu 300, đã thu và còn lại 150, đúng hộ trong drill-down | Tổng tháng và chi tiết nhóm hộ khớp fixture. | PASS |
| E2E-13 | UnifiedStatisticsPage — đóng góp | Lọc theo đợt và hộ, mở chi tiết giao dịch, kiểm tra dòng tiền | Số thu và dòng tiền 123,45, không có cột công nợ bắt buộc | Các giá trị và giao dịch hiển thị đúng số tiền, bảng không có cột còn thiếu. | PASS |
| E2E-14 | Excel đóng góp | Nhấn xuất Excel từ báo cáo lọc hộ, mở file bằng Apache POI | Workbook chỉ chứa hộ đã chọn với số tiền 123,45 | Edge tải được file .xlsx. Apache POI xác nhận đúng một dòng dữ liệu, mã hộ và số tiền. | PASS |
| E2E-15 | Excel nhân khẩu và điều hướng thống kê | Kiểm tra màn thống kê ở 320 px, mở thống kê dân cư, tải Excel, quay về Tổng quan | Không tràn ngang, tải workbook có nhân khẩu mẫu và không xuất CCCD | Edge tải được file .xlsx. Apache POI tìm thấy nhân khẩu mẫu và không thấy trường CCCD. | PASS |
| E2E-16 | Excel công nợ (US28) | Trên màn “Thu phí bắt buộc”, chọn tháng 01/2033 và loại phí fixture; tải workbook từ nút trên giao diện | Chỉ có ba nghĩa vụ của đúng kỳ/loại phí; phải thu 100 mỗi hộ, đã thu 50/100/0 và còn thiếu 50/0/100 | Edge tải `blue-moon-cong-no.xlsx`; Apache POI kiểm tra mã hộ, khoản thu, các số tiền và trạng thái đóng một phần/đủ/chưa đóng cho cả ba dòng. MySQL 8.4.13 cô lập. | PASS |

## Sai lệch và giới hạn

- Lượt đầu dùng scripts hiện có chạy đủ ba ca trình duyệt, có ba FAIL và không có SKIPPED. Script cư dân chờ trang hồ sơ ngay sau đăng nhập, script phí dùng nhãn nút cũ và script thống kê chờ điều hướng cũ. Sau khi cập nhật, lượt hai qua ca phí và thống kê nhưng dừng ở selector nút đóng chi tiết hộ. Đã sửa selector và xác minh lại toàn bộ luồng cư dân. Luồng tạo hộ nháp cũ được thay bằng thao tác tạo hộ có chủ hộ theo hợp đồng UI hiện hành.
- Bổ sung thao tác trên PaymentPage cho lọc công nợ, kiểm tra vượt số dư, thanh toán một phần, lịch sử, biên nhận, điều chỉnh và hủy. MySQL được dùng để xác minh giao dịch sau hủy và audit. Hai file Excel tải bằng Edge được đọc bằng Apache POI để đối chiếu nội dung.
- 15 kịch bản gốc không phát hiện lỗi nghiệp vụ. Xử lý US28 bổ sung nút xuất trên UI đang mount và xác minh việc tải/filter Excel; backend và quy tắc công nợ không thay đổi.
- Nguyên nhân US28 FAIL là [FeeStatisticsPage.tsx](../frontend/src/statistics/FeeStatisticsPage.tsx) có nút xuất nhưng không được mount; trang thực tế [MandatoryOverview.tsx](../frontend/src/statistics/MandatoryOverview.tsx) thiếu nút, nên selector `Xuất công nợ Excel` trước đó báo thiếu chính xác với UI. Đã thêm nút vào component đang mount và xác minh tải file từ browser. Nút dùng endpoint hiện có, truyền tính chất bắt buộc, loại phí và kỳ thu đã chọn; chế độ năm vô hiệu hóa xuất kèm hướng dẫn vì API chỉ nhận một kỳ thu.
- Lượt E2E-16 chạy trên MySQL tmpfs tách biệt, runner đã dừng container. Kiểm tra quyền endpoint hiện có vẫn được xác minh bởi `ReportingIntegrationTests.validationAndPermissionsAreEnforcedAtBackend`; backend, bộ lọc API và quy tắc công nợ không thay đổi trong xử lý US28. Không kiểm tra in vật lý, browser ngoài Edge hoặc thiết bị di động thật.

## Minh chứng cục bộ

- `backend/target/integration-browser/` có log kịch bản cư dân và ảnh căn hộ, hộ gia đình, cư trú, biến động.
- `backend/target/fee-browser/browser.log` có kết quả phí, công nợ, thanh toán và biên nhận.
- `backend/target/statistics-browser/` có log, ảnh thống kê ở 320 và 1440 px, `blue-moon-dong-gop.xlsx` và `blue-moon-nhan-khau.xlsx`.
- `backend/target/statistics-browser/blue-moon-cong-no.xlsx` là workbook tải từ browser và được Apache POI đối chiếu trong test.
- `backend/target/e2e-final.log` và XML trong `backend/target/surefire-reports/` ghi kết quả Maven.
