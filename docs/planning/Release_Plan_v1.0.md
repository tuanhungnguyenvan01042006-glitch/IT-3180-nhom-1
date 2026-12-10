# BlueMoon - Sprint Backlog v1.0

> Spring Boot / React / MySQL. 6 sprint dự kiến, 1 tuần/sprint (điều chỉnh theo nhân lực). Chỉ triển khai v1.0; chuẩn bị khả năng mở rộng v2.0, không xây dựng chức năng gửi xe, điện, nước, Internet ở giai đoạn này.

## Tổng hợp Epic và User Story

| Epic | Phạm vi | Sprint | User Story |
|---|---|---|---|
| EP01 – Nền tảng dự án | Thiết lập môi trường, kiến trúc và quy trình phát triển. | 1 | Technical Task |
| EP02 – Tài khoản và phân quyền | Kiểm soát truy cập và quản lý tài khoản. | 1 | US01–US04 |
| EP03 – Căn hộ và hộ gia đình | Quản lý dữ liệu căn hộ, hộ và tra cứu. | 2 | US05–US07 |
| EP04 – Nhân khẩu và cư trú | Quản lý cư dân, biến động và tình trạng cư trú. | 2 | US08–US10 |
| EP05 – Quản lý khoản thu | Cấu hình, tạo, tính và thông báo khoản thu. | 3 | US11–US16 |
| EP06 – Thu phí và công nợ | Ghi nhận thanh toán, theo dõi công nợ và giao dịch. | 4 | US17–US22 |
| EP07 – Tra cứu, thống kê và báo cáo | Tổng hợp số liệu tài chính và dân cư. | 5 | US23–US28 |
| EP08 – Đảm bảo chất lượng và phát hành | Nghiệm thu, triển khai và bàn giao v1.0. | 6 | Technical Task |

**Tổng:** 6 Sprint · 8 Epic · 28 User Story · 139 Task. Các User Story được mô tả ngay trước nhóm Task tương ứng, không lặp lại thành một danh sách riêng. Các nhóm nền tảng, kiểm thử và phát hành là công việc kỹ thuật, không gán User Story giả tạo.

## Sprint 1 - Khởi tạo dự án và quản lý tài khoản

**Mục tiêu:** Có nền tảng chạy được và người dùng được xác thực, phân quyền.

### EP01 – Nền tảng dự án

#### Technical Task – Khởi tạo dự án

- [ ] **S01-T01** — Phân tích yêu cầu, xác định phạm vi dự án.
- [ ] **S01-T02** — Xây dựng Product Backlog và GitHub Projects.
- [ ] **S01-T03** — Xây dựng Use Case Diagram tổng quan.
- [ ] **S01-T04** — Thiết kế Modular Monolith: tách module tài khoản, hộ gia đình/nhân khẩu, khoản thu, thanh toán và thống kê; xác định ranh giới và phụ thuộc giữa các module.
- [ ] **S01-T05** — Thiết kế ERD v1.0, định danh ổn định và khóa ngoại; không tạo trước các bảng nghiệp vụ v2.0.
- [ ] **S01-T06** — Khởi tạo GitHub Repository.
- [ ] **S01-T07** — Khởi tạo Spring Boot, Maven, dependencies và cấu trúc module; tách Controller, Service, Repository, DTO.
- [ ] **S01-T08** — Khởi tạo React, TypeScript, Vite và layout quản trị.
- [ ] **S01-T09** — Cấu hình MySQL, Flyway và biến môi trường.
- [ ] **S01-T10** — Thiết lập Swagger và CI cơ bản.

### EP02 – Tài khoản và phân quyền

#### US01 – Đăng ký tài khoản

Là Thành viên ban quản trị, tôi muốn đăng ký tài khoản để được cấp quyền sử dụng hệ thống sau khi Admin phê duyệt.

