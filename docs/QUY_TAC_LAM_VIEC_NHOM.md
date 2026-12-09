# Quy tắc làm việc chung — BlueMoon

Áp dụng cho cả bốn thành viên và agent làm việc trong dự án. [Kế hoạch phân công](planning/Ke_Hoach_Cong_Viec_4_Nguoi.md) mô tả đầu mối theo module; GitHub Issues/Projects là nơi theo dõi phân công và trạng thái thực tế. Người 1–4 là nhãn tạm cho đến khi nhóm thống nhất thành viên cụ thể.

## 1. Trước khi nhận và bắt đầu task

1. Đọc `AGENTS.md`, README, `STATE.md`, backlog và quy tắc này; kiểm tra Issue/Project, nhánh và thay đổi sẵn có. Không ghi đè hoặc xóa công việc của người khác.
2. Đối chiếu task với đầu mối module, xác định một người chịu trách nhiệm chính và các phần phụ thuộc. Nếu chưa có Issue, tạo Issue hoặc nhờ người có quyền tạo trước khi nhận việc.
3. Gán Issue cho người phụ trách và chuyển Project sang **In Progress** khi thực sự bắt đầu. Nếu chưa có quyền, báo người quản lý Project cập nhật; không tự khẳng định trạng thái đã được cập nhật.
4. Lấy `main` mới nhất, tạo nhánh riêng cho task hoặc nhóm task liên quan. Mỗi PR liên kết Issue; không tự ý làm cùng một task trên nhiều nhánh mà không phối hợp.

## 2. Nền tảng và dependency

- Dùng nền tảng hiện có trong repository; không khởi tạo lại Spring Boot, React hoặc cơ sở dữ liệu chung. Mỗi người tự cài Java, Node.js và chạy MySQL phát triển riêng theo README; dùng Maven Wrapper và `npm ci`.
- Trước khi thêm hoặc đổi dependency, kiểm tra thư viện hiện có, trao đổi với Người 1 và ghi mục đích trong Issue/PR. Backend cập nhật `backend/pom.xml`; frontend cập nhật cả `frontend/package.json` và `frontend/package-lock.json`. Chạy kiểm thử/build phù hợp và cập nhật hướng dẫn nếu yêu cầu môi trường thay đổi.
- Sau khi thay đổi dependency được merge, những người liên quan cập nhật nhánh và cài lại theo cấu hình chung. Không commit `node_modules`, file `.env`, mật khẩu hoặc dữ liệu thật.

## 3. API, chức năng và tích hợp

- Trước khi hai module kết nối, người cung cấp và người sử dụng thống nhất trong Issue/PR: mục đích, định danh dữ liệu, đầu vào/đầu ra, quyền truy cập, lỗi chính và ai thực hiện; cập nhật tài liệu API khi hợp đồng được triển khai.
- Không tự tạo bản sao API/chức năng thuộc module của người khác. Nếu phần phụ thuộc chưa sẵn sàng, liên kết Issue phụ thuộc, trao đổi với đầu mối và có thể dùng mock hoặc interface đã thống nhất để phát triển/kiểm thử độc lập.
- Đánh dấu rõ mock và phần chưa tích hợp; không đưa mock thành chức năng hoàn thành. Khi API thật sẵn sàng, thay mock, kiểm tra hợp đồng, quyền và luồng tích hợp trước khi nghiệm thu.
- Thứ tự tích hợp nghiệp vụ: **hộ/căn hộ → khoản thu → thanh toán/công nợ → thống kê**. Người 1 phối hợp thống nhất cơ chế xác thực và phân quyền; không bỏ qua kiểm tra quyền phía backend.

## 4. UI/UX và frontend dùng chung

- Người 1 điều phối layout, điều hướng, cấu hình kết nối API và các thành phần chung; các thành viên trao đổi trước khi đổi chúng. Tái sử dụng thành phần và quy ước hiện có thay vì tự xây bộ giao diện riêng cho từng module.
- Khi bổ sung mẫu giao diện chưa có, thống nhất trong Issue/PR về bố cục, màu sắc, kiểu chữ, nút, biểu mẫu, thông báo lỗi, trạng thái tải/rỗng và xác nhận thao tác; ghi lại trong tài liệu hoặc thành phần dùng chung sau khi thống nhất.
- Kiểm tra giao diện tiếng Việt, màn hình nhỏ, nhãn trường và khả năng sử dụng bằng bàn phím trong phạm vi thay đổi. Không coi giao diện mẫu hoặc dữ liệu giả là luồng nghiệp vụ đã hoàn thành.

## 5. Dữ liệu, migration và file dùng chung

- Mỗi người dùng database phát triển riêng, không trực tiếp sửa database của thành viên khác. Người phụ trách module quản lý dữ liệu nội bộ; truy cập liên module qua hợp đồng đã thống nhất.
- Flyway có một chuỗi phiên bản chung: đăng ký phiên bản trong Issue/PR, kiểm tra các PR đang mở và nhờ Người 1 điều phối. Merge theo thứ tự phụ thuộc; kiểm tra migration trên MySQL từ schema sạch và từ phiên bản trước khi phù hợp. Không sửa migration đã được áp dụng; tạo migration mới để điều chỉnh.
- Trao đổi trước khi sửa file chung như `pom.xml`, `package.json`, cấu hình ứng dụng, router, layout và tài liệu trạng thái. Mỗi PR giữ phạm vi nhỏ; người merge đối chiếu thay đổi hiện có và giải quyết xung đột cùng các bên liên quan.
- Bảo vệ dữ liệu cư dân và lịch sử tài chính; thực hiện các quy tắc về tiền, khoản tự nguyện, giao dịch và quyền truy cập trong `AGENTS.md`.

## 6. Hoàn thành, review và cập nhật trạng thái

1. Người phụ trách chạy kiểm thử phù hợp, ghi kết quả, phần chưa kiểm tra và lý do; tạo PR liên kết Issue, mô tả thay đổi, API/migration/dependency liên quan và các phụ thuộc.
2. Nhờ thành viên khác review; xử lý phản hồi và CI. Với thay đổi ảnh hưởng module khác, đầu mối module liên quan kiểm tra hợp đồng và tích hợp. Nếu bị chặn, ghi rõ phần chờ và người phối hợp trong Issue; giữ **In Progress** hoặc **Todo** theo thực tế, không chuyển **Done**.
3. Chỉ khi thay đổi đã được review, kiểm thử phù hợp và merge, người phụ trách hoặc người có quyền đóng Issue và chuyển Project sang **Done**; đối chiếu cả trạng thái Issue và Project. Đóng Issue hoặc merge PR không được mặc định là Project đã tự cập nhật.
4. Cập nhật `STATE.md` nếu hiện trạng chung thay đổi, `CHANGELOG.md` cho thay đổi đáng chú ý và `DECISIONS.md` cho quyết định lâu dài, trong cùng nhánh/PR khi phù hợp. Báo rõ bằng chứng, việc còn lại và trạng thái GitHub đã xác minh.

Agent tuân theo cùng quy trình trong phạm vi nhiệm vụ và quyền được giao; không tự nhận đã cập nhật, kiểm thử hoặc hoàn thành khi chưa xác minh. Nếu không có quyền GitHub hoặc thao tác thất bại, báo cụ thể để thành viên có quyền xử lý.
