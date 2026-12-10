# Kế hoạch công việc cho 4 người — BlueMoon v1.0

## Mục đích và cách sử dụng

- Phân công theo module để bốn người và agent có thể làm song song, giảm sửa trùng và vẫn tích hợp được thành một sản phẩm.
- Nguồn nội dung: [Release Plan v1.0](Release_Plan_v1.0.md); mã task dưới đây được giữ nguyên để tra cứu chi tiết. [Sprint 01 backlog](sprints/Sprint_01_Backlog.md) và [trạng thái dự án](../STATE.md) ghi nhận EP01 đã hoàn thành; EP02 còn thực hiện. Không mặc định các sprint khác đã hoàn thành.
- Người 1–4 là nhãn tạm thời; nhóm tự ánh xạ sang thành viên thực tế. Phân công là đề xuất, không giả định khối lượng bằng nhau hoặc đã gán người trên GitHub.
- GitHub Issues/Projects là nguồn theo dõi phân công và tiến độ thực tế. Danh sách này không tự đồng bộ với GitHub; xác nhận trạng thái và bằng chứng trước khi nhận hoặc đánh dấu hoàn thành.
- Chỉ làm v1.0. Gửi xe, điện, nước, Internet thuộc v2.0; không xây dựng tính năng hay bảng nghiệp vụ v2.0 trước.

## Ranh giới trách nhiệm

- **Người 1 — nền tảng, tài khoản và bảo mật:** EP01–EP02; sở hữu cấu hình nền tảng, xác thực/phân quyền, giao diện tài khoản và các điểm tích hợp dùng chung.
- **Người 2 — căn hộ, hộ và nhân khẩu:** EP03–EP04; sở hữu dữ liệu căn hộ/hộ/cư dân, cư trú và các màn hình tương ứng.
- **Người 3 — khoản thu và tính phí:** EP05; sở hữu loại phí, kỳ thu, khoản phải thu theo hộ, tính phí và thông báo.
- **Người 4 — thanh toán và thống kê:** EP06–EP07; sở hữu giao dịch, công nợ, biên nhận, dashboard và báo cáo. Có thể cần người khác hỗ trợ vì phạm vi rộng, nhưng chỉ đổi người phụ trách sau khi nhóm thống nhất.
- Mỗi task bên dưới có một người chịu trách nhiệm chính; người đó điều phối hỗ trợ và review. Các task đã hoàn thành được phân công để xác định đầu mối, không có nghĩa cần làm lại.

## Làm song song và tích hợp

1. **Bắt đầu cùng lúc:** người 1 hoàn thiện EP02; người 2 xây dựng mô hình và chức năng hộ/cư dân; người 3 phát triển cấu hình loại phí, kỳ thu và giao diện dùng dữ liệu mẫu; người 4 thiết kế luồng thanh toán, báo cáo và kiểm thử bằng dữ liệu mẫu. Không đưa mock thành kết quả nghiệm thu.
2. **Thống nhất hợp đồng trước khi kết nối:** người 2 và 3 chốt định danh hộ, căn hộ và diện tích; người 3 và 4 chốt định danh khoản phải thu, số tiền và trạng thái; người 4 phối hợp người 2–3 chốt nguồn dữ liệu thống kê. Người 1 cùng các bên chốt cách xác thực và quyền truy cập API.
3. **Tích hợp theo thứ tự:** hộ/căn hộ → khoản thu và ảnh chụp diện tích/đơn giá → thanh toán/công nợ → thống kê. Có thể phát triển song song theo hợp đồng, nhưng chỉ nghiệm thu luồng thật sau khi dữ liệu, API và quyền phụ thuộc sẵn sàng.
4. **Kiểm thử xuyên suốt:** mỗi người kiểm thử module mình và hỗ trợ kiểm thử liên module; Sprint 6 tổng hợp regression, bảo mật, UAT và phát hành sau khi các chức năng cần thiết đã tích hợp. Sáu sprint dự kiến một tuần/sprint là kế hoạch, không phải cam kết thời gian.

## Quy tắc giảm xung đột

