# SPRINT 2 — QUẢN LÝ PHÍ ĐIỆN, NƯỚC, INTERNET

Nguồn: BlueMoon_V2_Sprint_Backlog-1.xlsx, sheet Sprint 2.

Mục tiêu Sprint: Ghi nhận thông báo nhà cung cấp và lập khoản thu điện, nước, Internet theo từng hộ; không tự áp đặt công thức phân bổ chưa có trong đề bài.

## Use cases

| Mã Use Case | Tên Use Case | Actor | Tiền điều kiện | Luồng chính | Hậu điều kiện |
| --- | --- | --- | --- | --- | --- |
| UC-V2-03 | Ghi nhận thông báo dịch vụ từ nhà cung cấp | Quản trị viên / Kế toán | Có danh mục dịch vụ; người dùng có quyền quản lý khoản thu. | Chọn dịch vụ/kỳ → nhập mã hóa đơn, ngày phát hành, hạn thanh toán và thông tin liên quan → lưu. | Thông tin nguồn thu được lưu để đối chiếu; không yêu cầu tích hợp API nhà cung cấp. |
| UC-V2-04 | Nhập khoản phí dịch vụ theo hộ | Kế toán | Có thông báo nhà cung cấp và danh sách hộ hợp lệ. | Chọn dịch vụ/kỳ → nhập số tiền từng hộ (có thể kèm chỉ số nếu nhóm chốt) → kiểm tra → xem trước → xác nhận tạo khoản thu. | Mỗi hộ có khoản phải thu đúng số tiền nhập; lưu nguồn/căn cứ; ngăn trùng hộ-dịch vụ-kỳ. |
| UC-V2-05 | Tra cứu và rà soát khoản thu dịch vụ | Quản trị viên / Kế toán | Đã tạo khoản thu dịch vụ. | Lọc theo dịch vụ, kỳ, hộ, trạng thái → xem chi tiết và nguồn → điều chỉnh theo quy trình V1. | Tra cứu được khoản thu; thay đổi không làm mất lịch sử thanh toán. |

## User stories

| Mã US | Tên User Story | Mô tả User Story | Use Case liên quan |
| --- | --- | --- | --- |
| US31 | Ghi nhận thông báo nhà cung cấp | Là Kế toán, tôi muốn lưu thông tin thông báo/hóa đơn điện, nước, Internet làm căn cứ lập khoản thu hộ. | UC-V2-03 |
| US32 | Tạo khoản thu dịch vụ theo hộ | Là Kế toán, tôi muốn nhập số tiền dịch vụ từng hộ theo thông báo để tạo nghĩa vụ phải thu hàng tháng. | UC-V2-04 |
| US33 | Tra cứu khoản thu dịch vụ | Là Ban quản trị, tôi muốn tra cứu khoản thu điện, nước, Internet theo kỳ và hộ để kiểm tra, đối chiếu. | UC-V2-05 |

## Task backlog