- [ ] **S01-T11** — Thiết kế bảng users, roles, user_roles.
- [ ] **S01-T12** — Xây dựng API đăng ký; tài khoản chờ Admin kích hoạt, không tự cấp quyền.
- [ ] **S01-T13** — Xây dựng giao diện đăng ký.
- [ ] **S01-T14** — Kiểm tra trùng tài khoản và dữ liệu đầu vào.

#### US02 – Đăng nhập

Là người dùng, tôi muốn đăng nhập và đăng xuất để truy cập hệ thống an toàn.

- [ ] **S01-T15** — Cấu hình Spring Security và cơ chế xác thực.
- [ ] **S01-T16** — Băm mật khẩu bằng thuật toán an toàn.
- [ ] **S01-T17** — Xây dựng API đăng nhập, đăng xuất.
- [ ] **S01-T18** — Xây dựng giao diện đăng nhập.

#### US03 – Phân quyền

Là Admin, tôi muốn quản lý tài khoản và phân quyền để kiểm soát quyền truy cập theo vai trò.

- [ ] **S01-T19** — Xây dựng Role-Based Access Control.
- [ ] **S01-T20** — API quản lý tài khoản, kích hoạt và khóa tài khoản.
- [ ] **S01-T21** — Giao diện quản lý người dùng.
- [ ] **S01-T22** — Bảo vệ API và frontend routes.

#### US04 – Quản lý cá nhân

Là người dùng, tôi muốn cập nhật thông tin cá nhân và đổi mật khẩu để quản lý tài khoản của mình.

- [ ] **S01-T23** — API cập nhật profile.
- [ ] **S01-T24** — API đổi mật khẩu, xác minh mật khẩu hiện tại.
- [ ] **S01-T25** — Giao diện profile và đổi mật khẩu.

#### Kiểm thử chung của Sprint

- [ ] **S01-T26** — Kiểm thử: Đăng nhập đúng/sai, tài khoản trùng, mật khẩu không hợp lệ, tài khoản bị khóa, truy cập API trái quyền; kiểm tra migration và kết nối MySQL.

---

## Sprint 2 - Quản lý căn hộ, hộ gia đình và nhân khẩu

**Mục tiêu:** Có dữ liệu căn hộ, hộ gia đình và cư dân phục vụ quản lý và tính phí.

### EP03 – Căn hộ và hộ gia đình

#### US05 – Quản lý căn hộ

Là Ban quản trị, tôi muốn quản lý căn hộ để nắm được thông tin căn hộ và diện tích tính phí.

- [ ] **S02-T01** — Thiết kế bảng apartments.
- [ ] **S02-T02** — API CRUD căn hộ.
- [ ] **S02-T03** — Giao diện danh sách và biểu mẫu căn hộ.
- [ ] **S02-T04** — Kiểm tra mã căn hộ, tầng và diện tích.

#### US06 – Quản lý hộ gia đình

Là Ban quản trị, tôi muốn quản lý thông tin hộ gia đình để xác định chủ hộ và căn hộ liên quan.

- [ ] **S02-T05** — Thiết kế bảng households.
- [ ] **S02-T06** — API CRUD hộ gia đình.
- [ ] **S02-T07** — Liên kết hộ gia đình với căn hộ và chủ hộ.
- [ ] **S02-T08** — Giao diện quản lý hộ gia đình.

#### US07 – Tra cứu hộ gia đình

Là Ban quản trị, tôi muốn tìm kiếm hộ gia đình để tra cứu thông tin nhanh chóng.

- [ ] **S02-T09** — API tìm kiếm, lọc và phân trang.
- [ ] **S02-T10** — Giao diện tìm kiếm theo mã hộ, chủ hộ, căn hộ.

### EP04 – Nhân khẩu và cư trú

#### US08 – Quản lý nhân khẩu

Là Ban quản trị, tôi muốn quản lý nhân khẩu từng hộ để nắm được thông tin cư dân.