- Nhận Issue trước khi làm; dùng nhánh riêng gắn Issue, PR nhỏ và review chéo. Không sửa hoặc ghi đè thay đổi chưa rõ chủ sở hữu; trao đổi trước khi thay đổi ranh giới hoặc hợp đồng giữa module.
- Người phụ trách module quyết định thay đổi nội bộ; thay đổi API, dữ liệu hoặc quyền ảnh hưởng module khác phải được hai bên thống nhất và ghi trong Issue/PR trước khi tích hợp.
- Với file dùng chung như cấu hình ứng dụng, layout/router, schema và tài liệu trạng thái, báo người 1 điều phối; nhóm thống nhất phạm vi sửa, review và thứ tự merge. Người 1 không tự ý ghi đè thay đổi của người khác.
- Flyway dùng chung một chuỗi phiên bản. Trước khi tạo migration, đăng ký số phiên bản trong Issue/PR và kiểm tra các nhánh/PR đang mở; người 1 điều phối để mỗi phiên bản duy nhất. Merge theo thứ tự phụ thuộc, chạy migration trên MySQL từ schema sạch và schema trước đó; không sửa migration đã áp dụng, tạo migration mới để điều chỉnh.
- Mỗi người chủ động cập nhật Issue/Project theo tiến độ, liên kết PR và ghi kết quả kiểm thử. Cập nhật `STATE.md`, `CHANGELOG.md` và tài liệu quyết định khi phù hợp, cùng PR; người merge giải quyết xung đột theo thực tế.
- Khoản tự nguyện không tạo công nợ bắt buộc; dùng số thập phân chính xác, lưu căn cứ tính phí, tránh ghi trùng và bảo toàn lịch sử giao dịch. Backend phải kiểm tra quyền đối với dữ liệu và API.

## Phân công chi tiết theo người

### Người 1 — Nền tảng, tài khoản và bảo mật

#### Sprint 1 — Technical Task – Khởi tạo dự án

- **S01-T01** — Phân tích yêu cầu, xác định phạm vi dự án.
- **S01-T02** — Xây dựng Product Backlog và GitHub Projects.
- **S01-T03** — Xây dựng Use Case Diagram tổng quan.
- **S01-T04** — Thiết kế Modular Monolith: tách module tài khoản, hộ gia đình/nhân khẩu, khoản thu, thanh toán và thống kê; xác định ranh giới và phụ thuộc giữa các module.
- **S01-T05** — Thiết kế ERD v1.0, định danh ổn định và khóa ngoại; không tạo trước các bảng nghiệp vụ v2.0.
- **S01-T06** — Khởi tạo GitHub Repository.
- **S01-T07** — Khởi tạo Spring Boot, Maven, dependencies và cấu trúc module; tách Controller, Service, Repository, DTO.
- **S01-T08** — Khởi tạo React, TypeScript, Vite và layout quản trị.
- **S01-T09** — Cấu hình MySQL, Flyway và biến môi trường.
- **S01-T10** — Thiết lập Swagger và CI cơ bản.
#### Sprint 1 — US01 – Đăng ký tài khoản

- **S01-T11** — Thiết kế bảng users, roles, user_roles.
- **S01-T12** — Xây dựng API đăng ký; tài khoản chờ Admin kích hoạt, không tự cấp quyền.
- **S01-T13** — Xây dựng giao diện đăng ký.
- **S01-T14** — Kiểm tra trùng tài khoản và dữ liệu đầu vào.
#### Sprint 1 — US02 – Đăng nhập

- **S01-T15** — Cấu hình Spring Security và cơ chế xác thực.
- **S01-T16** — Băm mật khẩu bằng thuật toán an toàn.
- **S01-T17** — Xây dựng API đăng nhập, đăng xuất.
- **S01-T18** — Xây dựng giao diện đăng nhập.
#### Sprint 1 — US03 – Phân quyền

- **S01-T19** — Xây dựng Role-Based Access Control.
- **S01-T20** — API quản lý tài khoản, kích hoạt và khóa tài khoản.
- **S01-T21** — Giao diện quản lý người dùng.
- **S01-T22** — Bảo vệ API và frontend routes.
#### Sprint 1 — US04 – Quản lý cá nhân

- **S01-T23** — API cập nhật profile.
- **S01-T24** — API đổi mật khẩu, xác minh mật khẩu hiện tại.
- **S01-T25** — Giao diện profile và đổi mật khẩu.
#### Sprint 1 — Kiểm thử chung của Sprint

- **S01-T26** — Kiểm thử: Đăng nhập đúng/sai, tài khoản trùng, mật khẩu không hợp lệ, tài khoản bị khóa, truy cập API trái quyền; kiểm tra migration và kết nối MySQL.
#### Sprint 6 — Code Review

