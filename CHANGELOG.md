# Nhật ký thay đổi

## 2026-12-11 — Rà soát nhỏ UI Khoản thu

- Thay prompt/confirm của browser trong sửa tên, đổi đơn giá, xóa và phát hành bằng modal có nhãn, trạng thái xử lý và hỗ trợ focus/bàn phím.
- Chuẩn hóa cỡ chữ, khoảng cách và padding trong trang Khoản thu; thông báo lưu thành công có thể đóng tại góc màn hình.

## 2026-12-11 — Skill UI/UX cho agent

- Tích hợp UI UX Pro Max và skill BlueMoon UI consistency trong `.agents/skills`; chuẩn hóa hướng dẫn typography, spacing, modal và thông báo cho công việc UI tiếp theo. Chưa thay đổi giao diện chạy thực tế.

## 2026-12-10 — Trang khoản thu

- Chọn hình thức thu trước; khoản bắt buộc chọn loại phí, đợt tự nguyện nhập tên, thời gian và mô tả.

- Thu gọn tìm kiếm khoản thu vào hộp thoại, áp dụng hoặc xóa điều kiện theo thao tác người dùng.

- Thu gọn danh sách phí bắt buộc vào hộp thoại, đặt thao tác thêm loại phí trong danh sách để ưu tiên khu vực khoản thu đã tạo.

- Chuyển tạo loại phí và khoản thu vào hộp thoại; tạo đợt đóng góp tự nguyện trực tiếp từ khoản thu.
- Backend tự sinh mã cho loại phí bắt buộc mới; V16 bổ sung phân loại nội bộ cho đợt tự nguyện, giữ dữ liệu cũ.

### Sprint 03 — khoản thu và kiểm thử

- Hoàn thiện cấu hình loại phí, kỳ thu bắt buộc và đóng góp tự nguyện, xem trước và phát hành theo hộ, quản lý khoản thu và in thông báo; sửa URL của các thao tác giao diện.
- Phí quản lý mặc định 7.000 đồng/m², không áp đặt mức tối thiểu ngoài yêu cầu. Tranh chấp khóa trả 409; bổ sung kiểm thử rollback và xác nhận đồng thời.

## Chưa phát hành — hộ gia đình

- Gộp danh sách nhân khẩu trùng lặp vào mục quản lý và thống nhất nhãn quan hệ với chủ hộ bằng tiếng Việt.

- Mã hộ mới theo số thứ tự ngắn `H0001`, `H0002`, ...; bộ đếm được khóa trong giao dịch để tránh cấp trùng.

- Mã hộ mới do backend tự sinh; CCCD chủ hộ bắt buộc khi tạo hộ, giữ nguyên dữ liệu cũ.

- Cho phép ngừng hộ và các nhân khẩu đang cư trú cùng lúc, ghi lịch sử; khi căn hộ đã có hộ hoạt động, thông báo mã hộ đang sử dụng.

- Thu gọn tra cứu; tạo hộ hoạt động cùng thông tin chủ hộ, chặn hộ hoạt động thứ hai tại cùng căn hộ và cho thêm nhân khẩu trong mục quản lý.
- Thay đổi hợp đồng `POST /api/households`: yêu cầu thông tin `head`; không còn tạo hộ nháp mới bằng API này.

Các thay đổi đáng chú ý được ghi dưới `Unreleased` cho đến khi phát hành. Khi phát hành, chuyển các mục liên quan sang phiên bản và ngày phát hành đã xác nhận.

## Unreleased

### Bổ sung

- Cấu hình loại phí, tạo khoản thu tháng và đợt đóng góp tự nguyện theo US11–US13.
- Xem trước và phát hành khoản phải thu theo hộ; tra cứu, quản lý khoản thu chưa phát hành và in thông báo.

### Thay đổi

- Loại bỏ vai trò Kế toán, chuyển tài khoản cũ sang Quản trị viên và cập nhật kế hoạch nghiệp vụ cho hai vai trò.

### Sửa lỗi

- Giữ nguyên CCCD khi sửa thông tin nhân khẩu mà không gửi trường giấy tờ; chặn cache cũ khi nhân khẩu chuyển hộ đồng thời và tắt thông báo SQL constraint có thể chứa CCCD.
- Dùng READ_COMMITTED cho đăng ký cư trú và biến động để kiểm tra sau khóa nhìn thấy dữ liệu mới trên MySQL; giữ transaction và phản hồi 409 khi cạnh tranh. Sửa tràn ngang 320px do min-width tính cả scrollbar.

- API tài khoản trả thông báo cụ thể khi từ chối đổi mật khẩu, gồm mật khẩu hiện tại không đúng và mật khẩu mới không hợp lệ; không đưa giá trị mật khẩu vào response. Frontend giữ phiên khi request bị từ chối và hiển thị thông báo từ backend.

### Tích hợp