- [ ] **S02-T11** — Thiết kế bảng residents (thông tin cá nhân, giấy tờ, quan hệ với chủ hộ).
- [ ] **S02-T12** — API CRUD nhân khẩu.
- [ ] **S02-T13** — Quản lý quan hệ với chủ hộ.
- [ ] **S02-T14** — Giao diện quản lý nhân khẩu.

#### US09 – Quản lý biến động nhân khẩu

Là Ban quản trị, tôi muốn ghi nhận biến động nhân khẩu để theo dõi thay đổi và lịch sử cư trú.

- [ ] **S02-T15** — Thiết kế bảng resident_changes.
- [ ] **S02-T16** — Xử lý chuyển đến, chuyển đi, thêm nhân khẩu.
- [ ] **S02-T17** — Xử lý thay đổi chủ hộ và tách hộ.
- [ ] **S02-T18** — Giao diện lịch sử biến động.

#### US10 – Tạm trú, tạm vắng

Là Ban quản trị, tôi muốn quản lý tạm trú, tạm vắng để theo dõi tình trạng cư trú theo thời gian.

- [ ] **S02-T19** — Thiết kế bảng residence_records.
- [ ] **S02-T20** — API đăng ký tạm trú, tạm vắng.
- [ ] **S02-T21** — Quản lý ngày bắt đầu, kết thúc và trạng thái.
- [ ] **S02-T22** — Giao diện quản lý cư trú.

#### Kiểm thử chung của Sprint

- [ ] **S02-T23** — Kiểm thử: Trùng mã căn hộ, trùng CCCD khi có, diện tích không hợp lệ, chuyển hộ, thay đổi chủ hộ, toàn vẹn dữ liệu và phân quyền.

---

## Sprint 3 - Quản lý khoản thu

**Mục tiêu:** Tạo được khoản thu bắt buộc, tự nguyện và xác định số tiền theo hộ.

### EP05 – Quản lý khoản thu

#### US11 – Quản lý loại phí

Là Quản trị viên, tôi muốn cấu hình loại phí và đơn giá để áp dụng đúng quy định thu phí.

- [ ] **S03-T01** — Thiết kế bảng fee_types, tách tính bắt buộc/tự nguyện khỏi phương thức xác định số tiền; không cố định danh sách loại phí trong schema.
- [ ] **S03-T02** — Phân loại khoản bắt buộc và tự nguyện; không tính công nợ cho khoản tự nguyện.
- [ ] **S03-T03** — API quản lý loại phí.
- [ ] **S03-T04** — Giao diện cấu hình đơn giá dịch vụ (2.500–16.500 đ/m²/tháng theo đề bài), quản lý (mặc định dự kiến 7.000 đ/m²/tháng).

#### US12 – Tạo khoản thu bắt buộc

Là Quản trị viên, tôi muốn tạo khoản thu bắt buộc theo tháng để xác lập nghĩa vụ đóng phí.

- [ ] **S03-T05** — Thiết kế bảng fees và collection_periods.
- [ ] **S03-T06** — Xây dựng API tạo khoản thu.
- [ ] **S03-T07** — Thiết lập tháng thu, hạn đóng, đơn giá.
- [ ] **S03-T08** — Xây dựng giao diện tạo khoản thu.

#### US13 – Tạo khoản đóng góp

Là Quản trị viên, tôi muốn tạo đợt đóng góp tự nguyện để tổ chức các đợt vận động mà không phát sinh công nợ bắt buộc.

- [ ] **S03-T09** — Xử lý khoản thu tự nguyện.
- [ ] **S03-T10** — Thiết lập thông tin đợt vận động.
- [ ] **S03-T11** — Xây dựng giao diện tạo khoản đóng góp.

#### US14 – Tính phí từng hộ

Là Quản trị viên, tôi muốn tự động tính và xem trước phí của từng hộ để xác nhận số tiền phải thu chính xác.