- **S06-T01** — Review kiến trúc và khả năng mở rộng: xác minh có thể bổ sung nguồn tính phí theo phương tiện hoặc hóa đơn mà không sửa logic thanh toán chung; không triển khai các chức năng v2.0.
#### Sprint 6 — Security Testing

- **S06-T09** — Kiểm tra Authentication.
- **S06-T10** — Kiểm tra Authorization.
- **S06-T11** — Kiểm tra SQL Injection, XSS, CSRF theo cơ chế xác thực.
- **S06-T12** — Kiểm tra bảo mật dữ liệu cư dân và cấu hình bí mật.
#### Sprint 6 — Deployment

- **S06-T19** — Dockerize frontend và backend.
- **S06-T20** — Cấu hình môi trường production.
- **S06-T21** — Cấu hình CI/CD.
- **S06-T22** — Triển khai hệ thống và smoke test; tạo Git tag v1.0.0 và release notes sau nghiệm thu.
- **S06-T23** — Kiểm tra sao lưu và phục hồi dữ liệu.

### Người 2 — Căn hộ, hộ gia đình và nhân khẩu

#### Sprint 2 — US05 – Quản lý căn hộ

- **S02-T01** — Thiết kế bảng apartments.
- **S02-T02** — API CRUD căn hộ.
- **S02-T03** — Giao diện danh sách và biểu mẫu căn hộ.
- **S02-T04** — Kiểm tra mã căn hộ, tầng và diện tích.
#### Sprint 2 — US06 – Quản lý hộ gia đình

- **S02-T05** — Thiết kế bảng households.
- **S02-T06** — API CRUD hộ gia đình.
- **S02-T07** — Liên kết hộ gia đình với căn hộ và chủ hộ.
- **S02-T08** — Giao diện quản lý hộ gia đình.
#### Sprint 2 — US07 – Tra cứu hộ gia đình

- **S02-T09** — API tìm kiếm, lọc và phân trang.
- **S02-T10** — Giao diện tìm kiếm theo mã hộ, chủ hộ, căn hộ.
#### Sprint 2 — US08 – Quản lý nhân khẩu

- **S02-T11** — Thiết kế bảng residents (thông tin cá nhân, giấy tờ, quan hệ với chủ hộ).
- **S02-T12** — API CRUD nhân khẩu.
- **S02-T13** — Quản lý quan hệ với chủ hộ.
- **S02-T14** — Giao diện quản lý nhân khẩu.
#### Sprint 2 — US09 – Quản lý biến động nhân khẩu

- **S02-T15** — Thiết kế bảng resident_changes.
- **S02-T16** — Xử lý chuyển đến, chuyển đi, thêm nhân khẩu.
- **S02-T17** — Xử lý thay đổi chủ hộ và tách hộ.
- **S02-T18** — Giao diện lịch sử biến động.
#### Sprint 2 — US10 – Tạm trú, tạm vắng

- **S02-T19** — Thiết kế bảng residence_records.
- **S02-T20** — API đăng ký tạm trú, tạm vắng.
- **S02-T21** — Quản lý ngày bắt đầu, kết thúc và trạng thái.
- **S02-T22** — Giao diện quản lý cư trú.
#### Sprint 2 — Kiểm thử chung của Sprint

- **S02-T23** — Kiểm thử: Trùng mã căn hộ, trùng CCCD khi có, diện tích không hợp lệ, chuyển hộ, thay đổi chủ hộ, toàn vẹn dữ liệu và phân quyền.
#### Sprint 6 — Code Review

- **S06-T02** — Review Business Logic.
#### Sprint 6 — Software Testing

- **S06-T06** — Integration Test với MySQL, kiểm tra Flyway migration từ schema trước và bảo toàn dữ liệu hiện có.
#### Sprint 6 — Performance Testing

- **S06-T14** — Kiểm tra truy vấn MySQL và index.
#### Sprint 6 — Documentation

- **S06-T24** — Hoàn thiện SRS.
- **S06-T25** — Tài liệu thiết kế và ERD v1.0, ghi ngắn gọn các điểm mở rộng cho loại phí và nguồn tính phí.

### Người 3 — Khoản thu và tính phí

#### Sprint 3 — US11 – Quản lý loại phí

- **S03-T01** — Thiết kế bảng fee_types, tách tính bắt buộc/tự nguyện khỏi phương thức xác định số tiền; không cố định danh sách loại phí trong schema.
- **S03-T02** — Phân loại khoản bắt buộc và tự nguyện; không tính công nợ cho khoản tự nguyện.
- **S03-T03** — API quản lý loại phí.
- **S03-T04** — Giao diện cấu hình đơn giá dịch vụ (2.500–16.500 đ/m²/tháng theo đề bài), quản lý (mặc định dự kiến 7.000 đ/m²/tháng).
#### Sprint 3 — US12 – Tạo khoản thu bắt buộc

