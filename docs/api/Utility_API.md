# API khoản thu tiện ích — 2026-12-24

## Phát hành trực tiếp từ bản nháp đã lưu

- UI mới dùng `POST /api/utilities/{id}/issue` với body `{draftVersion}` từ GET detail. Detail bổ sung draftVersion cho bản nháp, null cho khoản đã phát hành. GET và hộp xác nhận ngắn không gọi preview hoặc mở màn hình phân bổ.
- Backend khóa nguồn, lấy utility_lines đã lưu, kiểm tra ngày/hộ/tiền và phiên bản rồi tạo nghĩa vụ trong transaction. Request không gửi lại số tiền để ghi đè bản nháp. Chưa nhập tiền trả 400, phiên bản thay đổi hoặc đã phát hành trả 409. Không tự xác nhận dữ liệu mới nếu bản nháp bị sửa ở phiên khác.
- Tiền nhập ở form tạo/sửa. Luồng hiện tại: Tạo bản nháp khoản thu → Phát hành tại danh sách → xác nhận. Các API preview/publish cũ giữ để tương thích, không còn là bước của giao diện mới.

## Cập nhật nhập tiền ngay khi tạo/sửa

- Body POST/PUT nhận thêm `lines: [{householdId, amount}]` để lưu tiền từng hộ cùng thông tin nháp trong một transaction. Có lỗi tiền thì rollback cả nguồn và các dòng. Bỏ lines giữ luồng phân bổ riêng hiện hữu; gửi [] xóa phân bổ.
- `reference` không còn bắt buộc; khi tạo thiếu mã, backend tự sinh mã nội bộ. Sửa không gửi mã thì giữ mã cũ. Giao diện không nhập/hiển thị mã khoản thu; tên nghĩa vụ mới chỉ gồm dịch vụ và tháng.
- Form có vùng Số tiền phải thu (VNĐ) của đúng dịch vụ, tải lại tiền đã lưu khi sửa. Đổi dịch vụ/tháng xóa số tiền trên form và hướng dẫn nhập lại; các dòng gửi trong cùng request được lưu cho kỳ mới.

Các endpoint `/api/utilities` yêu cầu phiên ACTIVE với ADMIN/MANAGER. POST/PUT/DELETE gửi CSRF qua client chung. Module này chỉ xử lý ELECTRICITY, WATER, INTERNET; không tính theo diện tích và không phát hành phí gửi xe.

## Bản nháp

- `GET /api/utilities`: danh sách nguồn tiện ích, hỗ trợ query type/month hiện hữu. Các trường camelCase gồm id, type, month, reference, issuedOn, dueOn, total, note, feeId. total là tổng tiền hộ hiệu lực của riêng đợt này, dạng chuỗi thập phân.
- `POST /api/utilities`: body type, month (YYYY-MM), issuedOn (ngày lập), dueOn (hạn đóng), note (tối đa 500), lines tùy chọn. reference tùy chọn chỉ để tương thích client cũ (tối đa 100). Không nhập tổng nhà cung cấp. Trường total của client cũ được chấp nhận nhưng bỏ qua. Trả 201 với id; chưa tạo fees/household_fees.
- `PUT /api/utilities/{id}`: cùng body để sửa toàn bộ thông tin nháp. Đổi dịch vụ/tháng xóa phân bổ cũ để nhập lại; sửa thông tin khác giữ phân bổ. Trùng dịch vụ/tháng trả 409 và rollback toàn bộ.
- Hạn đóng phải từ tháng thu trở đi và không trước ngày lập. Sai trả 400 trước khi lưu. Form hiển thị lỗi tiếng Việt khi bấm tạo/sửa.
- `DELETE /api/utilities/{id}`: xóa nguồn và phân bổ nháp trong transaction; giải phóng dịch vụ/tháng. Khoản đã phát hành trả 409.
- `GET /api/utilities/{id}`: detail theo các trường DB hiện hữu, ngày ISO; mọi số tiền trả chuỗi thập phân. lines gồm household_id, code, amount (snapshot), effective_amount. adjustments giữ lịch sử.

## Tiền từng hộ và phát hành

- `PUT /api/utilities/{id}/allocations`: body `[{"householdId": 12, "amount": "125000.50"}]`. Thay thế phân bổ nháp đã lưu; `[]` xóa phân bổ. Hộ phải ACTIVE, không trùng; tiền không âm, tối đa hai chữ số thập phân. Tổng tự cộng trong backend; không đối chiếu một tổng nhập tay. Khoản đã phát hành trả 409.
- `POST /api/utilities/{id}/preview`: body cùng danh sách, ít nhất một hộ. Response `{lines, allocated, token}`; amount trong lines và allocated là chuỗi chính xác. Không còn difference/chênh lệch nhà cung cấp. Không tạo nghĩa vụ.
- `POST /api/utilities/{id}/publish`: body cùng danh sách đã xem, header `X-Utility-Preview` là token. Thiếu token trả 400; thông tin nguồn hoặc phân bổ đã lưu thay đổi trả 409; cần xem lại và xác nhận lại. Trả 204 khi tạo một khoản thu đã phát hành, các nghĩa vụ và snapshot tiền theo hộ trong cùng transaction. area_snapshot/unit_price_snapshot bằng 0 vì tiện ích không dùng diện tích.
- Một đợt chỉ tạo nghĩa vụ cho dịch vụ của chính nó. Tên nghĩa vụ mới chứa dịch vụ và tháng để tìm kiếm trong công nợ/lịch sử; mô tả nguồn được giữ.
- `POST /api/utilities/{id}/households/{household}/adjust`: giữ body amount/reason hiện hữu; bắt buộc lý do, audit và không được thấp hơn tiền đã đóng. Tổng hiển thị cập nhật theo nghĩa vụ hiệu lực; không thay đổi nguồn thanh toán.

UI dùng danh sách năm/tháng, tạo nháp xong quay về danh sách. Phân bổ và phát hành mở từ đợt tương ứng, có bước xác nhận; bản nháp được mở lại sau reload. Hộ không còn ACTIVE trong phân bổ lưu cũ được đánh dấu để xóa tiền/kiểm tra trước khi phát hành.