- [ ] **S03-T12** — Thiết kế bảng household_fees lưu số tiền phải thu của từng hộ theo khoản thu; tách khỏi nguồn dữ liệu tính phí và lịch sử thanh toán.
- [ ] **S03-T13** — Xây dựng Fee Calculation Service: tách quy tắc tính tiền khỏi luồng tạo khoản thu, triển khai diện tích × đơn giá và đóng góp tự nguyện; dùng BigDecimal/DECIMAL, lưu đơn giá và diện tích tại thời điểm phát hành.
- [ ] **S03-T14** — Truy vấn hộ gia đình và diện tích.
- [ ] **S03-T15** — Xem trước danh sách số tiền.
- [ ] **S03-T16** — Xác nhận và lưu khoản thu bằng transaction; chống tạo trùng kỳ thu.

#### US15 – Quản lý khoản thu

Là Quản trị viên, tôi muốn xem, tìm kiếm và điều chỉnh khoản thu để quản lý các khoản thu mà vẫn bảo toàn lịch sử giao dịch.

- [ ] **S03-T17** — API quản lý khoản thu.
- [ ] **S03-T18** — Giao diện danh sách khoản thu.
- [ ] **S03-T19** — Tìm kiếm, lọc theo tháng và loại phí.
- [ ] **S03-T20** — Kiểm soát sửa, xóa khoản thu đã phát sinh giao dịch.

#### US16 – Thông báo thu phí

Là Quản trị viên, tôi muốn lập và in thông báo thu phí để thông tin số tiền cần đóng tới từng hộ.

- [ ] **S03-T21** — Tổng hợp khoản phải nộp.
- [ ] **S03-T22** — Xây dựng giao diện thông báo.
- [ ] **S03-T23** — In hoặc xuất danh sách thông báo.

#### Kiểm thử chung của Sprint

- [ ] **S03-T24** — Kiểm thử: Đơn giá âm, thiếu dữ liệu, trùng mã/kỳ thu, tính sai số tiền, khoản tự nguyện và rollback khi lỗi.

---

## Sprint 4 - Thu phí và quản lý công nợ

**Mục tiêu:** Ghi nhận nộp tiền, đối chiếu giao dịch và theo dõi công nợ.

### EP06 – Thu phí và công nợ

#### US17 – Xem danh sách phải thu

Là Quản trị viên, tôi muốn xem danh sách phải thu để biết số tiền phải đóng, đã đóng và còn thiếu.

- [ ] **S04-T01** — API truy vấn danh sách phải thu.
- [ ] **S04-T02** — Hiển thị số tiền phải đóng, đã đóng, còn thiếu.
- [ ] **S04-T03** — Giao diện quản lý đợt thu.

#### US18 – Ghi nhận nộp tiền

Là Quản trị viên, tôi muốn ghi nhận tiền hộ gia đình nộp để lưu giao dịch chính xác và tránh ghi nhận trùng.

- [ ] **S04-T04** — Thiết kế bảng payments.
- [ ] **S04-T05** — Xây dựng Payment Service dùng chung cho mọi khoản thu, dựa trên household_fees thay vì xử lý riêng từng loại phí.
- [ ] **S04-T06** — API ghi nhận nộp tiền.
- [ ] **S04-T07** — Giao diện thu phí.
- [ ] **S04-T08** — Xử lý transaction, chống ghi nhận trùng và tranh chấp đồng thời.

#### US19 – Theo dõi công nợ

Là Quản trị viên, tôi muốn theo dõi công nợ để xác định hộ chưa hoàn thành nghĩa vụ đóng phí.

- [ ] **S04-T09** — Tính số tiền còn thiếu.
- [ ] **S04-T10** — Xác định trạng thái thanh toán.
- [ ] **S04-T11** — Xây dựng bộ lọc công nợ.

#### US20 – Lịch sử nộp tiền

