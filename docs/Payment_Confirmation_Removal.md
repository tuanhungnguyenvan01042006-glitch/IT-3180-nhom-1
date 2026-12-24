# Gỡ chức năng xác nhận thanh toán — 2026-12-25

Theo yêu cầu chủ dự án, đã gỡ module quản lý duyệt/từ chối thanh toán, gửi ảnh của cư dân và trạng thái yêu cầu thanh toán. Phạm vi gồm khoản bắt buộc lẫn đóng góp tự nguyện.

- Frontend: bỏ route/menu PaymentClaimsPage và CSS riêng; cư dân không còn form nhập tiền/gửi ảnh, trạng thái chờ duyệt hoặc thông báo kết quả duyệt. Vẫn xem hóa đơn, hạn đóng, công nợ và lịch sử ghi nhận. Đóng góp tự nguyện giữ danh sách đợt và lịch sử của hộ.
- Backend: xóa PaymentClaimController/Service/Errors cùng API gửi/duyệt/từ chối/xem ảnh/thống kê xác nhận; bỏ cấp quyền ghi cho các endpoint cũ, bỏ overload ghi nhận đóng góp theo ngày gửi. API tra cứu đóng góp chuyển về ResidentPortalController, giới hạn hộ liên kết như hóa đơn.
- Bỏ JOIN và kiểm tra phụ thuộc bảng cũ khỏi tra cứu hóa đơn và duyệt hủy xe. Phân loại hóa đơn đúng/quá hạn dùng ngày ghi nhận thực tế của giao dịch. Giao dịch và timestamp cũ không bị ghi đè.
- V34 xóa payment_claims, bao gồm dữ liệu ảnh MEDIUMBLOB, yêu cầu chờ duyệt và lịch sử duyệt/từ chối. Không có thư mục ảnh riêng cần dọn. Không xóa payments, payment_adjustments hoặc nghĩa vụ. Giữ nguyên migration V23/V24 đã áp dụng để không phá checksum/lịch sử Flyway; không repair/clean.
- docs/init.sql bỏ bảng đã gỡ và cập nhật schema tham chiếu tới V34. Database hiện hữu nâng bằng Flyway, không nhập đè init.sql.

## Kiểm chứng

- 41/41 test backend trên MySQL biệt lập của nhánh: migration V33→V34 chứa yêu cầu PENDING/APPROVED/REJECTED và ảnh thật dạng byte; kiểm tra bảng biến mất, khoản thu/thanh toán/audit/timestamp giữ nguyên, chạy lại migration không lặp. Kiểm tra tra cứu hóa đơn/đóng góp đã đóng và API cũ không còn. Hồi quy tài khoản, nhà xe, thanh toán.
- 14/14 test riêng trên bản local cũ gồm lifecycle tiện ích, gỡ bảng, tra cứu cư dân và đăng ký/hủy xe; bảo toàn sửa đổi nội bộ/tiện ích chưa commit.
- 43/43 test frontend, build/lint đạt (còn các cảnh báo lint hiện hữu). Edge desktop/mobile: không còn menu quản lý xác nhận; cư dân vẫn xem hóa đơn/lịch sử và đợt đóng góp, không có form/ảnh hay gọi endpoint cũ. Edge + backend/MySQL thật kiểm tra nhà xe tạo nháp, phát hành, thu tiền, biên nhận, điều chỉnh/hủy và thống kê đạt sau khi xóa bảng.

## Local đã cập nhật

Cả hai bản chạy tại 5173/8080 và 5174/8082 dùng chung bluemoon_demo, nên đã cập nhật đồng thời mã gỡ module trước khi áp dụng V34. Các chức năng nội bộ/tiện ích khác của bản cũ được giữ. Tài khoản thử và quyền hiện hữu không bị sửa.

Sao lưu trước migration: `E:/bluemoon/assessment-build/no-confirmation-runtime/before-remove-confirmation-v33.sql`, giữ ngoài Git vì chứa dữ liệu người dùng. Bản ghi tài chính dump sắp theo khóa chính trước/sau có nội dung trùng khớp hoàn toàn. Số liệu trước/sau: household_fees 140, tổng 62.211.000; payments 79, tổng 23.194.500; payment_adjustments 0; parking_batches 3; parking_snapshots 60. Bảng xác nhận từ có sang không còn, Flyway từ 33 lên 34.

Runtime mới: backend cũ PID 11020, backend nhà xe PID 28728, frontend preview PID 6796. Cần tải lại trang/đăng nhập lại sau restart. Thay đổi được làm riêng trên nhánh refactor/remove-payment-confirmation; nhánh nhà xe đã push trước đó không bị thay đổi bởi yêu cầu này. Chưa push phần gỡ module.
