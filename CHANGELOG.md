# Nhật ký thay đổi

## 2026-12-18 — Docker và xác minh Sprint 06 local

- Thêm Dockerfile frontend/backend, Nginx proxy và Compose profile `app`; build image và smoke-test local đạt.
- Đồng bộ test hộ gia đình với API hiện hành, tách database migration test, và bổ sung các biến MySQL vào runner cùng CI config.
- Kiểm thử local đạt: frontend 29/29 test, lint/build đạt; backend 117 test, 0 lỗi/failure, 3 skipped trên MySQL 8.4 cô lập.
- Chưa nghiệm thu UAT, review độc lập, benchmark hiệu năng, backup/restore hoặc triển khai production.

## 2026-12-16 — Nhóm điều hướng quản lý dân cư

- Gom các trang hộ và nhân khẩu, tạm trú tạm vắng, biến động nhân khẩu và thống kê dân cư vào nhóm điều hướng có thể mở đóng.

## 2026-12-16 — Tự động hủy cư trú khi chuyển đi

- Khi xác nhận chuyển đi, tự động hủy hồ sơ tạm trú hoặc tạm vắng đang hiệu lực và sắp diễn ra trong cùng giao dịch, giữ lịch sử và lý do hủy.

## 2026-12-16 — Họ tên trên hồ sơ cư trú

- Hiển thị họ tên nhân khẩu trong danh sách cư trú, bộ lọc đang áp dụng và biểu mẫu đăng ký để dễ nhận diện.

## 2026-12-16 — Thu gọn lựa chọn biến động

- Bỏ Chuyển đến khỏi bộ lọc lịch sử và biểu đồ thống kê. Các bản ghi cũ vẫn xuất hiện trong lịch sử khi chọn Tất cả.

## 2026-12-16 — Chuyển đi từ danh sách thành viên

- Đưa thao tác chuyển đi vào từng nhân khẩu đang cư trú, có xác nhận và lý do. Bỏ lối ghi nhận biến động riêng trong chi tiết hộ và thao tác chuyển đến trên giao diện.

## 2026-12-16 — Biểu đồ giới tính

- Biểu đồ giới tính chỉ hiển thị Nam và Nữ, tính tỷ lệ theo tổng hai nhóm và ghi rõ số cư dân không thuộc phạm vi biểu đồ khi có.

## 2026-12-16 — Họ tên trong lịch sử biến động

- Hiển thị họ tên hiện tại của nhân khẩu trong lịch sử biến động, bao gồm nhân khẩu đã chuyển đi. Giữ mã làm phương án dự phòng khi chưa có tên.

## 2026-12-16 — Làm rõ điều kiện ghi nhận biến động

- Thông báo điều kiện trạng thái nhân khẩu khi chọn chuyển đến hoặc chuyển đi, kiểm tra trước khi xác nhận và xóa thông báo thành công cũ khi mở biểu mẫu mới.

## 2026-12-16 — Biểu đồ thống kê dân cư

- Thể hiện giới tính và nhóm tuổi bằng biểu đồ vòng có số lượng, tỷ lệ và trạng thái rỗng. Biểu đồ biến động chỉ hiển thị ba loại đang sử dụng và tổng tương ứng.

## 2026-12-16 — Bộ lọc lịch sử biến động

- Gom hộ gia đình, loại biến động và khoảng ngày vào một khu vực lọc chung, có nút xóa điều kiện và tải lại dữ liệu. Danh sách tự cập nhật theo điều kiện đã chọn.

## 2026-12-16 — Tra cứu lịch sử theo hộ

- Bỏ bộ lọc nhân khẩu trên trang lịch sử biến động. Chọn hộ sẽ hiển thị lịch sử liên quan đến hộ đó, bao gồm nhân khẩu đã chuyển đi; biểu mẫu ghi nhận vẫn cho phép chọn nhân khẩu.

## 2026-12-16 — Loại biến động nhân khẩu

- Thu gọn lựa chọn ghi nhận và lọc biến động còn Thêm nhân khẩu, Chuyển đến và Chuyển đi. Các bản ghi lịch sử cũ vẫn được giữ và hiển thị khi xem tất cả.