Là Quản trị viên, tôi muốn tra cứu lịch sử nộp tiền để đối chiếu các giao dịch đã thực hiện.

- [ ] **S04-T12** — API lịch sử thanh toán.
- [ ] **S04-T13** — Giao diện chi tiết giao dịch.
- [ ] **S04-T14** — Tra cứu theo ngày, hộ gia đình và khoản thu.

#### US21 – Điều chỉnh giao dịch

Là Quản trị viên, tôi muốn điều chỉnh hoặc hủy giao dịch ghi nhận nhầm để sửa sai mà vẫn bảo toàn lịch sử.

- [ ] **S04-T15** — API điều chỉnh hoặc hủy giao dịch; không xóa cứng giao dịch tài chính.
- [ ] **S04-T16** — Cập nhật lại công nợ.
- [ ] **S04-T17** — Lưu audit log, người thực hiện và lý do điều chỉnh.

#### US22 – Biên nhận

Là Quản trị viên, tôi muốn tạo và in biên nhận để xác nhận khoản tiền hộ đã nộp.

- [ ] **S04-T18** — Thiết kế mẫu biên nhận.
- [ ] **S04-T19** — Hiển thị và in biên nhận.

#### Kiểm thử chung của Sprint

- [ ] **S04-T20** — Kiểm thử: Số tiền âm/0, vượt mức, đóng nhiều lần, request trùng, ghi nhận đồng thời, hủy giao dịch, đối chiếu công nợ.

---

## Sprint 5 - Tra cứu, thống kê và báo cáo

**Mục tiêu:** Tra cứu và tổng hợp tình hình thu phí, dân cư theo nhu cầu quản trị.

### EP07 – Tra cứu, thống kê và báo cáo

#### US23 – Dashboard

Là Ban quản trị, tôi muốn xem bảng tổng quan để nắm nhanh tình hình chung cư và thu phí.

- [x] **S05-T01** — API tổng hợp dữ liệu Dashboard. — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T02** — Hiển thị số hộ, cư dân, số tiền đã thu và còn thiếu. — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T03** — Xây dựng biểu đồ tổng quan. — IMPLEMENTED — VERIFIED LOCAL.

#### US24 – Thống kê theo khoản thu

Là Quản trị viên, tôi muốn thống kê theo khoản thu để biết tổng tiền và số hộ đã đóng hoặc chưa đóng.

- [x] **S05-T04** — API tổng hợp theo khoản thu và loại phí từ dữ liệu khoản phải thu, giao dịch; không hard-code danh sách loại phí v1.0. — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T05** — Tính tổng số tiền đã thu, số hộ đã nộp/chưa nộp. — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T06** — Giao diện thống kê. — IMPLEMENTED — VERIFIED LOCAL.

#### US25 – Thống kê theo hộ

Là Quản trị viên, tôi muốn thống kê theo hộ gia đình để đối chiếu tình hình đóng phí và đóng góp của từng hộ.

- [x] **S05-T07** — API thống kê từng hộ. — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T08** — Tổng hợp lịch sử đóng góp. — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T09** — Giao diện chi tiết. — IMPLEMENTED — VERIFIED LOCAL.

#### US26 – Thống kê theo thời gian

Là Ban quản trị, tôi muốn thống kê theo khoảng thời gian để so sánh tình hình thu phí giữa các kỳ.

- [x] **S05-T10** — API thống kê theo khoảng thời gian. — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T11** — Xây dựng bộ lọc và biểu đồ. — IMPLEMENTED — VERIFIED LOCAL.

#### US27 – Thống kê dân cư

Là Ban quản trị, tôi muốn thống kê dân cư và biến động để nắm tình hình cư trú.

- [x] **S05-T12** — Thống kê giới tính và độ tuổi. — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T13** — Thống kê tạm trú, tạm vắng, biến động nhân khẩu. — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T14** — Giao diện thống kê dân cư. — IMPLEMENTED — VERIFIED LOCAL.

