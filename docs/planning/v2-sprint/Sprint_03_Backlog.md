# SPRINT 3 — TÍCH HỢP THU PHÍ, CÔNG NỢ, THỐNG KÊ & PHÁT HÀNH

Nguồn: BlueMoon_V2_Sprint_Backlog-1.xlsx, sheet Sprint 3.

Mục tiêu Sprint: Đảm bảo phí gửi xe và dịch vụ sử dụng luồng thanh toán, công nợ, tra cứu và báo cáo V1; hoàn tất kiểm thử V2.

## Use cases

| Mã Use Case | Tên Use Case | Actor | Tiền điều kiện | Luồng chính | Hậu điều kiện |
| --- | --- | --- | --- | --- | --- |
| UC-V2-06 | Thu và theo dõi công nợ các khoản phí V2 | Kế toán | Khoản phí V2 đã phát hành; người dùng có quyền thu phí. | Mở danh sách phải thu → chọn hộ/khoản thu → ghi nhận thanh toán theo luồng hiện tại → xem trạng thái và lịch sử. | Thanh toán nằm trong hệ thống chung; công nợ nhất quán, không tạo luồng thanh toán riêng. |
| UC-V2-07 | Tra cứu và thống kê khoản phí V2 | Ban quản trị / Kế toán | Có dữ liệu khoản thu và thanh toán V2. | Chọn kỳ/loại phí/hộ/trạng thái → xem tổng phải thu, đã thu, còn nợ và chi tiết → xuất/in nếu V1 hỗ trợ. | Báo cáo phân biệt phí gửi xe, điện, nước, Internet và tổng hợp đúng. |
| UC-V2-08 | Kiểm thử hồi quy và phát hành V2 | Nhóm phát triển / Quản trị viên | Các chức năng V2 đã tích hợp. | Chạy migration, test backend/frontend, kiểm thử xuyên suốt và hồi quy V1 → sửa lỗi → cập nhật tài liệu → phát hành. | V2 triển khai được; chức năng V1 không bị suy giảm. |

## User stories

| Mã US | Tên User Story | Mô tả User Story | Use Case liên quan |
| --- | --- | --- | --- |
| US34 | Thanh toán và theo dõi công nợ phí V2 | Là Kế toán, tôi muốn thu và theo dõi công nợ phí gửi xe, điện, nước, Internet trên cùng hệ thống. | UC-V2-06 |
| US35 | Thống kê khoản phí V2 | Là Ban quản trị, tôi muốn xem thống kê riêng và tổng hợp các khoản phí mới để theo dõi tình hình thu. | UC-V2-07 |
| US36 | Kiểm thử và phát hành V2 | Là nhóm phát triển, chúng tôi muốn kiểm thử tích hợp và hồi quy để phát hành V2 ổn định mà không ảnh hưởng V1. | UC-V2-08 |

## Task backlog

| Task ID | User Story | Use Case | Mô tả Task | Nhóm công việc | Ưu tiên | Trạng thái |
| --- | --- | --- | --- | --- | --- | --- |
| S3-T01 | US34 | UC-V2-06 | Rà soát Payment Service V1 và xác nhận xử lý được mọi household_fee không phụ thuộc nguồn tạo khoản thu. | Phân tích/Backend | Cao | Todo |
| S3-T02 | US34 | UC-V2-06 | Bổ sung mapping/metadata để nhận diện parking, electricity, water, internet trong danh sách khoản thu. | Backend/DB | Cao | Todo |
| S3-T03 | US34 | UC-V2-06 | Đảm bảo API danh sách phải thu hiển thị khoản V2 cùng V1; không tạo API thanh toán riêng nếu V1 đã đáp ứng. | Backend | Cao | Todo |
| S3-T04 | US34 | UC-V2-06 | Tích hợp giao diện thu phí V1 để lọc/chọn và ghi nhận thanh toán khoản phí V2. | Frontend | Cao | Todo |
| S3-T05 | US34 | UC-V2-06 | Test thanh toán toàn phần/một phần nếu V1 hỗ trợ, thanh toán lặp, điều chỉnh và cập nhật công nợ. | Kiểm thử | Cao | Todo |
| S3-T06 | US35 | UC-V2-07 | Mở rộng API thống kê hiện có theo loại phí, kỳ thu và nhóm phí V2. | Backend | Cao | Todo |
| S3-T07 | US35 | UC-V2-07 | Bổ sung bộ lọc phí gửi xe, điện, nước, Internet và trạng thái thanh toán. | Backend/Frontend | Cao | Todo |
| S3-T08 | US35 | UC-V2-07 | Bổ sung tổng hợp phải thu, đã thu, còn nợ theo từng loại phí và kỳ. | Frontend | Cao | Todo |
| S3-T09 | US35 | UC-V2-07 | Đảm bảo báo cáo lấy từ khoản phải thu và giao dịch thực tế; tránh cộng trùng khoản điều chỉnh/hủy. | Backend | Cao | Todo |
| S3-T10 | US35 | UC-V2-07 | Test đối chiếu số liệu báo cáo với danh sách khoản thu và lịch sử thanh toán. | Kiểm thử | Cao | Todo |
| S3-T11 | US36 | UC-V2-08 | Rà soát migration V2, thứ tự triển khai và nâng cấp từ database V1 có dữ liệu. | Backend/DB | Cao | Todo |
| S3-T12 | US36 | UC-V2-08 | Test tích hợp luồng phương tiện → phí gửi xe → thanh toán → công nợ → báo cáo. | Kiểm thử | Cao | Todo |
| S3-T13 | US36 | UC-V2-08 | Test tích hợp luồng thông báo nhà cung cấp → nhập phí theo hộ → thanh toán → báo cáo. | Kiểm thử | Cao | Todo |
| S3-T14 | US36 | UC-V2-08 | Chạy kiểm thử hồi quy V1: tài khoản, hộ/căn hộ, nhân khẩu, khoản thu cũ, thanh toán và thống kê. | Kiểm thử | Cao | Todo |
| S3-T15 | US36 | UC-V2-08 | Kiểm tra phân quyền, validate, xử lý lỗi, transaction và dữ liệu biên. | Kiểm thử | Cao | Todo |
| S3-T16 | US36 | UC-V2-08 | Cập nhật README/API docs/Release Notes cho V2; ghi rõ cấu hình và migration cần chạy. | Tài liệu | Trung bình | Todo |
| S3-T17 | US36 | UC-V2-08 | Triển khai thử trên môi trường kiểm thử, UAT theo Use Case V2 và sửa lỗi nghiệm thu. | QA/DevOps | Cao | Todo |
| S3-T18 | US36 | UC-V2-08 | Đóng gói và gắn version V2.0.0 sau khi CI, build và kiểm thử đạt yêu cầu. | Phát hành | Cao | Todo |

## Ràng buộc

- Chỉ làm trên local. Người dùng tự push GitHub.
- Giữ nguyên database gốc. Chỉ kiểm thử với database riêng.
- Dùng quyền ADMIN/MANAGER hiện có. Giữ lịch sử thanh toán và điều chỉnh.
- Không tạo tag hoặc phát hành lên GitHub khi chưa được yêu cầu.