## 2026-12-15 — Ghi nhận biến động trong chi tiết hộ

- Đưa các thao tác biến động vào chi tiết hộ gia đình, giữ trang Biến động nhân khẩu để lọc và tra cứu lịch sử. Sau khi ghi nhận, cập nhật lại thông tin hộ và danh sách thành viên.
- Cho phép chọn nhân khẩu đã ngừng cư trú trong hộ ngừng hoạt động để ghi nhận chuyển đến hộ đang hoạt động. Hộp xác nhận được hiển thị trước khi gửi thay đổi.

## 2026-12-11 — Chi tiết hộ và popup nhân khẩu

- Gom Tra cứu và Thêm hộ thành nhóm nút cạnh nhau ở tiêu đề; nút tra cứu có icon kính lúp, nền xanh nhạt và khoảng cách rõ với danh sách.

- Chuyển Tra cứu hộ gia đình và Thêm hộ gia đình vào popup giữa màn hình; giữ biểu mẫu/API hiện có, tìm kiếm xong đóng popup và cập nhật danh sách.

- Chi tiết hộ mở trong một popup lớn; thêm/sửa nhân khẩu và ngưng hộ chuyển nội dung ngay trong popup, có nút quay lại, giữ bộ lọc và vị trí danh sách. Không chồng thêm dialog.

- Thu gọn ngưng hoạt động hộ thành một nút ở cuối chi tiết, có dialog Xác nhận/Hủy, lý do và cảnh báo bảo toàn lịch sử. Chỉ báo thành công sau khi API hoàn tất.
- Hiển thị Tổng nhân khẩu: số lượng, bỏ tiêu đề Quản lý nhân khẩu, trình bày thành viên theo thẻ và đổi thao tác sửa thành nút Sửa thông tin. Thêm/sửa nhân khẩu mở popup, giữ kiểm tra dữ liệu và các API hiện có.


## 2026-12-11 — Danh sách khoản thu theo hạn đóng

- Bỏ khung mô tả phạm vi trên trang Thu phí bắt buộc và công nợ để bộ lọc và danh sách nằm cao hơn.

- Trang Thu phí bắt buộc và công nợ nêu rõ phạm vi; hiển thị khoản còn hạn không giới hạn kỳ tháng, ưu tiên chưa thanh toán → một phần → đã đủ. Tách bảng trễ hạn màu đỏ chỉ cho nghĩa vụ còn nợ; bộ lọc và lịch sử thu gọn vào modal.
- Trang Khoản thu thêm Còn thời hạn / Tất cả. Ngày SQL của khoản thu trả ISO yyyy-MM-dd để lọc hạn không lệch ngày do múi giờ.


## 2026-12-11 — Tích hợp Sprint 03–05

- Kết hợp cập nhật UI/API khoản thu Sprint 03 với thanh toán, công nợ, thống kê và Excel của Sprint 04–05. Bổ sung dialog phát hành đóng góp tự nguyện, không tạo nghĩa vụ bắt buộc.
- Giải quyết trùng migration V16: giữ V16 Sprint 03, đặt migration thanh toán ở V17–V19; runner MySQL cấp database kiểm thử riêng cho khoản thu. Xem README về lịch sử schema không tương thích của nhánh Sprint 04/05 cũ.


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
## Unreleased

