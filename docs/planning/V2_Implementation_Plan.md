# Kế hoạch phát triển BlueMoon V2.0

**Trạng thái:** Bản kế hoạch sơ bộ; các quy tắc nghiệp vụ chưa được người dùng xác nhận được ghi là câu hỏi, chưa xem như quyết định.

## 1. Căn cứ và hiện trạng

- Nhánh làm việc hiện tại: `main`, sạch và đồng bộ với `origin/main` tại thời điểm lập kế hoạch. V2 chưa được triển khai trong tài liệu hoặc mã nguồn ở nhánh này.
- V1 đang dùng modular monolith: React/TypeScript/Vite, Spring Boot/Java, MySQL và Flyway. Các module hiện có gồm tài khoản, cư dân/căn hộ/hộ, khoản thu, thanh toán và thống kê.
- V1 dùng `fees` và `household_fees` để phát hành nghĩa vụ; `payments` và Payment Service ghi nhận/điều chỉnh thanh toán dựa trên nghĩa vụ hộ. Dashboard và thống kê đã tổng hợp khoản thu hiện có.
- Tài liệu dự án xác định xe, điện, nước và Internet là phạm vi V2. Google Sheet cũng xác nhận phạm vi V2 còn chưa làm, trong khi các chi tiết phân tích/thiết kế cho phần này chưa được chốt.
- Tham chiếu: `docs/planning/architecture.md`, `docs/planning/requirements_v1.0.md`, `docs/planning/erd_v1.0.md`, `docs/DECISIONS.md`, `docs/planning/sprints/Sprint_06_Backlog.md`, Google Sheet “BlueMoon - Nhóm 1 - Phân công Sprint (v2, đối chiếu code)”.

## 2. Mục tiêu V2

1. Quản lý xe máy và ô tô gắn với hộ gia đình: thêm, sửa, ngừng/xóa theo quy tắc lưu lịch sử, tra cứu.
2. Tạo phí gửi xe hàng tháng theo mức hiện được cung cấp: xe máy **70.000 đồng/xe/tháng**, ô tô **1.200.000 đồng/xe/tháng**.
3. Tạo khoản thu điện, nước và Internet hàng tháng dựa trên thông báo/hóa đơn của nhà cung cấp.
4. Thu các nghĩa vụ V2 bằng quy trình thu tiền hiện tại và lưu lịch sử điều chỉnh/hủy.
5. Thống kê doanh thu, phải thu, đã thu và còn nợ theo loại phí, kỳ thu và hộ.

## 3. Nguyên tắc thiết kế

- Giữ modular monolith và các công nghệ/quy ước hiện tại; không viết lại module đang hoạt động.
- Dùng `fees`/`household_fees` làm nghĩa vụ chung và `payments` làm sổ thanh toán chung nếu nghiệp vụ sau khi xác nhận phù hợp. Không tạo luồng nhận tiền thứ hai.
- Mỗi khoản phát hành giữ ảnh chụp căn cứ tính tại thời điểm phát hành để thay đổi xe, đơn giá hoặc dữ liệu sử dụng về sau không làm sai lịch sử.
- Thiết kế dữ liệu chi tiết cho xe và căn cứ dịch vụ sao cho không nhân bản thông tin hộ, cư dân, hóa đơn hay giao dịch.
- Nếu cần schema, chỉ thêm migration Flyway tiếp theo sau V19 trên `main`; không sửa migration đã chạy, không xóa/cập nhật dữ liệu V1 bằng migration phá hủy. Mỗi migration phải kiểm tra trên database kiểm thử riêng và chứng minh dữ liệu cũ được giữ.
- Quyền truy cập giữ theo ma trận ADMIN/MANAGER hiện có; xác nhận lại quyền cho từng thao tác trước khi xây dựng API.
- Không lập trình một chức năng V2 trước khi người dùng trao đổi và xác nhận quy tắc của chính chức năng đó. Sau khi hoàn tất một chức năng mới chuyển sang hỏi chức năng tiếp theo.