#### US28 – Xuất báo cáo

Là Ban quản trị, tôi muốn xuất báo cáo theo quyền hạn để phục vụ tổng hợp và cung cấp thông tin khi cần.

- [x] **S05-T15** — Xây dựng chức năng xuất Excel — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T16** — Xuất danh sách công nợ và đóng góp — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T17** — Xuất báo cáo nhân khẩu theo quyền hạn — IMPLEMENTED — VERIFIED LOCAL.

#### Kiểm thử chung của Sprint

- [x] **S05-T18** — Kiểm thử: Đối chiếu số liệu với MySQL, khoảng thời gian, dữ liệu rỗng, không tính trùng giao dịch, kiểm tra file xuất. — IMPLEMENTED — VERIFIED LOCAL.

---

## Sprint 6 - Kiểm thử tổng thể và phát hành v1.0

**Mục tiêu:** Nghiệm thu, triển khai và bàn giao phiên bản v1.0.

### EP08 – Đảm bảo chất lượng và phát hành

#### Technical Task – Code Review

- [ ] **S06-T01** — Review kiến trúc và khả năng mở rộng: xác minh có thể bổ sung nguồn tính phí theo phương tiện hoặc hóa đơn mà không sửa logic thanh toán chung; không triển khai các chức năng v2.0.
- [ ] **S06-T02** — Review Business Logic.
- [ ] **S06-T03** — Refactor code trùng lặp.
- [ ] **S06-T04** — Kiểm tra chất lượng API.

#### Technical Task – Software Testing

- [ ] **S06-T05** — Bổ sung Unit Test.
- [ ] **S06-T06** — Integration Test với MySQL, kiểm tra Flyway migration từ schema trước và bảo toàn dữ liệu hiện có.
- [ ] **S06-T07** — End-to-End Test bằng Playwright.
- [ ] **S06-T08** — Regression Test.

#### Technical Task – Security Testing

- [ ] **S06-T09** — Kiểm tra Authentication.
- [ ] **S06-T10** — Kiểm tra Authorization.
- [ ] **S06-T11** — Kiểm tra SQL Injection, XSS, CSRF theo cơ chế xác thực.
- [ ] **S06-T12** — Kiểm tra bảo mật dữ liệu cư dân và cấu hình bí mật.

#### Technical Task – Performance Testing

- [ ] **S06-T13** — Đo tốc độ API trên dữ liệu kiểm thử đại diện.
- [ ] **S06-T14** — Kiểm tra truy vấn MySQL và index.
- [ ] **S06-T15** — Kiểm tra ghi nhận thanh toán đồng thời.

#### Technical Task – UAT

- [ ] **S06-T16** — Kiểm thử các kịch bản nghiệp vụ.
- [ ] **S06-T17** — Tiếp nhận phản hồi người dùng/đại diện nghiệm thu.
- [ ] **S06-T18** — Sửa lỗi trước nghiệm thu.

#### Technical Task – Deployment

- [ ] **S06-T19** — Dockerize frontend và backend.
- [ ] **S06-T20** — Cấu hình môi trường production.
- [ ] **S06-T21** — Cấu hình CI/CD.
- [ ] **S06-T22** — Triển khai hệ thống và smoke test; tạo Git tag v1.0.0 và release notes sau nghiệm thu.
- [ ] **S06-T23** — Kiểm tra sao lưu và phục hồi dữ liệu.

#### Technical Task – Documentation

- [ ] **S06-T24** — Hoàn thiện SRS.
- [ ] **S06-T25** — Tài liệu thiết kế và ERD v1.0, ghi ngắn gọn các điểm mở rộng cho loại phí và nguồn tính phí.
- [ ] **S06-T26** — API Documentation.
- [ ] **S06-T27** — Test Report.
- [ ] **S06-T28** — Hướng dẫn cài đặt và sử dụng.