| Task ID | User Story | Use Case | Mô tả Task | Nhóm công việc | Ưu tiên | Trạng thái |
| --- | --- | --- | --- | --- | --- | --- |
| S2-T01 | US31 | UC-V2-03 | Chốt dữ liệu thông báo: loại dịch vụ, kỳ, mã hóa đơn/tham chiếu, ngày phát hành, hạn thanh toán, ghi chú/tệp nếu hỗ trợ. | Phân tích | Cao | Todo |
| S2-T02 | US31 | UC-V2-03 | Thiết kế migration lưu thông tin nguồn thông báo/hóa đơn và liên kết khoản thu. | Backend/DB | Cao | Todo |
| S2-T03 | US31 | UC-V2-03 | Xây dựng Entity, Repository, DTO cho thông báo dịch vụ. | Backend | Cao | Todo |
| S2-T04 | US31 | UC-V2-03 | Xây dựng API tạo, cập nhật và xem chi tiết thông báo dịch vụ. | Backend | Cao | Todo |
| S2-T05 | US31 | UC-V2-03 | Xây dựng API danh sách, lọc thông báo theo dịch vụ và kỳ. | Backend | Trung bình | Todo |
| S2-T06 | US31 | UC-V2-03 | Xây dựng giao diện nhập và tra cứu thông báo nhà cung cấp. | Frontend | Cao | Todo |
| S2-T07 | US32 | UC-V2-04 | Chốt quy tắc nhập số tiền theo hộ; tách số tiền từng hộ khỏi tổng hóa đơn nhà cung cấp. | Phân tích | Cao | Todo |
| S2-T08 | US32 | UC-V2-04 | Thiết kế migration lưu chi tiết khoản dịch vụ theo hộ + dịch vụ + kỳ + nguồn thông báo. | Backend/DB | Cao | Todo |
| S2-T09 | US32 | UC-V2-04 | Xây dựng API nhập/cập nhật danh sách số tiền dịch vụ theo từng hộ. | Backend | Cao | Todo |
| S2-T10 | US32 | UC-V2-04 | Validate hộ, kỳ, dịch vụ, số tiền không âm và dữ liệu trùng; kiểm tra tổng số tiền nhập. | Backend | Cao | Todo |
| S2-T11 | US32 | UC-V2-04 | Xây dựng API xem trước tổng tiền và xác nhận phát hành khoản thu dịch vụ. | Backend | Cao | Todo |
| S2-T12 | US32 | UC-V2-04 | Tích hợp khoản thu dịch vụ với fees/household_fees V1; lưu số tiền/căn cứ tại thời điểm phát hành. | Backend | Cao | Todo |
| S2-T13 | US32 | UC-V2-04 | Chống tạo trùng hộ-loại dịch vụ-kỳ; xử lý transaction/rollback khi phát hành lỗi. | Backend | Cao | Todo |
| S2-T14 | US32 | UC-V2-04 | Xây dựng giao diện nhập dữ liệu nhiều hộ, xem trước và xác nhận phát hành. | Frontend | Cao | Todo |
| S2-T15 | US33 | UC-V2-05 | Xây dựng API xem chi tiết, lọc khoản thu điện/nước/Internet theo hộ, kỳ và trạng thái. | Backend | Trung bình | Todo |
| S2-T16 | US33 | UC-V2-05 | Xây dựng giao diện danh sách và chi tiết khoản thu dịch vụ. | Frontend | Trung bình | Todo |
| S2-T17 | US33 | UC-V2-05 | Tích hợp điều chỉnh theo cơ chế V1; không xóa cứng khoản thu đã có thanh toán. | Backend | Cao | Todo |
| S2-T18 | US31–33 | UC-V2-03/04/05 | Test thiếu thông tin hóa đơn, số tiền âm, hộ không hợp lệ, trùng kỳ và sai tổng tiền. | Kiểm thử | Cao | Todo |
| S2-T19 | US31–33 | UC-V2-03/04/05 | Kiểm thử nhập dữ liệu cho điện, nước, Internet và kiểm tra phân quyền. | Kiểm thử | Cao | Todo |
| S2-T20 | US31–33 | UC-V2-03/04/05 | Kiểm thử hồi quy module khoản thu V1, migration và dữ liệu đã tồn tại. | Kiểm thử | Cao | Todo |

## Điểm cần xác nhận

- Actor Kế toán trong Excel được ánh xạ sang quyền V1 theo quyết định đã thống nhất cho Sprint 01.
- Theo N02, nhập số tiền theo từng hộ từ thông báo nhà cung cấp. Cần xác nhận chi tiết bắt buộc của thông báo và việc đối chiếu tổng tiền.
- Tệp đính kèm và chỉ số công tơ chỉ triển khai khi được xác nhận.

## Ràng buộc

- Chỉ chạy local với database kiểm thử riêng. Giữ nguyên dữ liệu database gốc. Không push GitHub.