## 4. Phân rã chức năng và phụ thuộc

| Mã | Chức năng | Đầu ra chính | Phụ thuộc / điều cần xác nhận |
|---|---|---|---|
| V2-F1 | Quản lý phương tiện | Danh sách, thêm, sửa, tra cứu, ngừng/xóa xe; liên kết hộ; kiểm tra dữ liệu và quyền | Trường dữ liệu xe; cách xử lý biển số trùng; xe chuyển hộ; xóa cứng hay ngừng sử dụng; trường hợp hộ không còn ACTIVE |
| V2-F2 | Phí gửi xe tháng | Tính phí theo số xe đủ điều kiện và mức giá xe máy/ô tô; xem trước, phát hành nghĩa vụ theo hộ | Quy tắc tính khi thêm/bớt xe giữa tháng; ngày hiệu lực đơn giá; miễn/giảm, xe ngừng sử dụng; gộp nhiều xe vào nghĩa vụ hộ hay hiển thị chi tiết từng xe |
| V2-F3 | Phí điện, nước, Internet | Nhập thông tin hóa đơn/thông báo nhà cung cấp và tạo nghĩa vụ hàng tháng | Cách phân bổ tổng hóa đơn; dữ liệu công-tơ/định mức; Internet tính đều hay theo gói/hộ; nhập theo hộ hay toàn tòa nhà; kiểm soát nhập trùng/điều chỉnh hóa đơn |
| V2-F4 | Thu các phí V2 | Hiển thị nghĩa vụ mới trong trang thu phí/công nợ; ghi nhận, in biên nhận, điều chỉnh/hủy theo sổ payment hiện có | Các loại phí có cho nộp nhiều lần, nộp thừa, hoàn tiền hay không; nguyên tắc phân quyền và lọc hiện tại |
| V2-F5 | Thống kê phí V2 | Doanh thu, tổng phải thu, đã thu, còn nợ; lọc theo kỳ, hộ, loại phí; xuất báo cáo nếu được xác nhận | Định nghĩa doanh thu và trạng thái; tính khoản hủy/điều chỉnh; dữ liệu truy nguyên theo xe/hóa đơn; có yêu cầu biểu đồ hay export riêng không |

Thứ tự phụ thuộc dự kiến: **F1 → F2; xác nhận mô hình khoản thu chung → F3/F4; F5 sau khi dữ liệu và quy tắc thu đã ổn định.** Có thể phát triển F3 song song với F2 sau khi chốt hợp đồng chung cho cách tạo nghĩa vụ và ảnh chụp căn cứ tính.

## 5. Lộ trình đề xuất

Đây là các giai đoạn kỹ thuật; chưa gán ngày, người phụ trách hay cam kết số sprint vì nhóm chưa xác nhận năng lực và lịch.

### Giai đoạn 0 — Chốt yêu cầu và kiểm tra điểm xuất phát

- Đối chiếu V1 trên `main`, API, database và quy tắc quyền; xác nhận V1 ổn định trước khi thêm chức năng.
- Làm rõ từng chức năng F1–F5 theo thứ tự, mỗi lần chỉ làm rõ một chức năng.
- Viết user story, tiêu chí nghiệm thu, quy tắc lỗi/biên và phác thảo màn hình cho chức năng đang được hỏi.
- Chỉ sau khi người dùng xác nhận mới khóa thiết kế chức năng đó và bắt đầu code.

### Giai đoạn 1 — Xe và phí gửi xe

- F1: migration bổ sung (nếu cần), model/repository/service/API, quyền và giao diện CRUD/tra cứu xe.
- F2: tính trước khoản thu theo kỳ và snapshot số xe/loại xe/đơn giá; phát hành nghĩa vụ hộ bằng luồng thu chung.
- Kiểm thử biển số, hộ không hợp lệ, trùng dữ liệu, xe ngừng/chuyển hộ, kỳ thu trùng và số tiền chính xác.