- **S03-T05** — Thiết kế bảng fees và collection_periods.
- **S03-T06** — Xây dựng API tạo khoản thu.
- **S03-T07** — Thiết lập tháng thu, hạn đóng, đơn giá.
- **S03-T08** — Xây dựng giao diện tạo khoản thu.
#### Sprint 3 — US13 – Tạo khoản đóng góp

- **S03-T09** — Xử lý khoản thu tự nguyện.
- **S03-T10** — Thiết lập thông tin đợt vận động.
- **S03-T11** — Xây dựng giao diện tạo khoản đóng góp.
#### Sprint 3 — US14 – Tính phí từng hộ

- **S03-T12** — Thiết kế bảng household_fees lưu số tiền phải thu của từng hộ theo khoản thu; tách khỏi nguồn dữ liệu tính phí và lịch sử thanh toán.
- **S03-T13** — Xây dựng Fee Calculation Service: tách quy tắc tính tiền khỏi luồng tạo khoản thu, triển khai diện tích × đơn giá và đóng góp tự nguyện; dùng BigDecimal/DECIMAL, lưu đơn giá và diện tích tại thời điểm phát hành.
- **S03-T14** — Truy vấn hộ gia đình và diện tích.
- **S03-T15** — Xem trước danh sách số tiền.
- **S03-T16** — Xác nhận và lưu khoản thu bằng transaction; chống tạo trùng kỳ thu.
#### Sprint 3 — US15 – Quản lý khoản thu

- **S03-T17** — API quản lý khoản thu.
- **S03-T18** — Giao diện danh sách khoản thu.
- **S03-T19** — Tìm kiếm, lọc theo tháng và loại phí.
- **S03-T20** — Kiểm soát sửa, xóa khoản thu đã phát sinh giao dịch.
#### Sprint 3 — US16 – Thông báo thu phí

- **S03-T21** — Tổng hợp khoản phải nộp.
- **S03-T22** — Xây dựng giao diện thông báo.
- **S03-T23** — In hoặc xuất danh sách thông báo.
#### Sprint 3 — Kiểm thử chung của Sprint

- **S03-T24** — Kiểm thử: Đơn giá âm, thiếu dữ liệu, trùng mã/kỳ thu, tính sai số tiền, khoản tự nguyện và rollback khi lỗi.
#### Sprint 6 — Code Review

- **S06-T03** — Refactor code trùng lặp.
#### Sprint 6 — Software Testing

- **S06-T05** — Bổ sung Unit Test.
#### Sprint 6 — Performance Testing

- **S06-T15** — Kiểm tra ghi nhận thanh toán đồng thời.
#### Sprint 6 — UAT

- **S06-T18** — Sửa lỗi trước nghiệm thu.
#### Sprint 6 — Documentation

- **S06-T26** — API Documentation.

### Người 4 — Thanh toán, công nợ và thống kê

#### Sprint 4 — US17 – Xem danh sách phải thu

- **S04-T01** — API truy vấn danh sách phải thu.
- **S04-T02** — Hiển thị số tiền phải đóng, đã đóng, còn thiếu.
- **S04-T03** — Giao diện quản lý đợt thu.
#### Sprint 4 — US18 – Ghi nhận nộp tiền

- **S04-T04** — Thiết kế bảng payments.
- **S04-T05** — Xây dựng Payment Service dùng chung cho mọi khoản thu, dựa trên household_fees thay vì xử lý riêng từng loại phí.
- **S04-T06** — API ghi nhận nộp tiền.
- **S04-T07** — Giao diện thu phí.
- **S04-T08** — Xử lý transaction, chống ghi nhận trùng và tranh chấp đồng thời.
#### Sprint 4 — US19 – Theo dõi công nợ

- **S04-T09** — Tính số tiền còn thiếu.
- **S04-T10** — Xác định trạng thái thanh toán.
- **S04-T11** — Xây dựng bộ lọc công nợ.
#### Sprint 4 — US20 – Lịch sử nộp tiền

- **S04-T12** — API lịch sử thanh toán.
- **S04-T13** — Giao diện chi tiết giao dịch.
- **S04-T14** — Tra cứu theo ngày, hộ gia đình và khoản thu.
#### Sprint 4 — US21 – Điều chỉnh giao dịch

