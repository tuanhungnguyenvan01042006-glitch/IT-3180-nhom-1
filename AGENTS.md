# Hướng dẫn agent — BlueMoon

## Bối cảnh và phạm vi

- Phần mềm hỗ trợ Ban quản trị chung cư BlueMoon quản lý dân cư và thu phí. Đọc [kế hoạch phát hành v1.0](docs/planning/Release_Plan_v1.0.md) để nắm sprint, user story và tiêu chí công việc chi tiết.
- V1.0 gồm tài khoản và phân quyền; căn hộ, hộ gia đình, nhân khẩu và cư trú; khoản thu, thanh toán, công nợ, tra cứu, thống kê và báo cáo.
- Phí gửi xe, điện, nước và Internet thuộc v2.0: không triển khai chức năng hoặc tạo trước bảng nghiệp vụ v2.0 khi làm v1.0. Thiết kế điểm mở rộng hợp lý mà không xây dựng trước tính năng.

## Kiến trúc và phát triển

- Backend dùng Spring Boot và Maven, theo kiến trúc modular monolith; phân định module tài khoản, hộ gia đình/nhân khẩu, khoản thu, thanh toán và thống kê. Tách controller, service, repository và DTO.
- Frontend dùng React, TypeScript và Vite. Cơ sở dữ liệu dùng MySQL; quản lý thay đổi schema bằng Flyway, giữ toàn vẹn dữ liệu và khả năng nâng cấp từ schema trước.
- Tách quy tắc tính phí khỏi luồng tạo khoản thu; dùng dịch vụ thanh toán chung dựa trên khoản phải thu của hộ, không gắn cứng logic thanh toán hoặc thống kê với từng loại phí.
- Theo cấu trúc và quy ước thực tế của dự án khi chúng được thiết lập; không tự giả định phiên bản công nghệ hoặc lệnh chạy chưa tồn tại.

## Quy tắc nghiệp vụ và dữ liệu

- Tài khoản đăng ký phải chờ Admin kích hoạt và cấp quyền; chỉ tài khoản được phép mới truy cập chức năng. Kiểm tra quyền tại backend, kể cả khi frontend đã bảo vệ route.
- Ngoài các vai trò hiện hữu, yêu cầu ngày 2026-12-25 bổ sung `PARKING_MANAGER` (Quản lý nhà xe): duyệt yêu cầu xe và quản lý khoản thu, công nợ, thanh toán, lịch sử, thống kê gửi xe. Vai trò này chỉ được dùng dữ liệu nhà xe; không được mở quyền chung cho API phí nội bộ/tiện ích, dân cư hoặc tài khoản. Quản lý tài khoản vẫn dành cho Admin; không tạo lại vai trò Kế toán.
- Phân biệt tính bắt buộc/tự nguyện với cách xác định số tiền. Đóng góp tự nguyện không tạo công nợ bắt buộc.
- Phí theo diện tích được tính từ diện tích căn hộ và đơn giá; lưu diện tích và đơn giá tại thời điểm phát hành để bảo toàn căn cứ tính phí. Đơn giá dịch vụ cấu hình trong khoảng 2.500–16.500 đồng/m²/tháng; phí quản lý mặc định dự kiến 7.000 đồng/m²/tháng theo kế hoạch.
- Dùng `BigDecimal` và `DECIMAL` cho tiền và phép tính liên quan; không dùng số thực dấu phẩy động cho tiền. Xác nhận khoản thu và ghi nhận thanh toán bằng transaction, ngăn trùng kỳ thu, request trùng và tranh chấp đồng thời.
- Bảo toàn lịch sử tài chính: không xóa cứng giao dịch; khi điều chỉnh hoặc hủy, ghi người thực hiện và lý do, đồng thời cập nhật công nợ. Kiểm soát sửa hoặc xóa khoản thu đã có giao dịch.
- Bảo vệ dữ liệu cá nhân của cư dân; chỉ cho phép tra cứu và xuất dữ liệu theo quyền. Băm mật khẩu an toàn, xác minh mật khẩu hiện tại khi đổi mật khẩu và quản lý bí mật qua cấu hình môi trường, không đưa bí mật vào mã nguồn.

## Thiết kế UI/UX

- Khi làm UI/UX, áp dụng skill [BlueMoon UI consistency](.agents/skills/bluemoon-ui-consistency/SKILL.md); dùng [UI UX Pro Max](.agents/skills/ui-ux-pro-max/SKILL.md) làm nguồn tham khảo bổ trợ. Quy định BlueMoon và yêu cầu hiện tại được ưu tiên hơn gợi ý thiết kế chung.
- Trước khi thiết kế, xây dựng hoặc chỉnh sửa giao diện và trải nghiệm người dùng, đọc và áp dụng [hướng dẫn thiết kế UI/UX BlueMoon](docs/BlueMoon_UI_UX_Design_Guidelines.md) để duy trì phong cách nhất quán trên toàn dự án.
- Dựa trên backlog và yêu cầu hiện hành để xác định màn hình, luồng và phạm vi nghiệp vụ; không tự bổ sung chức năng hoặc thay đổi quy tắc nghiệp vụ ngoài phạm vi được yêu cầu.
- Chủ động tinh chỉnh bố cục, màu sắc, font chữ và thành phần phù hợp với từng màn hình theo định hướng trong tài liệu; ưu tiên tính nhất quán, khả năng sử dụng, khả năng truy cập và giao diện tiếng Việt.

## Kiểm thử

- Bổ sung hoặc chạy kiểm thử phù hợp với thay đổi, bao gồm các trường hợp lỗi và phân quyền. Với nghiệp vụ tài chính, kiểm tra tính phí, đóng góp tự nguyện, công nợ, thanh toán nhiều lần, request trùng, đồng thời và điều chỉnh giao dịch khi liên quan.
- Kiểm tra migration và toàn vẹn dữ liệu khi thay đổi schema; đối chiếu số liệu báo cáo với dữ liệu nguồn. Báo rõ những kiểm thử chưa thể chạy và lý do.

## Phối hợp và bàn giao

- Khi bắt đầu, đọc [README](README.md), [trạng thái dự án](docs/STATE.md), [hướng dẫn đóng góp](CONTRIBUTING.md), [quy tắc làm việc nhóm](docs/QUY_TAC_LAM_VIEC_NHOM.md), kế hoạch phát hành và các quyết định liên quan; kiểm tra Issue/Project nếu đã có. Kiểm tra thay đổi hiện hữu trước khi sửa và không ghi đè công việc của người khác.
- GitHub Issues/Projects là nơi phân công và theo dõi tiến độ; `STATE.md` chỉ là bản tóm tắt. Cập nhật trạng thái, bước tiếp theo và liên kết liên quan khi có thay đổi đáng kể.
- Cập nhật [changelog](CHANGELOG.md) cho thay đổi đáng chú ý và [quyết định dự án](docs/DECISIONS.md) khi xác lập quyết định lâu dài. Đưa các cập nhật tài liệu liên quan vào cùng nhánh/PR; khi có xung đột, đối chiếu với trạng thái thực tế.
- Chỉ báo hoàn thành, đã kiểm thử hoặc đã triển khai khi có bằng chứng; ghi rõ kết quả và những việc chưa thực hiện hoặc chưa xác minh.
