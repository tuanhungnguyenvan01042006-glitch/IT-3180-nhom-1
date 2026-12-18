# Sprint 03 V2

## Tích hợp

- Phí gửi xe và dịch vụ được phát hành thành nghĩa vụ trong `household_fees`. Payment Service V1 ghi nhận thanh toán toàn phần hoặc một phần, kiểm tra số dư và khóa nghĩa vụ trong transaction.
- Danh sách công nợ dùng chung hỗ trợ lọc `feeTypeId` cùng hộ, kỳ và trạng thái. `GET /api/payments/receivables/options` trả thêm `feeTypes` cho bộ lọc.
- Báo cáo bắt buộc tổng hợp từ nghĩa vụ và giao dịch không bị hủy. Bảng theo loại phí hiển thị phải thu, đã thu và còn nợ theo kỳ.
- Quyền truy cập giữ ADMIN/MANAGER. Lịch sử điều chỉnh thanh toán dùng luồng hiện có.

## Xác minh và phát hành

- Kiểm tra migration V20 và V21 trên database kiểm thử riêng có dữ liệu V1. Giữ nguyên database gốc.
- Kiểm thử luồng xe và dịch vụ từ phát hành đến thanh toán, công nợ, báo cáo. Kiểm tra thanh toán lặp, điều chỉnh, hủy và quyền truy cập.
- Cần chạy hồi quy backend/frontend, kiểm tra giao diện và UAT trước khi phát hành.
- Bản local này chưa được gắn tag hoặc phát hành. Chỉ tạo phiên bản V2.0.0 sau khi nhóm xác nhận CI, build và nghiệm thu đạt.
