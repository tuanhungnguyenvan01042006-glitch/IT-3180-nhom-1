# Khoản thu gửi xe — 2026-12-24

Phí gửi xe nằm tại Quản lý nhà xe → Phí gửi xe. ADMIN/MANAGER/PARKING_MANAGER được quản lý xe và phí xe dưới `/api/parking`; riêng duyệt đăng ký/hủy chỉ ADMIN/PARKING_MANAGER. Các thao tác ghi giữ session/CSRF hiện hữu. Đăng ký và hủy theo tháng giữ nguyên nghiệp vụ.

| Endpoint | Nội dung |
| --- | --- |
| GET `/rates` | Đơn giá hiện tại của MOTORBIKE/CAR, tiền dạng chuỗi thập phân |
| GET `/batches` | Danh sách bản nháp và khoản đã phát hành; UI lọc năm/tháng |
| GET `/batches/{month}` | `{batch,lines,draftVersion}`; month dạng YYYY-MM |
| POST `/batches` | Tạo bản nháp, 201 |
| PUT `/batches/{month}` | Sửa toàn bộ bản nháp, kể cả tháng thu, 204 |
| DELETE `/batches/{month}` | Xóa bản nháp, 204 |
| POST `/batches/{month}/issue` | `{draftVersion}` lấy từ detail; phát hành trực tiếp, 204 |

Body tạo/sửa: `{month,name,dueDate,description}`. Từ 2026-12-25 không nhập/gửi ngày chốt; hạn đóng không trước tháng thu, lỗi trả 400. Một khoản/tháng, trùng kỳ trả 409 và rollback. Bản nháp chưa tạo fees/household_fees; sửa/xóa được cả khi chưa có xe. Khoản đã phát hành chặn sửa/xóa và phát hành lại (409).

Tiền tự tính từ xe đăng ký có hiệu lực trong tháng thu và đơn giá xe máy/ô tô. Đăng ký/hủy xe có hiệu lực theo tháng; backend dùng đầu tháng thu làm mốc nội bộ, không phụ thuộc hạn đóng. Xe bắt đầu tháng sau hoặc đã hủy từ đầu tháng thu không được tính. Tổng nháp là tạm tính theo dữ liệu hiện tại. Khi xác nhận, backend khóa cùng thứ tự với đăng ký/duyệt/hủy xe, kiểm tra phiên bản và tạo nghĩa vụ/snapshot trong một transaction; đổi dữ liệu xe/đơn giá/nháp trả 409. Không có xe để thu trả 400, giữ bản nháp. UI chỉ mở xác nhận ngắn, không có bước phân bổ/xem trước bắt buộc. API preview/publish cũ giữ tương thích nhưng không được UI mới gọi.

V32 thêm name/due_date/description vào parking_batches, bổ sung thông tin từ fees cho khoản cũ; fee_id null nhận diện nháp. Không tạo lại nghĩa vụ hoặc thanh toán. Chi tiết khoản đã phát hành lấy snapshot và số phải thu hiện hữu, giữ các điều chỉnh đăng ký/hủy xe và lịch sử thanh toán.

Bỏ ngày chốt không cần migration mới: cột cutoff_date giữ tương thích backend cũ, nháp mới tự lưu đầu tháng thu; nháp cũ cũng tính theo tháng khi mở/phát hành, không yêu cầu nhập lại ngày chốt. Chỉ cập nhật mốc nội bộ của nháp khi lưu/phát hành; khoản đã phát hành không thay đổi.

Công nợ, tùy chọn bộ lọc và lịch sử dùng `feeCategory=PARKING` cho PARKING_V2. UTILITY chỉ gồm điện/nước/Internet; STANDARD loại cả bốn loại. Bỏ category vẫn tra cứu chung như cũ. Thống kê UI và tổng quan tách riêng phí xe, không tính lặp vào tiện ích. Khoản cũ giữ nguyên ID; chỉ đổi nơi hiển thị và phân loại.