### Giai đoạn 2 — Điện, nước và Internet

- F3: nhập thông tin nguồn hóa đơn và tạo khoản thu theo quy tắc phân bổ đã được xác nhận.
- Lưu nguồn chứng từ, kỳ hóa đơn và snapshot căn cứ tính; chống nhập/phát hành trùng, có lịch sử sửa sai.
- Kiểm thử số liệu thiếu, hóa đơn điều chỉnh, giá trị âm/biên, kỳ trùng và hộ thay đổi trạng thái.

### Giai đoạn 3 — Tích hợp thu phí và thống kê

- F4: đưa nghĩa vụ V2 vào danh sách công nợ/thu tiền hiện tại, tiếp tục dùng idempotency, audit điều chỉnh/hủy và biên nhận hiện có.
- F5: bổ sung lọc/tổng hợp theo loại phí và kỳ; đối chiếu tổng phải thu = đã thu + còn nợ theo quy tắc trạng thái đã chốt.
- Bổ sung thống kê hộ còn nợ và loại trừ giao dịch hủy đúng như sổ payment hiện tại.

### Giai đoạn 4 — Hồi quy, nghiệm thu và tài liệu

- Chạy test đơn vị, tích hợp MySQL/migration, API và trình duyệt trên môi trường kiểm thử riêng; regression các luồng V1.
- Kiểm tra quyền, CSRF/XSS, dữ liệu đầu vào, truy vấn/index và sao lưu/phục hồi trước phát hành.
- Cập nhật SRS, ERD, API, hướng dẫn sử dụng và release notes; chỉ phát hành sau nghiệm thu.

## 6. Tiêu chí hoàn thành V2

- Tất cả F1–F5 có tiêu chí chấp nhận được người dùng xác nhận và hoàn tất.
- Migration nâng cấp schema V1 không làm mất dữ liệu; kiểm tra được trên bản sao/database test.
- Thu phí V2 dùng cùng một sổ giao dịch, tra được căn cứ tính và giữ lịch sử sau khi dữ liệu xe/hóa đơn đổi.
- Các tổng số thống kê được đối chiếu bằng test; giao dịch hủy/điều chỉnh thể hiện nhất quán.
- Các quyền, kiểm tra đầu vào, test nghiệp vụ quan trọng, tài liệu và hồi quy V1 đều đạt.

## 7. Câu hỏi nghiệp vụ còn mở

Các câu hỏi này sẽ được hỏi theo từng chức năng ngay trước khi triển khai, không cần trả lời tất cả một lúc:

- **F1:** Hồ sơ xe cần lưu trường nào và “xóa” xe là xóa hẳn hay ngừng tính phí nhưng giữ lịch sử?
- **F2:** Tính trọn tháng hay tính theo ngày khi xe bắt đầu/ngừng giữa kỳ; giá có thể thay đổi theo thời gian không?
- **F3:** Điện/nước dựa trên chỉ số từng hộ hay chia hóa đơn nhà cung cấp; Internet áp dụng mức chung hay theo gói/hộ?
- **F4:** Có cần nộp một phần, nộp thừa hoặc hoàn tiền không?
- **F5:** Có yêu cầu xuất Excel riêng cho báo cáo V2 hay dùng chức năng export hiện có?

## 8. Cách bắt đầu sau khi duyệt kế hoạch

Chức năng đầu tiên đề xuất là **V2-F1 — Quản lý phương tiện**. Trước khi code, sẽ hỏi riêng về trường dữ liệu xe, quy tắc biển số, quan hệ xe–hộ và cách ngừng/xóa; chờ bạn xác nhận rồi mới thực hiện F1. Khi F1 được xem xét xong, mới chuyển sang hỏi quy tắc F2.