- **S04-T15** — API điều chỉnh hoặc hủy giao dịch; không xóa cứng giao dịch tài chính.
- **S04-T16** — Cập nhật lại công nợ.
- **S04-T17** — Lưu audit log, người thực hiện và lý do điều chỉnh.
#### Sprint 4 — US22 – Biên nhận

- **S04-T18** — Thiết kế mẫu biên nhận.
- **S04-T19** — Hiển thị và in biên nhận.
#### Sprint 4 — Kiểm thử chung của Sprint

- **S04-T20** — Kiểm thử: Số tiền âm/0, vượt mức, đóng nhiều lần, request trùng, ghi nhận đồng thời, hủy giao dịch, đối chiếu công nợ.
#### Sprint 5 — US23 – Dashboard

- **S05-T01** — API tổng hợp dữ liệu Dashboard.
- **S05-T02** — Hiển thị số hộ, cư dân, số tiền đã thu và còn thiếu.
- **S05-T03** — Xây dựng biểu đồ tổng quan.
#### Sprint 5 — US24 – Thống kê theo khoản thu

- **S05-T04** — API tổng hợp theo khoản thu và loại phí từ dữ liệu khoản phải thu, giao dịch; không hard-code danh sách loại phí v1.0.
- **S05-T05** — Tính tổng số tiền đã thu, số hộ đã nộp/chưa nộp.
- **S05-T06** — Giao diện thống kê.
#### Sprint 5 — US25 – Thống kê theo hộ

- **S05-T07** — API thống kê từng hộ.
- **S05-T08** — Tổng hợp lịch sử đóng góp.
- **S05-T09** — Giao diện chi tiết.
#### Sprint 5 — US26 – Thống kê theo thời gian

- **S05-T10** — API thống kê theo khoảng thời gian.
- **S05-T11** — Xây dựng bộ lọc và biểu đồ.
#### Sprint 5 — US27 – Thống kê dân cư

- **S05-T12** — Thống kê giới tính và độ tuổi.
- **S05-T13** — Thống kê tạm trú, tạm vắng, biến động nhân khẩu.
- **S05-T14** — Giao diện thống kê dân cư.
#### Sprint 5 — US28 – Xuất báo cáo

- [x] **S05-T15** — Xây dựng chức năng xuất Excel — IMPLEMENTED — NOT TESTED.
- [x] **S05-T16** — Xuất danh sách công nợ và đóng góp — IMPLEMENTED — NOT TESTED.
- [x] **S05-T17** — Xuất báo cáo nhân khẩu theo quyền hạn — IMPLEMENTED — NOT TESTED.
#### Sprint 5 — Kiểm thử chung của Sprint

- **S05-T18** — Kiểm thử: Đối chiếu số liệu với MySQL, khoảng thời gian, dữ liệu rỗng, không tính trùng giao dịch, kiểm tra file xuất.
#### Sprint 6 — Code Review

- **S06-T04** — Kiểm tra chất lượng API.
#### Sprint 6 — Software Testing

- **S06-T07** — End-to-End Test bằng Playwright.
- **S06-T08** — Regression Test.
#### Sprint 6 — Performance Testing

- **S06-T13** — Đo tốc độ API trên dữ liệu kiểm thử đại diện.
#### Sprint 6 — UAT

- **S06-T16** — Kiểm thử các kịch bản nghiệp vụ.
- **S06-T17** — Tiếp nhận phản hồi người dùng/đại diện nghiệm thu.
#### Sprint 6 — Documentation

- **S06-T27** — Test Report.
- **S06-T28** — Hướng dẫn cài đặt và sử dụng.

## Điều kiện bàn giao

- Người phụ trách ghi rõ PR, kết quả kiểm thử, dữ liệu/migration liên quan, công việc chưa hoàn thành và trở ngại; cập nhật Issue và Project theo thực tế.
- Với luồng liên module, các bên xác nhận hợp đồng, kiểm tra phân quyền và đối chiếu dữ liệu thật. Đặc biệt kiểm thử khoản đóng góp tự nguyện, công nợ, thanh toán nhiều lần, request trùng, đồng thời, điều chỉnh/hủy và bảo toàn lịch sử.
- Trước phát hành: tổng hợp kết quả kiểm thử, kiểm tra CI, migration và phục hồi dữ liệu; nghiệm thu với đại diện có thẩm quyền. Không đánh dấu hoàn thành hay triển khai khi chưa có bằng chứng.