- Hoàn thiện Sprint 05 và xác minh local: đóng góp tự nguyện có nguồn payment V18, phát hành không tạo nghĩa vụ/công nợ, ghi nhận/điều chỉnh/hủy và báo cáo thực theo hộ/khoản/Excel. Sửa SQL thống kê, lọc ngày Việt Nam, lặp nhân khẩu, tìm kiếm và độ chính xác file xuất. MySQL/Edge/migration 10/10 và frontend 23/23 đạt; chưa commit/review/merge. Chi tiết tại `docs/planning/sprints/Sprint_05_Acceptance_Report.md`.
- Bổ sung Phase 05 Sprint 05: cơ chế xuất Excel chung bằng Apache POI cho công nợ, đóng góp và nhân khẩu; thêm API dưới `/api/statistics/reports/**`, nút xuất tại trang thống kê và bảo vệ bằng vai trò ADMIN/MANAGER. Báo cáo nhân khẩu không xuất CCCD; đóng góp tự nguyện được ghi rõ NOT_TRACKED do thiếu nguồn dữ liệu theo hộ. IMPLEMENTED — NOT TESTED; S05-T18 PENDING.
- Bổ sung Phase 04 Sprint 05: Dashboard quản trị và API tổng hợp KPI tài chính bắt buộc, hộ/cư dân, trạng thái thanh toán, xu hướng thu phí và phân bố dân cư từ các service thống kê hiện có. Bộ lọc thời gian cho xu hướng/biến động; không tính khoản tự nguyện. IMPLEMENTED — NOT TESTED.
- Bổ sung Phase 03 Sprint 05: API và trang thống kê dân cư tổng hợp hộ, nhân khẩu hiện tại, giới tính/độ tuổi, tạm trú/tạm vắng và biến động theo khoảng ngày. Nhóm tuổi cấu hình được; không trả thông tin cá nhân. IMPLEMENTED — NOT TESTED.
- Bổ sung Phase 01 Sprint 05: API và giao diện thống kê khoản thu theo loại/kỳ, tổng hợp khoản bắt buộc từ nghĩa vụ và giao dịch còn hiệu lực; đóng góp tự nguyện được đánh dấu chưa theo dõi do Sprint 04 chưa có nguồn giao dịch phù hợp. IMPLEMENTED — NOT TESTED.
- Bổ sung Phase 02 Sprint 05: API và giao diện thống kê chi tiết theo hộ, lịch sử giao dịch hiệu lực và xu hướng theo thời gian; phân biệt kỳ phát sinh nghĩa vụ với ngày ghi nhận thanh toán. Đóng góp tự nguyện tiếp tục NOT_TRACKED do thiếu nguồn dữ liệu. IMPLEMENTED — NOT TESTED.
- Sửa lỗi backend không khởi động do `PaymentService` yêu cầu ObjectMapper của Jackson 2; chuyển sang Jackson 3 đang được Spring Boot cấu hình.
- Sửa lỗi backend không khởi động do `PaymentService` yêu cầu ObjectMapper của Jackson 2; chuyển sang Jackson 3 đang được Spring Boot cấu hình.
- Hoàn thiện Phase 05 Sprint 04: mẫu biên nhận thanh toán xem trước/in từ dữ liệu giao dịch thực; thể hiện trạng thái hiệu lực/điều chỉnh, chặn in giao dịch đã hủy và tối ưu trang in. Cập nhật báo cáo bàn giao cho toàn bộ 20 task; S04-T20 vẫn PENDING. IMPLEMENTED — NOT TESTED.
- Bổ sung Phase 04 của Sprint 04: điều chỉnh/hủy giao dịch thanh toán, cập nhật công nợ nguyên tử, bảo toàn số tiền gốc và trạng thái, cùng audit log lý do/người/thời gian/trước-sau. Giao diện chi tiết lịch sử có xác nhận và yêu cầu lý do. Trạng thái IMPLEMENTED — NOT TESTED; không viết/chạy test.
- Bổ sung Phase 03 của Sprint 04: API lịch sử/chi tiết thanh toán, bộ lọc theo ngày/hộ/khoản thu, phân trang và sắp xếp, cùng giao diện lịch sử và dialog chi tiết giao dịch. Trạng thái IMPLEMENTED — NOT TESTED; không triển khai điều chỉnh/hủy hoặc in biên nhận.
- Bổ sung payment core Phase 01: migration V16, API ghi nhận từng phần/toàn phần dựa trên `household_fees`, idempotency, kiểm soát thanh toán đồng thời và số dư/trạng thái trong response. Trạng thái IMPLEMENTED — NOT TESTED; chưa hỗ trợ đóng góp tự nguyện do Sprint 03 chưa tạo nguồn nghĩa vụ tương ứng.
- Bổ sung API danh sách phải thu có phân trang/tìm kiếm/bộ lọc và giao diện thu phí/công nợ; hiển thị số phải đóng, đã đóng, còn thiếu, xác nhận thanh toán toàn phần/từng phần và loại khoản tự nguyện khỏi công nợ. Trạng thái IMPLEMENTED — NOT TESTED.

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