- Kết hợp giao diện và đăng nhập bằng số điện thoại với các màn hình và API cư dân; thống nhất V4–V9 cho Sprint 2 và V10 cho số điện thoại. Database đã dùng V4 số điện thoại cần được chuyển đổi theo kế hoạch riêng trước khi nâng cấp.
- Nối quyền quản lý cư dân với session thật Sprint 1: `ADMIN`/`MANAGER` đọc/ghi, `ACCOUNTANT` bị từ chối; profile `apartments` bật API/dữ liệu và migration V1–V7. Khôi phục điều hướng Sprint 2, dùng chung client cookie/CSRF, xử lý hết phiên và phản hồi rỗng của API tài khoản. Thêm kiểm thử auth thật, browser CRUD và script khởi động local; xem [báo cáo tích hợp](docs/planning/sprints/Sprint_02_Integration_Report.md).
- Giải quyết 6 vùng conflict khi đưa `origin/sprint-01` vào `feature/sprint-02`, giữ Incoming Change và bảo toàn nội dung ngoài conflict. Lượt kiểm tra ngay sau merge còn lỗi; [báo cáo merge](docs/planning/sprints/Sprint_02_Merge_Report.md) giữ bằng chứng lịch sử trước đợt sửa tích hợp bên trên. Chưa commit merge.

### Bổ sung

- Quản lý căn hộ bằng số căn hộ duy nhất; mã nội bộ tự sinh, tầng 6–30, diện tích 40–350 m²; hỗ trợ lọc số, tầng, diện tích và trạng thái.
- Hoàn thiện T09/T10/T14: tra cứu hộ theo mã/chủ hộ/căn hộ, bộ lọc/phân trang ổn định, giao diện sửa/ngừng nhân khẩu phù hợp vòng đời hộ.
- Hoàn thiện T19–T22: migration V8, hồ sơ tạm trú/tạm vắng, ngày mở/khoảng đóng, trạng thái theo giờ Việt Nam, chống overlap, kết thúc và hủy có lý do.
- Hoàn thiện T15–T18: migration V9, actor từ account port, thêm/chuyển đến/chuyển đi/chuyển hộ/đổi chủ hộ/tách hộ, lịch sử trước/sau, optimistic versions và UUID idempotency. Mở rộng browser thật cho toàn bộ nghiệp vụ; [API](docs/api/Sprint_02_Resident_API.md), [bằng chứng và hướng dẫn](docs/planning/sprints/Sprint_02_Remaining_Report.md). Chưa nghiệm thu toàn Sprint hoặc triển khai production.

- Hiển thị số điện thoại đăng nhập ở hồ sơ cá nhân thay cho tên đăng nhập; số điện thoại hiện chỉ đọc.
- Thêm ảnh nền chung cư làm mờ và giản lược phần giới thiệu trên màn hình đăng nhập, đăng ký.
- Bổ sung số điện thoại duy nhất khi đăng ký và dùng số điện thoại để đăng nhập; tài khoản cũ cần được cập nhật số điện thoại.
- Cập nhật giao diện đăng nhập, đăng ký, hồ sơ và quản lý tài khoản theo phong cách quản trị BlueMoon; bổ sung xác nhận trước khi thay đổi quyền.
- Bổ sung kiểm thử bảo mật tài khoản, CSRF và render tên người dùng; ghi báo cáo phạm vi và các rủi ro còn lại.
- Đăng nhập, đăng xuất, quản lý tài khoản theo vai trò, cập nhật hồ sơ và đổi mật khẩu; bảo vệ phiên và CSRF.
- Giao diện đăng ký kết nối API, kiểm tra thông tin và hiển thị trạng thái chờ Admin phê duyệt.
- Backend đăng ký tài khoản chờ kích hoạt, kiểm tra đầu vào và tên trùng, băm mật khẩu BCrypt; migration tạo bảng tài khoản và vai trò.
- Kế hoạch phát hành v1.0 và hướng dẫn agent cho dự án BlueMoon.
- Tài liệu giới thiệu, trạng thái, quy trình đóng góp và các quyết định dự án để hỗ trợ phối hợp nhóm.
- Backlog riêng cho Sprint 01 dựa trên kế hoạch phát hành v1.0.
- Tài liệu yêu cầu, use case, kiến trúc module và ERD khái niệm v1.0; khung backend, frontend, MySQL/Flyway và CI ban đầu.
- Bổ sung thuộc tính và ràng buộc dự kiến cho thiết kế dữ liệu v1.0.
- Thiết lập GitHub Project cho BlueMoon và tạo các issue theo task Sprint 01.
- Kế hoạch phân công bốn người theo module, epic và toàn bộ task v1.0.
- Backlog riêng cho Sprint 02–06 theo kế hoạch phát hành v1.0.
- Quy tắc làm việc chung cho thành viên và agent về tích hợp, UI/UX, dependency và GitHub Project.