## Vai trò Quản lý nhà xe

V33 tạo PARKING_MANAGER. Admin → Tạo tài khoản → Quản lý nhà xe; không cần liên kết hộ. Không tự tạo tài khoản hoặc cấp vai trò cho người dùng đang có. Chỉ tài khoản có quyền Admin được cấp/sửa quyền. Login và khôi phục phiên của vai trò riêng nhà xe vào thẳng danh sách phương tiện. Sidebar chỉ có xe, duyệt yêu cầu, phí gửi xe; hồ sơ/đổi mật khẩu vẫn dùng API chính mình.

PARKING_MANAGER không có quyền API chung `/api/fees`, `/api/utilities`, `/api/payments`, `/api/statistics`, cư dân hoặc tài khoản khác. ADMIN/MANAGER giữ quyền hiện hữu; MANAGER vẫn không duyệt yêu cầu xe. Preview/publish cũ không cho PARKING_MANAGER truy cập.

UI phí xe của mọi vai trò dùng `/api/parking/finance`:

| Endpoint tương đối | Hành vi |
| --- | --- |
| GET `/receivables`, `/receivables/options` | Cùng DTO/tham số công nợ hiện hữu, server buộc PARKING |
| GET `/history`, `/history/options` | Cùng DTO/bộ lọc lịch sử, buộc PARKING và MANDATORY |
| GET `/history/{id}` | Chi tiết/biên nhận của giao dịch gửi xe |
| POST gốc | `{householdFeeId,amount}` và Idempotency-Key, chỉ nghĩa vụ gửi xe |
| PATCH `/history/{id}` | `{amount,reason}`, chỉ giao dịch gửi xe, audit hiện hữu |
| POST `/history/{id}/cancel` | `{reason}`, chỉ giao dịch gửi xe, audit hiện hữu |
| GET `/statistics` | Dòng số liệu nghĩa vụ gửi xe đã phát hành: feeId/feeName/month/householdId/householdCode/amountDue/amountPaid; tiền chuỗi |
| GET `/debts.xlsx` | Excel công nợ gửi xe, tùy chọn collectionPeriodId/householdId/status; không nhận feeTypeId từ client |

Đổi feeCategory/source sang phạm vi khác trả 400; đoán ID nghĩa vụ/giao dịch không thuộc gửi xe trả 404, không đọc hoặc ghi dữ liệu. Báo cáo Excel server buộc loại PARKING_V2, không dựa vào bộ lọc phía giao diện. Excel giao diện ghi rõ tất cả kỳ; bảng/tổng thống kê lọc riêng tháng hoặc năm. Không mở thêm quyền vào endpoint chung.

## Kiểm thử nhánh

Chạy `scripts/Test-ApartmentsMySql.ps1` với nhóm ParkingBillingIntegrationTests, ParkingBillingMigrationTests, ParkingCancellationTests, ParkingRequestTests và *Account*Tests để kiểm tra trên MySQL biệt lập. Test migration tài khoản kiểm tra nâng từ V28 lên V34; test phí xe nâng V31 lên V34 và chạy lại không có migration mới. V34 gỡ yêu cầu duyệt thanh toán; hủy xe vẫn kiểm tra khoản tương lai có tiền đã thu, không còn truy vấn yêu cầu thanh toán chờ duyệt.

Frontend: `npm ci`, `npm run build`, `npm test`, `npm run lint`. Sau build backend, `scripts/Test-ParkingWorkspaceBrowser.ps1` khởi động MySQL tmpfs + backend 18081, tạo dữ liệu giả và tài khoản nhà xe chỉ trong môi trường thử, dùng Edge điền form, phát hành, thu tiền/biên nhận/điều chỉnh/hủy và thống kê; tự dừng backend/container. Có thể truyền `-FrontendDist` và `-Artifacts`. Không dùng database local người dùng để phát hành khoản thử.
