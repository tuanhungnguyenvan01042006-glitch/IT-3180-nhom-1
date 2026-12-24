# Trạng thái dự án

## 2026-12-25 — Bỏ ngày chốt xe, đã thử điền form và phát hành thật trên DB riêng

- Form/DTO/danh sách phí xe bỏ ngày chốt; tên, tháng thu, hạn đóng, mô tả là thông tin tạo/sửa. Backend tự tính xe đăng ký hiệu lực theo tháng thu, không lấy hạn đóng làm mốc; nháp cũ không cần nhập lại. Giữ snapshot/khoản đã phát hành, không migration mới (vẫn V32).
- Edge kết nối Spring + MySQL thật biệt lập: điền “Phí gửi xe tháng 08/2046”, tháng 2046-08, hạn 2046-08-01, mô tả; tạo nháp 201, phát hành trực tiếp 204; DB ghi 1 nghĩa vụ 1.270.000 đồng, snapshot 1 xe máy × 70.000 + 1 ô tô × 1.200.000. Xe bắt đầu 2046-09 và xe hủy từ 2046-08 không được tính. Đã xem ảnh form desktop/danh sách published mobile. Môi trường thử tự dọn, không tạo công nợ thử trên DB người dùng.
- 17/17 test MySQL, 42/42 test frontend đạt; build/lint đạt (6 cảnh báo lint hiện hữu); UI fixture xác nhận không trường/ngày chốt trong POST và luồng lỗi/ngày sai/sửa/phát hành vẫn đạt. Test trình duyệt thật tại frontend/tests/parking-billing-live-browser.mjs, chạy qua backend biệt lập cổng 18081 và dữ liệu giả E2E-PARK.
- Backend local đã nạp bản mới PID 32452, cổng 8080, runtime assessment-build/parking-no-cutoff-runtime. Cần tải lại trang/đăng nhập lại sau restart. Chưa commit/push.

## 2026-12-24 — Phí gửi xe chuyển sang Quản lý nhà xe, đã nạp local

- Theo yêu cầu mới, thay phạm vi trước đây tạm bỏ qua xe: Quản lý nhà xe → Phí gửi xe quản lý nháp, sửa đầy đủ, danh sách năm/tháng, xóa nháp và phát hành trực tiếp có xác nhận ngắn. Published không sửa/xóa. Giữ tính theo xe/đơn giá và đăng ký/duyệt/hủy xe, không áp dụng công thức diện tích hoặc nhập tiền tiện ích.
- Công nợ/lịch sử/bộ lọc dùng PARKING; UTILITY còn điện/nước/Internet. Tổng quan và thống kê tách phí xe, không tính lặp. [API](api/Parking_Billing_API.md).
- 17/17 kiểm thử MySQL biệt lập đạt: 4 lifecycle phí xe, 1 nâng cấp V31→V32/lặp migration, 4 đăng ký/hủy xe, 8 tiện ích. Frontend 42/42 đạt; build/lint đạt (còn cảnh báo lint hiện hữu). Edge desktop/mobile kiểm tra chuyển module, ngày sai, sửa tháng/hạn, phát hành trực tiếp, dữ liệu xe thay đổi, bảo vệ published và bộ lọc riêng; hồi quy UI nội bộ/tiện ích đạt, đã xem ảnh desktop/mobile.
- Local backend PID 25764 cổng 8080, runtime riêng assessment-build/parking-billing-runtime, Flyway V32. Sao lưu trước migration: assessment-build/parking-v31-backup.sql. Đối chiếu trước/sau: household_fees 120/tổng 51.771.000; payments 75/tổng 21.784.500; parking_batches 1; parking_snapshots 20, giữ nguyên. Nháp kiểm tra trực tiếp tạo 201/sửa 204/ngày sai 400/phiên bản sai 409/xóa 204; khoản cũ đọc được và xóa bị chặn 409. Không phát hành khoản giả trên DB người dùng. Cần tải lại trang/đăng nhập lại sau restart. Chưa commit/push.

## 2026-12-24 — Phát hành tiện ích trực tiếp đã chạy trên local

- Bản nháp đã lưu tiền có nút Phát hành ngay trong danh sách, chỉ qua hộp xác nhận ngắn. Không mở màn hình phân bổ/xem trước, không gọi API preview/allocations trong luồng UI mới; sửa tiền ở form tạo/sửa.
- issue lấy utility_lines đã lưu trong database và kiểm tra draftVersion dưới khóa nguồn, không nhận tiền ghi đè từ client. Chặn thiếu tiền, bản nháp thay đổi và phát hành đồng thời/trùng. Các API cũ giữ tương thích.
- 42/42 test frontend, 8/8 test tiện ích MySQL biệt lập đạt; build/lint đạt (6 cảnh báo cũ), Edge desktop/mobile xác nhận không có bước/API xem trước hoặc phân bổ. Đã xem ảnh hộp xác nhận trên mobile.
- Đã build và nạp backend runtime riêng, PID 31060 cổng 8080; Flyway V31, không cần migration. Kiểm tra trực tiếp tạo nháp 1.000 VNĐ trả 201, có draftVersion, endpoint issue từ chối phiên bản sai 409 và nháp thử đã xóa 204/404; không thêm công nợ giả vào DB người dùng. Phát hành thành công/chống trùng được kiểm tra trên DB biệt lập. Cần tải lại trang/đăng nhập lại sau restart. Không thay đổi phần gửi xe.

## 2026-12-24 — Đã nạp backend local mới, hết lỗi thiếu thông tin khi tạo điện

- Tái hiện trực tiếp cổng 8080: cùng payload điện gồm tiền từng hộ, không có reference, trả 400 “Thiếu thông tin bắt buộc”. Backend PID 31204 chạy từ 20:14, schema Invoice không có lines; Vite 5173 đã phục vụ form mới không có ô mã.
- Đã thay riêng backend bằng JAR mới, PID 28732 tại 8080, giữ profiles apartments,local-demo và database bluemoon_demo. Schema API đã có lines. Cùng yêu cầu trả 201, lưu 1.000 VNĐ/1 hộ, preview 200 có token. Nháp thử đã xóa qua API (204, GET sau đó 404); không phát hành nghĩa vụ giả vào DB người dùng.
- Flyway xác nhận V31/up to date, không migration mới. Đối chiếu trước/sau: utility_invoices 0, utility_lines 0, household_fees 100, payments 75, migrations 31. Không sửa schema hoặc dữ liệu nghiệp vụ cũ.
- 7/7 UtilityLifecycleIntegrationTests trên MySQL biệt lập đạt; test bổ sung tạo điện không mã với tiền ngay trong form, preview, publish và tra cứu 2 nghĩa vụ còn nợ thành công. Cần tải lại trang/đăng nhập lại vì backend restart làm hết phiên cũ. Chưa commit/push.

## 2026-12-24 — Tiền VNĐ và bỏ mã khoản thu khỏi giao diện tiện ích

- Form tạo/sửa có vùng nhập Số tiền phải thu (VNĐ) theo từng hộ của đúng dịch vụ. Tải tiền đã lưu khi sửa; metadata và lines lưu cùng transaction. Bỏ mã khỏi form/danh sách/chi tiết/xác nhận; mã nội bộ tương thích schema tự sinh khi không gửi, dữ liệu cũ giữ nguyên.
- Backend nhận lines tùy chọn cùng POST/PUT, rollback toàn bộ khi tiền sai. Khoản mới phát hành dùng tên dịch vụ/tháng. Không đổi chức năng nhà xe/gửi xe.
- Build frontend/JAR đạt; 42/42 test frontend và 6/6 UtilityLifecycleIntegrationTests MySQL biệt lập đạt, gồm tạo/sửa có tiền không cần reference và rollback khi lỗi. Edge fixture kiểm tra nhập tiền ngay trên form, sửa/tải lại giữ tiền, không còn ô mã, phát hành và xóa nháp đạt. Đã xem ảnh form. Chưa khởi động lại dịch vụ hoặc commit/push.

## 2026-12-24 — Đồng bộ vòng đời khoản thu tiện ích

- Trên `fix/phi-noi-bo`: tiện ích có tạo bản nháp, danh sách năm/tháng, sửa đủ dịch vụ/tháng/mã/ngày/hạn/mô tả, xóa nháp, lưu phân bổ, xem trước và xác nhận phát hành ngay từ danh sách. Khoản đã phát hành chặn sửa/xóa; điều chỉnh có lý do/audit và không thấp hơn số đã đóng.
- Theo yêu cầu chủ dự án, mỗi loại điện/nước/Internet lập khoản riêng; bỏ tổng hóa đơn nhà cung cấp/chênh lệch, tự cộng tổng tiền từng hộ của đúng dịch vụ. Không dùng công thức diện tích của phí nội bộ. Đổi dịch vụ/tháng cảnh báo nhập lại phân bổ; trùng kỳ rollback cả dữ liệu nguồn và phân bổ.
- Header X-Utility-Preview bắt buộc khi phát hành; dữ liệu thay đổi trả 409, UI tải lại nguồn/phân bổ và yêu cầu xem trước lại. Tiền truyền chuỗi thập phân, tên nghĩa vụ kèm mã khoản thu để tra cứu. Không có migration mới hoặc sửa hàng loạt dữ liệu cũ.
- Xác minh: build frontend/JAR đạt; 42 test frontend đạt; 5 test UtilityLifecycleIntegrationTests trên MySQL biệt lập đạt (gồm tiền lớn chính xác, ba dịch vụ độc lập, hạn sai, rollback kỳ trùng, snapshot cũ, phát hành đồng thời và điều chỉnh dưới tiền đã đóng). 17 test reporting đạt, 1 browser integration có sẵn bỏ qua do thiếu APARTMENTS_UI_DIST. Lint còn 6 cảnh báo cũ ngoài phạm vi sửa.
- Đã kiểm tra Edge với API fixture ở desktop/mobile: tạo/sửa/xóa, nhập riêng từng hộ, lưu và mở lại sau reload, tổng độc lập, lỗi ngày, snapshot thay đổi, chặn thao tác sửa/xóa nguồn đã phát hành. Hồi quy UI phí nội bộ đạt. Không sửa file nhà xe/gửi xe hoặc nhánh mở phát hành gửi xe trong PaymentPage. Chưa commit/push, chưa khởi động lại dịch vụ ứng dụng.

## 2026-12-24 — Luồng bản nháp trên nhánh fix/phi-noi-bo

- Đã tạo/chuyển sang `fix/phi-noi-bo`, giữ các sửa đổi phí nội bộ từ lượt trước. Danh sách lọc theo năm/tháng thu, mặc định tháng hiện tại; tạo/sửa xong tự chọn đúng kỳ.
- Nút Tạo bản nháp chỉ lưu nháp và quay về danh sách. Sửa đủ tên/loại phí/tháng/hạn/giá/mô tả, chuyển kỳ trong transaction có chống trùng và rollback. Khoản đã phát hành không có thao tác xóa, API chặn sửa/xóa.
- Hạn đóng trước tháng thu hiện lỗi cạnh trường khi bấm tạo/sửa, không gửi POST/PUT; backend cũng từ chối trước khi ghi. Không chỉnh sửa dữ liệu ứng dụng cũ tự động.
- Xác minh: 42/42 test frontend; production build và lint đạt (7 cảnh báo cũ ngoài phạm vi sửa). MySQL 8.4 tạm: 30 test đạt, 1 browser integration có sẵn bỏ qua do thiếu APARTMENTS_UI_DIST; JAR build đạt. Đã kiểm tra sửa đồng thời vào cùng kỳ chỉ một yêu cầu thành công, rollback kỳ trùng, sửa đủ trường, chặn xóa khoản phát hành và không tạo kỳ lỗi.
- Edge headless với API fixture: bộ lọc năm/tháng, tạo nháp không preview, lỗi tiếng Việt khi ngày sai, sửa đủ trường sau reload, bảo vệ nút xóa, xác nhận lại khi dữ liệu thay đổi và bộ lọc công nợ đạt. Đã xem ảnh desktop/mobile; chưa khởi động lại dịch vụ ứng dụng và chưa commit/push.

## 2026-12-24 — Sửa khoản thu nháp và lọc công nợ

- Danh sách phí nội bộ truy cập được nháp sau tải lại trang; có sửa tên/hạn/giá, xóa để tạo lại cùng loại phí/tháng và mở lại xem trước/phát hành. Bỏ nút tải lại dự tính, tự cập nhật khi mở xem trước hoặc phát hành gặp dữ liệu thay đổi.
- Chặn hạn trước tháng thu tại backend và form; giữ khả năng sửa/xóa nháp cũ. Bộ lọc công nợ phân biệt đợt bằng tên khoản thu/loại phí/tháng, thêm OUTSTANDING và số hộ còn nợ cho đợt đã chọn.
- Kiểm tra MySQL 8.4 biệt lập: 28 test đạt, 2 bỏ qua theo cấu hình test có sẵn; build JAR đạt. Frontend: 42/42 test đạt khi chạy tuần tự; production build ở thư mục kiểm tra riêng đạt, lint chỉ có 7 cảnh báo cũ ngoài phạm vi sửa. Trình duyệt Edge với API fixture: mở lại sau reload, sửa/xóa/tạo lại nháp, chặn ngày sai, cập nhật preview 409, phát hành và lọc cả ACTIVE/OVERDUE đạt; đã xem ảnh desktop/mobile. Không thay đổi DB hoặc khởi động lại dịch vụ ứng dụng đang chạy.

## Số nhà và tra cứu phương tiện

- Frontend build đạt; ResidentHomeProfileTests trên MySQL riêng đạt: profile/billing cùng số nhà, đếm nhân khẩu đang cư trú và chặn cư dân truy cập danh sách xe quản lý. Chưa kiểm tra trực quan các bộ lọc.

- Danh sách xe quản lý hiển thị số nhà, trạng thái còn đăng ký/đã dừng theo ngày hiệu lực; lọc kết hợp số nhà, biển số, loại xe và trạng thái. Xe chờ đến tháng hủy vẫn còn đăng ký.
- Khoản thu cư dân hiển thị số nhà thay mã hộ. Hồ sơ trả thông tin căn hộ/mã căn hộ/mã hộ/số thành viên đang cư trú từ liên kết của chính tài khoản, chỉ xem.

## Yêu cầu hủy đăng ký xe theo tháng

- Xác minh: frontend build và 42 test đạt; 4 test ParkingCancellationTests/ParkingRequestTests trên MySQL riêng đạt, không bỏ qua. Đã kiểm tra phí hiện tại, phí tương lai đã phát hành, thanh toán một phần, claim chờ duyệt, quyền sở hữu, gửi đồng thời, đơn quá tháng và danh sách hóa đơn cư dân. Chưa chạy toàn bộ backend suite hoặc kiểm tra trực quan trên trình duyệt.

- Cư dân gửi yêu cầu hủy cho xe của hộ, kể cả xe chưa đến tháng bắt đầu; Admin duyệt/từ chối. Không cho gửi trùng yêu cầu chờ của một xe. Đơn hủy mặc định từ tháng kế tiếp tháng gửi, tháng hiệu lực không tính phí xe đó.
- Admin chỉ duyệt khi tháng hiệu lực còn ở tương lai. Đơn quá hạn cần từ chối để cư dân gửi lại, tránh thay đổi phí tháng đang diễn ra. Giữ nguyên phí trước tháng hủy.
- Duyệt hủy và hiệu chỉnh các kỳ tương lai chưa thanh toán chạy trong cùng transaction với khóa dùng chung khi phát hành phí. Lưu snapshot số xe và audit STOP; chặn khi hóa đơn bị ảnh hưởng có thanh toán hiệu lực (kể cả một phần) hoặc yêu cầu xác nhận thanh toán đang chờ.
- Bảo toàn hóa đơn đã phát hành; khoản phí gửi xe giảm về 0 không xuất hiện trong danh sách đóng tiền của cư dân. Các xe khác vẫn được tính phí bình thường.
- Migration V31 thêm loại yêu cầu REGISTER/CANCEL; ngày lập đơn dùng created_at hiện có. Bảng cư dân bỏ cột hộ/căn hộ, bổ sung loại yêu cầu, ngày lập đơn; bảng Admin thể hiện cùng thông tin để xét duyệt.


## Chuyển điều chỉnh cư dân từ v2.1.1 sang main

- Đã chuyển giao diện danh sách hộ, đăng ký tạm trú ngoài hộ và thống kê cư dân sang nền main; giữ các refactor và phân quyền hiện tại. Migration tạm trú được đặt V30 sau V28/V29 hiện có.
- Frontend build, lint và 42/42 test đạt; lint còn cảnh báo có sẵn. MySQL test riêng: 15/15 test cư trú, phân quyền, đồng thời và thống kê đạt; migration sạch V1–V30 thành công. Chưa chạy toàn bộ regression backend.
- Database demo main đã được sao lưu và nâng cấp từ V29 lên V30; đã đối chiếu còn 5 căn hộ, 3 hộ và thống kê hộ chuyển đến tháng 01/2025. Đã kiểm tra giao diện các mục hộ, cư trú và thống kê trên trình duyệt. Bước tiếp theo: tiếp tục chỉnh theo yêu cầu.
- Database từng áp dụng V28 tạm trú của nhánh `v2.1.1` không tương thích trực tiếp với chuỗi migration main (V28 đăng ký xe); cần kế hoạch chuyển dữ liệu riêng, không tự repair hoặc xóa dữ liệu.
- Trang cư trú hiển thị căn hộ, mã hộ và các bộ lọc đang áp dụng. Đã kiểm tra giao diện local, 42 kiểm thử frontend và 12 kiểm thử backend cư trú liên quan; backend demo đã khởi động lại.
- Chưa triển khai yêu cầu bỏ hoàn toàn trạng thái hộ bản nháp và chuyển dữ liệu nháp cũ; hệ thống vẫn hỗ trợ trạng thái này.

## Hợp nhất v2.1 vào main local

- Hợp nhất các commit v2.1 đến f69ae7b với main 368d758, giữ bảo vệ đăng nhập/refactor từ 6d81287 và nghiệp vụ V2. Đã xử lý 10 file xung đột cùng các điểm không tương thích tự merge không phát hiện.
- Giữ component hộ/thanh toán đã tách, bổ sung tháng cư trú vào component/model; giữ xuất công nợ Excel và phân nhóm phí trong giao diện thống kê V2.
- V20 nhà xe giữ nguyên; migration giới hạn đăng nhập chuyển thành V29. Kiểm tra nâng cấp V28 → V29 và database mới đạt trên MySQL riêng. Database từng dùng V20 login của main cũ cần chuyển đổi riêng theo DECISIONS.md.
- Frontend production build, 42 test và lint đạt (6 cảnh báo có sẵn). Backend đóng gói JAR thành công; 45 test đạt trong 11 lớp kiểm tra, 1 test trình duyệt bỏ qua do thiếu APARTMENTS_UI_DIST. Một fixture unit test thiếu ID đã sửa và chạy lại đạt. Chưa kiểm tra trực quan giao diện và chưa chạy toàn bộ backend suite.
- Chỉ merge local, không push main; không thay đổi database hoặc dịch vụ local đang chạy từ worktree v2.1. Thư mục outputs/ chưa theo dõi được giữ ngoài commit.


## Final Review limiter đăng nhập — 2026-12-17

- AUTH-04 xác nhận map đầy làm đăng nhập đúng nhận 429. V20 lưu giới hạn của tài khoản trên hàng `users` trong MySQL. Map giới hạn 10.000 số chưa đăng ký giải phóng mục hết hạn khi được truy cập. [Báo cáo sửa lỗi](BUG_FIX_REPORT.md)
- Hồi quy cuối đạt 170/170 backend, 34/34 frontend và 16/16 kịch bản nghiệp vụ qua Edge trên MySQL 8.4.13 cô lập. Không bỏ qua ca nào. Maven `verify`, frontend lint/build và `git diff --check` đạt. **GO cho commit/push nhánh feature để review.** [Báo cáo hồi quy](REGRESSION_TEST_REPORT.md)
- Demo chỉ dùng với database local có thể bỏ sau khi thử. Ca production xác nhận không có bootstrap bean hoặc tài khoản mẫu dù bật cùng profile `local-demo`. [Session/CSRF](SESSION_CSRF_TEST_REPORT.md)
- **NO-GO production** khi còn chờ xác minh HTTPS/proxy, bảo vệ DB/backup, quét dependency đầy đủ, quyết định về SD-06, rủi ro cố ý làm tài khoản hết lượt và sign-off. [Tổng kết Final Review](FINAL_TESTING_SUMMARY.md)

## Bảo mật và hồi quy v1.0 — 2026-12-17

- Nhánh `feature/codex-current` đã chạy hồi quy trên MySQL 8.4.13 cô lập và Edge headless: 167/167 backend, 4 ca browser gồm 16 kịch bản nghiệp vụ và ca XSS, 34/34 frontend. Maven `verify`, frontend lint và build đều PASS, 0 SKIP. [Báo cáo hồi quy](REGRESSION_TEST_REPORT.md)
- Đã giới hạn đăng nhập sai, cấu hình Secure Cookie cho profile production, nâng Tomcat 11.0.30 và sửa hai test browser lỗi khi chạy chung dữ liệu fixture. [Sửa lỗi](BUG_FIX_REPORT.md) · [Dữ liệu nhạy cảm](SENSITIVE_DATA_TEST_REPORT.md) · [Dependency và cấu hình](DEPENDENCY_SECURITY_TEST_REPORT.md)
- **NO-GO cho production.** Còn kiểm chứng HTTPS/proxy và bảo vệ DB/backup trên staging, quét dependency đầy đủ, quyết định về tín hiệu đăng ký trùng và sign-off nghiệp vụ. [Tổng kết sáu nhóm bảo mật](FINAL_TESTING_SUMMARY.md) · [Backlog Sprint 06](planning/sprints/Sprint_06_Backlog.md)

## Acceptance Testing v1.0 — 2026-12-17

- Xử lý US28: nút xuất có sẵn ở component không được mount, còn màn “Thu phí bắt buộc” thực tế chưa có nút; selector test ban đầu đúng. Đã bổ sung nút gọi API Excel hiện có trên màn thực tế, giữ bộ lọc kỳ/loại phí và phân quyền backend. Build/lint/frontend test 6/6 PASS; hai test MySQL cô lập (browser tải Excel và kiểm tra quyền API) đều PASS, Apache POI xác minh workbook đủ ba dòng và số tiền/trạng thái chính xác. E2E tổng hợp 16/16 PASS; chưa phải sign-off. [Báo cáo Acceptance Testing](ACCEPTANCE_TEST_REPORT.md)

## System/E2E Testing v1.0 — cập nhật 2026-12-17

- Lượt đầy đủ trước đạt 15/15; lượt MySQL/Edge có mục tiêu chạy lại E2E-12–16, thêm xác minh Excel công nợ tải từ UI và đọc bằng Apache POI; tổng bằng chứng hiện có 16/16. [Báo cáo System/E2E](E2E_TEST_REPORT.md)

## Integration Testing v1.0 — 2026-12-16

- Lượt cuối trên `feature/codex-current` có 107 PASS, 0 FAIL, 1 conditional SKIPPED; ca browser có điều kiện chạy riêng sau đó PASS. Frontend đạt 21 ca với `fetch` giả lập. [Báo cáo Integration Testing](INTEGRATION_TEST_REPORT.md)

## Unit Testing v1.0 — 2026-12-16

- S06-T05 đã chạy trên nhánh feature/codex-current. Backend đạt 68/68, frontend đạt 12/12. Kiểm tra kiểu TypeScript đạt. Integration đã hoàn thành theo [báo cáo Integration Testing](INTEGRATION_TEST_REPORT.md). [Báo cáo Unit Testing](UNIT_TEST_REPORT.md)

## Thay tài khoản đại diện đã dừng

- Cho phép cấp tài khoản cư dân thay thế khi tài khoản đại diện cũ đã LOCKED. Chuyển liên kết đại diện hiện tại trong cùng transaction; giữ tài khoản cũ bị khóa và vai trò. Tạo thất bại khôi phục liên kết cũ. Tên đăng nhập và điện thoại vẫn phải duy nhất.

## Cấp tài khoản theo thành viên trong hộ

- Biểu mẫu cư dân phụ thuộc theo thứ tự mã hộ → thành viên. Có trạng thái tải, rỗng, tải lại khi lỗi và bỏ qua kết quả của yêu cầu tải cũ khi đổi hộ.
- API thành viên chỉ dành cho Admin; kiểm tra lại hộ/thành viên đang hoạt động khi tạo và lấy họ tên từ dữ liệu nguồn. Tài khoản Quản lý vẫn nhập họ tên.
- Frontend build và 4 kiểm tra AdminAccountCreationTests trên MySQL riêng đạt, gồm thành viên khác hộ/đã ngừng cư trú, tên lấy từ hồ sơ nguồn và quyền xem danh sách thành viên.


## Admin cấp tài khoản và phân nhóm danh sách

- Quản trị hệ thống có Quản lý tài khoản (hai danh sách Admin & Quản lý / Cư dân, phân trang, mã hộ cho cư dân) và trang Tạo tài khoản riêng.
- Admin chọn MANAGER/RESIDENT, tài khoản mới ACTIVE. Cư dân bắt buộc gắn hộ đang hoạt động chưa có tài khoản đại diện; khóa hộ và tạo tài khoản/cấp quyền/liên kết cùng transaction. Endpoint đăng ký công khai cũ trả 410.
- Frontend production build và 2 kiểm tra render đạt; 6 kiểm tra MySQL riêng đạt (AdminAccountCreationTests, AccountDeactivationTests, RegistrationTests), gồm gửi đồng thời, CSRF, phân quyền, mật khẩu, đăng nhập và dữ liệu liên kết.
- Chưa xác minh trực quan bằng trình duyệt do công cụ Windows bị chặn. Bước tiếp theo: người dùng kiểm tra giao diện và luồng cấp tài khoản trên local.


## Bảng quản lý tài khoản

- Hiển thị 10 tài khoản/trang, có số trang. Vai trò/trạng thái chỉ xem, chỉ thao tác Dừng hoạt động có xác nhận; không tự dừng tài khoản đăng nhập.
- Frontend build đạt; kiểm tra render bảng/phân trang và thoát HTML tên người dùng đạt. Endpoint dừng giữ vai trò/liên kết hộ và thu hồi phiên bằng auth_version.
- AccountDeactivationTests trên MySQL riêng đạt: Admin dừng tài khoản khác, cấm Manager, cấm tự dừng, thu hồi phiên, giữ vai trò và gửi lặp không tăng phiên bản lần nữa.

## Dashboard theo kỳ thu tháng hiện tại

- Dùng báo cáo khoản thu lọc theo kỳ tháng và nhóm loại phí, kết hợp tổng số hộ/cư dân hiện tại. Các lối vào thống kê nội bộ/tiện ích và công nợ trỏ tới trang con tương ứng.
- Frontend build đạt; kiểm tra cộng tiền chính xác, tổng trạng thái hóa đơn, kỳ rỗng và module điều hướng. API dữ liệu local trả 200. Chưa kiểm tra trực quan do công cụ trình duyệt Windows bị chặn.

## Tinh chỉnh sidebar theo mẫu tham khảo

- Giữ nhóm chức năng và quyền, đổi phân cấp màu/chữ cùng biểu tượng điều hướng. Frontend build và kiểm tra module/CSS ở hai cổng local đạt; chưa xác minh trực quan vì công cụ trình duyệt Windows bị chặn.

## Điều hướng theo nhóm

- Bỏ nhãn Không gian làm việc và mục Hồ sơ trên sidebar; tên/ảnh ở góc phải mở hồ sơ. Nhóm nhà xe có danh sách và duyệt đăng ký theo quyền; Admin có nhóm quản trị tài khoản riêng.
- Frontend build đạt, kiểm tra module trên cả cổng 5191 và 5192 phục vụ điều hướng mới. Chưa kiểm tra trực quan do giới hạn công cụ trình duyệt Windows.

## Gộp quản lý nhà xe

- Quản lý nhà xe gồm danh sách phương tiện và duyệt đăng ký (Admin). Liên kết phát hành phí gửi xe mở trang Phí tiện ích kèm hộp phát hành có sẵn.
- Frontend build đạt và kiểm tra module local chứa điều hướng mới; chưa kiểm tra tương tác trực quan trên trình duyệt.

## Đăng ký xe chờ Admin duyệt

- Migration V28 thêm yêu cầu đăng ký gắn với hộ và người gửi, lưu tháng bắt đầu, trạng thái và kết quả xét duyệt. Cư dân gửi từ tháng kế tiếp; Admin có trang riêng. Chỉ xe đã duyệt mới được đưa vào tính phí theo tháng bắt đầu.
- Frontend build đạt. Kiểm thử ParkingRequestTests chạy trên MySQL riêng kiểm tra chờ duyệt chưa tạo xe, quyền Admin, không duyệt lặp, từ chối và tháng bắt đầu tính phí. Chưa kiểm tra tương tác trực quan trên trình duyệt.

## Gộp thống kê đóng góp

- Đóng góp tự nguyện có ba trang con, lịch sử hiển thị trực tiếp và thống kê dùng chế độ nhúng. Bỏ nhóm thống kê khoản thu riêng, giữ chuyển hướng nội bộ cũ vào thống kê mới.
- Frontend build đạt; API danh mục đợt, lịch sử VOLUNTARY và thống kê tự nguyện local trả 200; kiểm tra module local có nội dung mới. Chưa xác minh trực quan trên trình duyệt.

## Đồng bộ Phí tiện ích với Phí nội bộ

- Hai nhóm phí dùng chung bố cục ba trang con và thống kê theo category. Tiện ích có bộ lọc tháng/dịch vụ trong danh sách khoản thu; giữ phân bổ tiền từng hộ và phát hành gửi xe.
- Frontend build đạt; API công nợ còn hạn/trễ hạn, lịch sử UTILITY, thống kê và khoản thu tiện ích local trả 200. Chưa thử lại phát hành/điều chỉnh/thanh toán và chưa xác minh trực quan trên trình duyệt.

## Thống kê phí nội bộ

- Phí nội bộ có ba trang con Công nợ và thu phí, Lịch sử giao dịch, Thống kê. Mục Thu phí bắt buộc trên sidebar được bỏ; liên kết từ Tổng quan tiếp tục mở thống kê trong Phí nội bộ.
- Frontend build đạt, API thống kê và lọc nhóm phí local được kiểm tra; Vite phục vụ module mới. Chưa kiểm tra trực quan trên trình duyệt do giới hạn công cụ Windows.

## Tinh chỉnh bố cục phí nội bộ

- Giảm thẻ trang trí, dùng thanh chuyển trang có gạch chân, thống nhất khoảng cách nội dung và nhãn hóa đơn. Frontend build và kiểm tra module/CSS local đạt; chưa xác minh trực quan do công cụ trình duyệt Windows bị chặn.

## Trang con phí nội bộ

- Phí nội bộ có Công nợ và thu phí cùng Lịch sử giao dịch; lịch sử dùng chế độ nội dung trang của WorkspaceDialog. Frontend build đạt và xác minh Vite phục vụ module mới; chưa kiểm tra tương tác trực quan trên trình duyệt.

## CCCD khi đổi chủ hộ

- Biểu mẫu yêu cầu CCCD nếu thành viên được chọn chưa khai báo. Backend kiểm tra 12 chữ số, trùng CCCD và lưu cùng transaction đổi chủ hộ; chỉ trả cờ đã khai báo trong DTO nhân khẩu.
- Frontend build đạt; 3 kiểm thử tích hợp HeadIdentityTests trên MySQL cô lập đạt, bao gồm từ chối thiếu/sai/trùng, lưu đồng thời và gửi lặp, dùng lại CCCD đã có. Chưa kiểm tra trực quan trên trình duyệt.

## Lịch sử căn hộ theo tháng trên local

- Gộp danh sách và lịch sử thành hai trang con trong Căn hộ; bỏ mục lịch sử riêng trên sidebar. Frontend build đạt và kiểm tra mã thực tế Vite phục vụ có đủ hai trang con. Chưa kiểm tra trực quan do giới hạn công cụ trình duyệt Windows.
- Đã xử lý Vite giữ module cũ trên Windows, khởi động lại cổng 5191 và kiểm tra module thực tế có API lịch sử cùng nhánh render trang. API trả mảng hợp lệ cho 4 căn có lịch sử và 1 căn rỗng; frontend build đạt. Chưa kiểm tra trực quan vì công cụ trình duyệt Windows bị chặn trong phiên này.
- Thêm bảng lượt cư trú và trang tra cứu theo căn. Tháng bắt đầu được tính, tháng kết thúc không tính; khoản thu dự kiến chọn hộ theo kỳ cư trú. Diện tích với các lượt cũ chuyển từ diện tích hiện tại, cần đối chiếu nếu diện tích đã thay đổi trước khi nâng cấp.

## Đổi chủ hộ trong quản lý hộ

- Đã bổ sung thao tác đổi chủ hộ và khai báo quan hệ của các thành viên với chủ hộ mới, sử dụng API biến động hiện có. Frontend build thành công; chưa kiểm tra thao tác trên trình duyệt.

## Quản lý trạng thái căn hộ trên V2 local

- Đã bổ sung ba trạng thái hiển thị và thống kê toàn chung cư. Bộ lọc căn hộ mở trong hộp thoại tìm kiếm; căn trống có thể cập nhật thông tin và căn đang sử dụng có thể xem hộ gia đình.
- Migration V26 chuyển trạng thái ngừng sử dụng cũ sang bảo trì. Đã kiểm tra 9 ca API/persistence căn hộ trên MySQL cô lập, frontend build thành công; bản local có 5 căn với thống kê 1 trống, 4 sử dụng. Cần kiểm tra hồi quy toàn bộ luồng hộ gia đình trước khi tích hợp vào nhánh chính.

## V2 local tự chạy bằng Docker

- Frontend và backend chạy trong Compose `bluemoon-v2`, dùng mạng `bluemoon-resident-network` để kết nối database cư dân hiện có.
- Ba container được cấu hình `restart: always`. Giao diện tại http://127.0.0.1:15175/. Dữ liệu giữ trong volume `bluemoon-resident-data`.
- Hướng dẫn mở và cập nhật tại [Preview local](Local_Resident_Preview.md).

## Cài đặt local dùng thử

- Bổ sung hướng dẫn chạy local, database demo riêng và profile tùy chọn tạo hai tài khoản khi bảng users trống. Kiểm tra build backend, cấu hình Compose và khởi động profile demo trên MySQL 8.4 tạm với cổng riêng. Flyway chạy thành công, cả Admin và Quản lý đăng nhập được, khởi động lại giữ đúng hai tài khoản. Chưa kiểm thử toàn bộ hướng dẫn bằng script và giao diện frontend.


## Điều hướng thống kê khoản thu — 2026-12-12

- Nhóm Thống kê khoản thu có hai trang con cho phí bắt buộc và đóng góp tự nguyện. Trang đóng góp giữ bộ lọc đợt, hộ, biểu đồ và xuất Excel; nút xóa bộ lọc giữ phạm vi tự nguyện. Trang phí bắt buộc làm nổi bật nút chuyển kỳ và loại phí có thể chọn.

## Biểu đồ thu phí theo năm — 2026-12-12

- Thống kê phí bắt buộc theo năm trình bày số phải thu và đã thu của các khoản thuộc từng tháng. Số đã thu là giá trị hiện tại của khoản thu, theo kỳ thu. Biểu đồ trạng thái hộ theo loại phí tiếp tục dùng ở chế độ tháng.

## Biểu đồ trạng thái theo loại phí — 2026-12-12

- Trang thống kê phí bắt buộc chọn loại phí riêng cho biểu đồ. Mỗi hộ được phân nhóm theo tổng các khoản thuộc loại phí và kỳ được chọn; chỉ số tổng quan và bảng vẫn gồm toàn bộ loại phí trong kỳ. Có thể chọn loại phí từ bảng và mở danh sách hộ theo trạng thái.
- Kiểm tra lint và build frontend. Chưa kiểm tra tương tác trên trình duyệt vì phiên trình duyệt local không khả dụng trong chat.

## Gộp thống kê khoản thu — 2026-12-12

- Trang Thống kê khoản thu tập trung theo dõi tiền thu và công nợ. Bộ lọc tự áp dụng theo tính chất, loại phí/kỳ thu hoặc đợt đóng góp, và hộ gia đình. Khi chọn hộ, tổng hợp và bảng chi tiết đổi theo hộ; giao dịch mở từ từng dòng. Bảng bắt buộc phân trang, xếp khoản còn thiếu cao nhất lên trước và có lựa chọn chỉ hiện khoản còn thiếu.
- Khoảng ngày lọc phần tiền thực nhận theo ngày ghi nhận tại Việt Nam. Chỉ số và bảng chi tiết phản ánh toàn bộ phát sinh của các khoản đã chọn. Excel công nợ và Excel đóng góp dùng bộ lọc chung, bao gồm hộ gia đình. Đóng góp tự nguyện chỉ hiển thị tiền đã nhận.
- Kiểm tra chọn lọc đạt 4/12 ca tích hợp báo cáo trên MySQL cô lập, gồm đối chiếu tổng tiền, thời điểm ghi nhận, xuất Excel theo hộ và luồng trình duyệt ở chiều rộng 320 px. Lint và build frontend đạt. Chưa chạy kiểm thử hồi quy toàn hệ thống.

## Số khoản chưa hoàn thành và bảng công nợ gọn — 2026-12-12

- Theo phản hồi mới, ẩn nhãn Khoản chưa hoàn thành ở bảng trễ hạn; vẫn giữ tổng số khoản trễ và chỉ số ở bảng còn hạn. Không chạy test theo yêu cầu.

- Tiếp tục Issue #33: thêm chỉ số Khoản chưa hoàn thành cho từng danh sách công nợ, gồm khoản chưa thanh toán hoặc thanh toán một phần còn thiếu tiền. API trả incompleteCount bằng tổng hợp cùng điều kiện lọc/scope với tổng số khoản, trước LIMIT/OFFSET; không đếm riêng các dòng của trang hiện tại, không tính khoản tự nguyện hay khoản đã đủ.
- UI yêu cầu 5 khoản/trang cho bảng còn hạn và trễ hạn, giữ phân trang độc lập và thứ tự thanh toán hiện có; hiển thị khoảng dòng/tổng số khoản và số trang. Không thay schema hay luồng ghi tiền.
- Kiểm tra tối thiểu: lint/build frontend đạt; một test MySQL cô lập mở rộng từ receivablesUseDeadlinesAndSortBeforePagination đạt, gồm số đếm qua các trang, trạng thái/kết quả rỗng, thanh toán đủ/hủy, thứ tự và hạn đóng. Browser xác nhận 9 khoản chia 5/4 dòng và Trang 1/2 → 2/2 trước khi restart backend. Chưa kiểm tra lại chỉ số bằng trình duyệt sau restart; số liệu đã xác minh qua API trong test. Không chạy regression toàn hệ thống hoặc ghi thử vào dữ liệu thật. Backend local được khởi động lại, cần đăng nhập lại; chưa commit/push.

## Đóng góp tự nguyện bắt đầu ngay — 2026-12-12

- Bổ sung theo annotation: đổi nút thành Ghi nhận đóng góp mới. Lịch sử lọc kết hợp đợt đóng góp và hộ gia đình, có Xóa bộ lọc; đổi điều kiện đặt lại trang đầu. Gửi feeId/householdId đến API lịch sử hiện có, lọc trước phân trang; danh sách hộ lấy từ lịch sử nguồn VOLUNTARY, gồm cả hộ không còn ACTIVE đã có giao dịch. Không sửa backend.
- Kiểm tra tối thiểu lượt bộ lọc: lint/build đạt; browser xác nhận lọc kết hợp đợt 27 và hộ 1 trả H0001, xóa bộ lọc bỏ cả hai điều kiện. Chỉ đọc dữ liệu, không tạo giao dịch và không chạy regression backend.

- Phản hồi bố cục tiếp theo: danh sách đợt đang diễn ra và tổng tiền nằm trên trang chính; nút Ghi nhận đóng góp ở mỗi đợt mở popup gắn đúng đợt đã chọn, chỉ nhập hộ/số tiền. Nút Tạo đợt chuyển sang xanh chính; lịch sử vẫn mở popup, tải lại là icon. Chỉ sửa UI; không chạy test/lint/build hoặc browser theo yêu cầu lượt này.

- Tiếp tục Issue #33: phần chính là biểu mẫu Ghi nhận đóng góp; đợt đang diễn ra/tổng đã nhận và lịch sử theo đợt chuyển vào popup, bỏ tab Nháp và sắp diễn ra. Nút tải lại thu thành icon có nhãn truy cập. Tái sử dụng mẫu nút và WorkspaceDialog của trang Phí bắt buộc.
- Tạo đợt chỉ nhập tên, ngày kết thúc và mô tả tùy chọn. Backend tự lấy ngày bắt đầu hôm nay theo Asia/Ho_Chi_Minh; hạn phải sau hôm nay (từ ngày mai), không nhận startsOn từ client. Tạo kỳ và khoản đã phát hành trong cùng transaction; không có bước lưu nháp/phát hành riêng cho đợt mới, không tạo nghĩa vụ bắt buộc. Dữ liệu cũ vẫn giữ nguyên, không có migration.
- Kiểm tra: 2 test MySQL cô lập đạt, bao gồm tạo/phát hành ngay, ngày sai không tạo kỳ, quyền/CSRF, ghi nhận được ngay, không công nợ; lịch sử/tổng tiền/thời hạn/replay sau hết hạn vẫn đúng. Frontend lint/build đạt. Browser local đã xem desktop/375px, biểu mẫu không còn ngày bắt đầu, min ngày kết thúc, lỗi trống, popup lịch sử lọc theo đợt và Escape; không tạo/gửi tiền vào dữ liệu thật. Script browser đã cập nhật nhưng chưa chạy trọn bộ. Không chạy regression toàn hệ thống.
- Backend local đã khởi động lại để nhận hợp đồng mới; cần đăng nhập lại. Chưa commit/push.

## Tinh chỉnh nhãn trang Phí bắt buộc — 2026-12-12

- Tiếp tục Issue #33 trên cùng nhánh: thứ tự nút Đợt thu còn hạn → Các phí bắt buộc → Lịch sử giao dịch. Bỏ phần tiêu đề/mô tả công nợ lặp; đầu bảng dùng Công nợ và ghi nhận với mô tả theo dõi tiền từng hộ, đưa tìm kiếm vào đầu bảng để nội dung dồn lên.
- Chỉ sửa nhãn/bố cục frontend; không chạy test, lint/build hoặc kiểm tra trình duyệt theo yêu cầu lượt này. Chưa commit/push.

## Tổ chức lại quản lý khoản thu — 2026-12-11

- Phản hồi UI tiếp theo Issue #33: trang Phí bắt buộc luôn hiển thị công nợ/ghi nhận; bỏ tab, đưa Đợt thu còn hạn và Lịch sử giao dịch thành nút mở popup. Nhóm nút tra cứu có icon/mô tả ngắn, Tạo khoản thu nổi bật ở tiêu đề; tìm kiếm sát danh sách, số còn thiếu và trạng thái trễ hạn được nhấn rõ.
- Popup đợt thu chỉ lấy khoản bắt buộc đã phát hành, hạn đóng >= hôm nay theo Việt Nam; không có Tất cả/Bản nháp/Tìm kiếm. Theo xác nhận của chủ dự án, tạo mới chuyển thẳng sang xem trước và phát hành, không cần nơi xem lại nháp; đóng/hủy trước phát hành vẫn bảo toàn bản ghi đã tạo, chưa phát sinh công nợ.
- Lịch sử có bộ lọc ngay trong popup, giữ bộ lọc/phân trang khi xem chi tiết; biên nhận và điều chỉnh/hủy là các bước trong cùng dialog, có quay lại, Escape từng bước và trả focus khi đóng. Không đổi API/backend.
- Kiểm tra lượt UI này: lint/build frontend đạt; browser local xác minh công nợ mặc định, popup chỉ còn hạn, lọc lịch sử theo hộ, chi tiết/biên nhận/điều chỉnh rồi quay lại, Escape liên tiếp giữ đúng một dialog, desktop/375px không tràn trang. Tạo một loại phí/khoản nháp thử riêng, xem trước và Hủy phát hành thành công; xác minh chưa tạo nghĩa vụ/giao dịch và đã dọn bản ghi thử. Không phát hành/ghi tiền/điều chỉnh vào dữ liệu hộ thật. Script browser đã cập nhật nhưng chưa chạy lại trọn bộ; không chạy regression backend vì chỉ đổi UI.

- Thực hiện trên `codex/collection-management`, theo [Issue #33](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/33), Project #2 In Progress. Chưa commit/push hoặc triển khai production.
- Menu Quản lý khoản thu có hai trang con Phí bắt buộc / Đóng góp tự nguyện; mở bằng hover, focus hoặc bấm, giữ mở khi trang con đang được chọn. Phí bắt buộc giữ công nợ, ghi nhận, lịch sử, điều chỉnh/hủy và biên nhận; bổ sung quản lý loại phí, tạo khoản theo tháng, đợt còn hạn/nháp/tất cả, xem trước/phát hành và thông báo.
- Đóng góp có tạo/phát hành, khu vực nháp/sắp diễn ra, tổng tiền từng đợt đang diễn ra và lịch sử phân trang/lọc theo đợt; chỉ xem và ghi nhận mới trên trang này. Backend yêu cầu đủ ngày và chặn ghi nhận ngoài khoảng bắt đầu–kết thúc theo giờ Việt Nam; giữ replay cùng key đã thành công, giữ lịch sử và thống kê cũ. Không đổi schema, không phát sinh công nợ tự nguyện.
- Kiểm tra trọng yếu: 4 test MySQL cô lập đạt (thời hạn/tổng/lịch sử/replay/quyền, công nợ theo hạn và thứ tự, thanh toán/điều chỉnh bắt buộc, hai request đóng góp đồng thời cùng key chỉ tạo một giao dịch); lint/build frontend đạt. Browser local xác nhận menu, hai trang, biểu mẫu đúng loại, lỗi nhập trống, Escape, công nợ và bố cục desktop/375px. Chỉ xem/hủy biểu mẫu trên dữ liệu thật; không ghi giao dịch thử. Tài khoản thử đã xóa. Script browser khoản thu đã sửa theo điều hướng mới nhưng chưa chạy lại toàn bộ; không chạy regression toàn hệ thống theo yêu cầu giới hạn test.
- Backend local đã khởi động lại bản mới; frontend chạy tại `http://127.0.0.1:5173/`. Cần đăng nhập lại. Bước tiếp: review và nghiệm thu với dữ liệu riêng.

## UI chi tiết hộ và nhân khẩu — 2026-12-11

- Tinh chỉnh nút tra cứu: chuyển cạnh Thêm hộ ở đầu trang, thêm SVG kính lúp và kiểu nút xanh nhạt; nhóm nút co giãn trên màn hình nhỏ. Chỉ kiểm tra build frontend cho chỉnh sửa này.

- Bổ sung theo yêu cầu: Tra cứu hộ gia đình và Thêm hộ gia đình mở bằng ActionDialog giữa màn hình, giữ nguyên các trường và API; tra cứu thành công áp dụng điều kiện rồi đóng popup. Không chạy test/lint/build cho bổ sung này theo yêu cầu chỉ chuyển giao diện.

- Cập nhật tiếp theo Issue #32: Quản lý mở một `HouseholdWorkspace` ở giữa màn hình, header mã hộ/căn hộ cố định; thêm/sửa/ngưng hộ và nhân khẩu nháp chuyển màn hình trong cùng dialog. Có quay lại và Escape về danh sách, đóng trả focus về Quản lý; chặn đóng/quay lại khi đang gửi. Giữ component danh sách khi tải lại để bảo toàn bộ lọc/phân trang.
- Kiểm tra bổ sung: lint/build và 4 test frontend hộ đạt; kiểm tra trình duyệt một dialog mở, chuyển thêm/sửa, lỗi nhập trống, quay lại giữ bộ lọc ACTIVE, Hủy ngưng hộ và đóng trả focus; đã xem desktop và 375px. Không thực hiện thay đổi trên hộ thật; không chạy regression backend.


- Theo [Issue #32](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/32), trên nhánh `codex/fees-deadline-views` cùng các sửa đổi khoản thu đang có; chưa commit/push.
- Theo phản hồi mới nhất, ngưng hộ thu gọn còn một nút cuối chi tiết, bỏ khung/mô tả và tiêu đề Quản lý nhân khẩu; hiển thị Tổng nhân khẩu: số lượng. Thay native confirm bằng dialog Xác nhận/Hủy; Hủy không gửi yêu cầu hoặc báo thành công. Giữ lý do, request key/version và lịch sử cư trú của API cũ. Tổng nhân khẩu nổi bật, thẻ thông tin có nút Sửa thông tin, popup thêm/sửa cho hộ hoạt động và thêm nhân khẩu ban đầu cho hộ nháp. Thông báo thành công được giữ tại trang sau khi tải lại chi tiết.
- Kiểm tra cơ bản: 4 kiểm thử `frontend/tests/households.test.mjs` đạt; lint/build đạt. Đã kiểm tra popup ngưng hộ/Hủy không báo thành công, mở sửa/thêm, lỗi biểu mẫu trống, Escape/trả focus; xem giao diện desktop và 375px. Không gửi thay đổi vào dữ liệu hộ thật; chưa chạy luồng xác nhận ngưng hộ end-to-end hoặc regression backend vì thay đổi chỉ frontend và theo yêu cầu giới hạn test.
- Bước tiếp: người phụ trách review và thử với dữ liệu nghiệm thu riêng trước tích hợp.


## Khoản thu còn hạn và công nợ trễ hạn — 2026-12-11

- Theo phản hồi mới: bỏ khung mô tả phạm vi ở đầu trang; vẫn giữ tiêu đề Thu phí bắt buộc và công nợ cùng phạm vi truy vấn hiện có. Nội dung bên dưới tự dồn lên theo layout.

- Thực hiện trên `codex/fees-deadline-views`, theo [Issue #31](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/31), đã thêm vào Project #2 và chuyển In Progress. Chưa commit/push; cần review trước khi tích hợp.
- Danh sách chính lấy mọi nghĩa vụ bắt buộc đã phát hành với hạn đóng >= ngày Việt Nam hiện tại; không lọc kỳ tháng. Sắp xếp chưa nộp → nộp một phần → đủ trước phân trang. Bảng riêng lấy khoản còn nợ đã qua hạn, nhãn Trễ hạn đỏ; ghi nhận/điều chỉnh/hủy tải lại cả hai bảng. Lịch sử trên trang này chỉ lấy giao dịch bắt buộc.
- Bộ lọc danh sách và lịch sử chuyển vào modal. Trang Khoản thu mặc định Còn thời hạn, vẫn có Tất cả để truy cập nháp/lịch sử/đợt thiếu ngày. Chuẩn hóa ngày trả API sang ISO; không đổi schema hoặc transaction tài chính.
- Kiểm tra cơ bản: frontend lint/build đạt; một test MySQL cô lập (`ReportingIntegrationTests#receivablesUseDeadlinesAndSortBeforePagination`) đạt, bao gồm hôm nay/hôm qua/ngày mai, kỳ cũ, sắp xếp trước phân trang, loại khoản đã đủ khỏi trễ hạn, lịch sử bắt buộc, tham số lỗi và 401.
- Đã kiểm tra nhanh trên trình duyệt local: hai danh sách tải được, lọc chưa nộp trả đúng 3 dòng, Còn thời hạn/Tất cả hiển thị 3/5 khoản; modal ở 754px và 375px, Escape đóng và trả focus. Đã xóa tài khoản thử, không ghi giao dịch thử vào database phát triển. Backend local đã khởi động lại bản mới; người dùng cần đăng nhập lại. Không chạy regression toàn bộ theo yêu cầu.


## Tích hợp Sprint 03 cập nhật + Sprint 04–05 — 2026-12-11

- Merge `feature/sprint-05` vào `sprint03`, giữ ba commit cập nhật Sprint 03: UI modal, tạo loại phí do backend sinh mã và tạo đợt tự nguyện trực tiếp. Giữ các module thanh toán/công nợ, thống kê/Dashboard và Excel từ Sprint 04–05; phát hành đóng góp dùng dialog ứng dụng.
- Giữ nguyên V16 phân loại tự nguyện của Sprint 03; migration thanh toán/điều chỉnh/nguồn tự nguyện đổi số thành V17/V18/V19, nội dung SQL giữ nguyên. Xem README và quyết định tích hợp; database Sprint 04/05 cũ cần database mới. Chưa xóa hoặc nâng cấp database phát triển hiện có.
- Kiểm thử frontend: lint, build và 23/23 test đạt. MySQL 8.4 cô lập: API khoản thu và thanh toán, đóng góp theo hợp đồng tạo mới, idempotency, điều chỉnh/hủy, tổng hợp và Excel, nâng cấp V15→V16→V19 giữ đợt cũ/mới, V18→V19 giữ payment, và nâng cấp schema cư dân đạt. Browser thống kê/Dashboard/ghi nhận đóng góp/xuất Excel đã đạt.
- Tổng cộng 14 kiểm thử backend liên quan đạt trên MySQL qua các lượt chạy tập trung. Browser Khoản thu đã đạt cả luồng phát hành đóng góp; đã xem ảnh dialog tại 375 px và 1440 px, kiểm tra focus ban đầu tại Hủy và không tràn ngang.
- H2 không chạy được các migration thanh toán do không hỗ trợ cú pháp MySQL `DROP CHECK`; dùng runner MySQL. Chưa chạy regression backend toàn bộ, chưa triển khai production.
- Tiếp theo: review tích hợp và kiểm thử nghiệm thu toàn bộ sprint. Đã đọc GitHub Issues và Project #2; lượt này không cập nhật phân công hoặc trạng thái Project. Các mục bên dưới ghi lại trạng thái lịch sử của từng nhánh trước tích hợp.


## Rà soát nhỏ UI Khoản thu — 2026-12-11

- Áp dụng hai skill UI/UX: chuẩn hóa typography/spacing cục bộ và thay native prompt/confirm bằng dialog giữa màn hình cho sửa tên, đơn giá, xóa và phát hành. Không thay API/backend.
- Frontend lint/build và 23 kiểm thử đạt. Kiểm tra bằng trình duyệt với dữ liệu giả lập: sửa/lưu tên, xác nhận xóa có focus tại Hủy, Escape, dialog đơn giá và trả focus khi đóng; đã xem modal ở viewport nhỏ. Chưa chạy lại browser integration với backend thật; script `frontend/tests/fee-browser.mjs` đã cập nhật thao tác theo dialog mới.
- Phạm vi chỉ trang Khoản thu; chưa rà soát toàn frontend. Khu vực xem trước theo hộ và bản thông báo in vẫn hiện trong trang. Chưa chuẩn hóa tải font toàn ứng dụng. Thay đổi trên nhánh `sprint03`, cần review và kiểm thử tích hợp trước khi nghiệm thu; chưa triển khai production.

## Skill UI/UX — 2026-12-11

- Đã tích hợp `.agents/skills/ui-ux-pro-max` và `.agents/skills/bluemoon-ui-consistency`, liên kết từ AGENTS.md. Hai manifest qua validator; script tra cứu UX chạy được với tình huống modal/focus.
- Đây là thiết lập hướng dẫn agent, chưa chuẩn hóa giao diện hiện hữu. Bước tiếp theo: áp dụng vào màn hình được yêu cầu, kiểm tra trực quan và bàn phím.

## Điều chỉnh trang Khoản thu — 2026-12-10

- Biểu mẫu chọn hình thức trước; đợt tự nguyện nhập tên, thời gian và mô tả, không tạo công nợ. Kiểm thử frontend build/lint, API và browser H2 đạt; backend local cần khởi động lại để nhận hợp đồng mới.

- Danh sách phí bắt buộc mở từ nút riêng; thao tác thêm loại phí nằm trong danh sách, để khoản thu đã tạo là nội dung chính.

- Đã chuyển biểu mẫu tạo vào hộp thoại, mã loại phí mới do backend sinh; đợt tự nguyện được tạo trực tiếp tại khoản thu. V16 giữ các loại và khoản cũ, bổ sung phân loại nội bộ cho đợt mới.
- Kiểm thử frontend 23/23, lint/build đạt; kiểm thử API, browser Edge headless và nâng cấp V15→V16 trên H2 đạt. Nâng cấp V15→V16 có dữ liệu tự nguyện cũ trên MySQL 8.4 cô lập đạt. Chưa chạy toàn bộ regression backend.
- Hợp đồng API đã thay đổi: xem [API Sprint 03](api/Sprint_03_Fee_API.md). Backend local đã khởi động lại với profile `apartments`, Flyway áp dụng V16 thành công trên database phát triển `bluemoon-dev-mysql`; chưa triển khai production, cần review.
## Sprint 05 — Xác minh local, 2026-12-11

- S05-T01–T18 đã triển khai và **VERIFIED LOCAL**; phần đóng góp tự nguyện T08/T16 đã có nguồn giao dịch thực, thống kê/lịch sử theo hộ và Excel, không tạo công nợ. Các mục Phase bên dưới giữ trạng thái lịch sử.
- V18 mở rộng nguồn trong sổ payment chung; phát hành đợt tự nguyện, ghi nhận/điều chỉnh/hủy dùng phiên/quyền/audit hiện có. Sửa lỗi SQL ghép điều kiện, ngày UTC+7, lặp nhân khẩu, tìm kiếm literal và precision/CellStyle Excel.
- MySQL 8.4 cô lập **10/10 PASS** gồm integration, Edge headless và nâng cấp V17→V18; frontend **23/23 PASS**, lint/build PASS. H2 không qua migration V17 sẵn có; không sửa lịch sử migration. Bằng chứng/phạm vi tại [báo cáo nghiệm thu local](planning/sprints/Sprint_05_Acceptance_Report.md).
- Đã sao lưu database local và khởi động lại backend với schema V18; 8 API thống kê/Excel qua frontend trả HTTP 200 bằng phiên Admin thật. Frontend tiếp tục tại `http://localhost:5173`.
- **Không commit/push/merge theo yêu cầu.** Chưa review độc lập hoặc xác minh/cập nhật GitHub Issue/Project; tiếp theo là review diff và quy trình GitHub khi người dùng cho phép. Không coi kiểm thử local là GitHub Done hoặc phát hành v1.0.

## Sprint 05 — Phase 05, 2026-12-10

- S05-T15–T17: **IMPLEMENTED — NOT TESTED**. Đã bổ sung cơ chế xuất `.xlsx` bằng Apache POI, API công nợ/đóng góp/nhân khẩu và nút xuất tại ba trang thống kê phù hợp.
- Báo cáo công nợ dùng bộ lọc và nguồn số liệu cùng trang thống kê; báo cáo nhân khẩu không xuất CCCD/giấy tờ và có sheet nhân khẩu/biến động theo quyền/backend. Đóng góp tự nguyện không có nguồn giao dịch theo hộ nên file ghi rõ dữ liệu chưa theo dõi thay vì tạo số giả.
- Backend compile, frontend lint/build đạt. Không viết/chạy test; chưa xác minh file Excel, HTTP download, MySQL, quyền runtime hoặc trình duyệt. S05-T18 PENDING. Xem [báo cáo Phase 05](planning/sprints/Sprint_05_Phase_05_Report.md) và [API xuất Excel](api/Sprint_05_Excel_Export_API.md).

## Sprint 05 — Phase 04, 2026-12-10

- S05-T01–T03: **IMPLEMENTED — NOT TESTED**. Tích hợp Dashboard vào điều hướng hiện có; API `/api/statistics/dashboard` tổng hợp các service khoản thu bắt buộc, xu hướng thời gian và dân cư.
- KPI gồm hộ/cư dân hiện tại, tổng phải thu bắt buộc, đã thu hợp lệ và còn thiếu. Biểu đồ gồm tình hình thanh toán, xu hướng phải thu/đã thu, phân bố giới tính/độ tuổi; kèm chỉ số tạm trú/tạm vắng và biến động.
- Tài chính dùng cùng phạm vi với `GET /api/statistics/fees?mandatory=true`; không tính khoản tự nguyện. Bộ lọc ngày áp dụng cho xu hướng và biến động; ảnh chụp dân cư vẫn hiện tại. API không trả PII.
- Không thêm migration/dependency, không sửa nghiệp vụ Sprint 01–04. Không viết/chạy test; chưa kiểm tra runtime/API với DB hoặc giao diện trình duyệt. Đóng góp tự nguyện vẫn chưa có nguồn giao dịch theo hộ. Xem [báo cáo Phase 04](planning/sprints/Sprint_05_Phase_04_Report.md) và [API Dashboard](api/Sprint_05_Dashboard_API.md).

## Sprint 05 — Phase 03, 2026-12-10

- S05-T12–T14: **IMPLEMENTED — NOT TESTED**. Thêm API `/api/statistics/residents` và trang thống kê dân cư: hộ/cư dân hiện tại, giới tính, nhóm tuổi, tạm trú/tạm vắng và biến động theo loại/khoảng ngày.
- Số cư dân đếm distinct từ các hộ ACTIVE; trạng thái tạm trú/tạm vắng theo ngày nghiệp vụ `Asia/Ho_Chi_Minh`; filter ngày chỉ áp dụng lịch sử `effective_on`. Dữ liệu API/UI là số tổng hợp, không chứa PII.
- Nhóm tuổi mặc định `0-17`, `18-59`, `60+`, cấu hình qua `bluemoon.statistics.resident.age-bands`; quyết định tại [DECISIONS.md](DECISIONS.md), API contract tại [API thống kê dân cư](api/Sprint_05_Resident_Statistics_API.md).
- Không sửa nghiệp vụ, API hoặc schema quản lý cư dân Sprint 02; không migration/dependency. Không viết/chạy test theo yêu cầu; chưa xác minh MySQL, phiên HTTP hoặc browser. Không tìm thấy Issue task phù hợp; Project riêng tư chưa xác minh/cập nhật. [Báo cáo Phase 03](planning/sprints/Sprint_05_Phase_03_Report.md).

## Sprint 05 — Phase 02, 2026-12-10

- S05-T07–T11: **IMPLEMENTED — NOT TESTED**. API thống kê theo hộ/khoản thu, lịch sử giao dịch nghĩa vụ bắt buộc; API theo thời gian tách ngày phát sinh nghĩa vụ và ngày ghi nhận thanh toán. Giao diện có bộ lọc hộ/khoản thu, ngày/tháng/năm/khoảng tùy chọn, biểu đồ và bảng số liệu.
- T08 còn giới hạn nguồn dữ liệu: đóng góp tự nguyện không liên kết được với hộ hoặc giao dịch từ schema Sprint 03/04; API/UI ghi rõ `NOT_TRACKED`, không suy diễn và không tạo công nợ. Không thay đổi nghiệp vụ hộ, khoản thu, thanh toán hoặc công nợ; không thêm migration/dependency.
- Không viết/chạy test theo yêu cầu. Chưa xác minh MySQL, API phiên thật hoặc giao diện trình duyệt. Tìm Issue S05-T07/T10 không thấy kết quả phù hợp; GitHub Project riêng tư chưa xác minh/cập nhật. [Báo cáo Phase 02](planning/sprints/Sprint_05_Phase_02_Report.md), [API mới](api/Sprint_05_Household_Time_Statistics_API.md).

## Sprint 05 — Phase 01, 2026-12-10

- S05-T04/T05/T06: **IMPLEMENTED — NOT TESTED**. Bổ sung `GET /api/statistics/fees` và `/options`, báo cáo theo từng khoản thu/kỳ/loại động; giao diện có KPI, bảng và bộ lọc, dùng API thật. Quyền backend chỉ `ADMIN`/`MANAGER`.
- Tổng hợp tại database từ các khoản đã phát hành: `household_fees`, `payments` hợp lệ (không gồm `CANCELLED`, dùng số tiền hiệu lực `amount`), số liệu tiền qua `BigDecimal`/`DECIMAL`; khoản tự nguyện không tạo công nợ. Không thay đổi business logic Sprint 03/04, migration hoặc dependency.
- **Blocker:** `payments` chỉ liên kết với `household_fees`, trong khi khoản tự nguyện không tạo nghĩa vụ này. Không thể xác định số tiền/hộ đã đóng góp; API đánh dấu `NOT_TRACKED`, các chỉ số tiền/số hộ trả `null`; KPI chỉ cộng khoản bắt buộc. Cần thống nhất nguồn dữ liệu riêng trước khi thống kê đóng góp.
- Тест бичээгүй/ажиллуулаагүй. HTTP, DB, browser баталгаажуулалт хийгдээгүй. Issue тохирох үр дүн олдоогүй; GitHub Project хувийн учир шалгаж шинэчлээгүй. Хүргэлт ба файлын жагсаалт: [Phase 01 тайлан](planning/sprints/Sprint_05_Phase_01_Report.md), API contract: [Sprint 05 API](api/Sprint_05_Fee_Statistics_API.md).

## Khởi động local — 2026-12-10

- Đã khởi động MySQL Compose tại `127.0.0.1:3306`, backend profile `apartments` tại `http://localhost:8080` và Vite tại `http://localhost:5173` bằng cấu hình `.env` hiện có. Container/database riêng ở cổng 13317 và `.env.bluemoon-dev` ghi trong mục lịch sử không còn hiện diện tại lần kiểm tra này.
- Flyway nâng schema hiện có từ V9 lên V17 thành công, sau đó validate đủ 17 migration; Hibernate validate và backend khởi động thành công. Sửa `PaymentService` dùng ObjectMapper/exception của Jackson 3 để khớp bean runtime.
- Kiểm tra HTTP: frontend, CSRF trực tiếp/qua Vite và Swagger đều trả 200; API danh sách phải thu chưa đăng nhập trả 401 qua Vite. Log local ở `backend-local.log`, `frontend-local.log` và các file `*-local-error.log` (Git bỏ qua).
- Chỉ xác minh khởi động/kết nối và từ chối truy cập chưa đăng nhập; chưa chạy bộ kiểm thử nghiệp vụ Sprint 04 hoặc thao tác thanh toán. Tiếp theo vẫn là kiểm thử và review Sprint 04; chưa xác minh/cập nhật GitHub Issue/Project trong lượt khởi động này.

## Sprint 04 — Phase 05, 2026-12-10 — Bàn giao giai đoạn lập trình

- S04-T18/T19: IMPLEMENTED — NOT TESTED. Mẫu biên nhận thanh toán xem trước/in từ dữ liệu thực trong chi tiết lịch sử; in chỉ nội dung biên nhận. Giao dịch ACTIVE/ADJUSTED thể hiện đúng số tiền hiệu lực; giao dịch CANCELLED được gắn cảnh báo và không thể in như biên nhận hợp lệ.
- Hoàn tất tích hợp tĩnh luồng thu phí/công nợ, lịch sử, điều chỉnh/hủy và biên nhận; phân quyền backend cho ADMIN/MANAGER và điều hướng frontend theo vai trò sẵn có. Không thêm migration/API riêng cho biên nhận.
- Trạng thái toàn sprint: 18 task IMPLEMENTED — NOT TESTED; S04-T05 PARTIAL — IMPLEMENTED — NOT TESTED cho khoản bắt buộc, còn thiếu nguồn dữ liệu đóng góp tự nguyện; S04-T20 PENDING để kiểm thử sau khi người phụ trách nghiệm thu code.
- Không viết/chạy test. Frontend lint/build PASS; lệnh backend compile PASS nhưng Maven báo không có source cần biên dịch lại. Chưa kiểm thử trình duyệt, MySQL/migration, tích hợp runtime hoặc nghiệp vụ tài chính. Không commit/push/merge.
- Báo cáo đầy đủ và danh sách file tại [bàn giao Phase 05](planning/sprints/Sprint_04_Phase_05_Report.md). Tìm Issue Sprint 04 không thấy kết quả phù hợp; GitHub Project riêng tư chưa xác minh/cập nhật.

## Sprint 04 — Phase 04, 2026-12-10

- S04-T15/T16/T17: IMPLEMENTED — NOT TESTED. Bổ sung migration V17, API `PATCH /api/payments/history/{id}` và `POST /api/payments/history/{id}/cancel`, cập nhật số tiền hiệu lực/công nợ trong transaction, chặn hủy trùng và điều chỉnh vượt nghĩa vụ.
- Giao diện chi tiết lịch sử có nút điều chỉnh/hủy, hộp thoại xác nhận, bắt buộc nhập lý do và hiển thị trạng thái/số tiền gốc/số tiền hiệu lực.
- Giao dịch tài chính không bị xóa cứng; bảng `payment_adjustments` lưu action, lý do, người thực hiện, thời gian và dữ liệu before/after. Không sửa `household_fees.amount` hoặc nghiệp vụ điều chỉnh khoản thu Sprint 03.
- Không viết/chạy test theo yêu cầu. Chưa xác minh bằng MySQL hoặc trình duyệt; trạng thái giữ IMPLEMENTED — NOT TESTED.

## Sprint 04 — Phase 03, 2026-12-10

- S04-T12/T13/T14: IMPLEMENTED — NOT TESTED. Bổ sung `GET /api/payments/history`, `GET /api/payments/history/options` và `GET /api/payments/history/{id}` dùng bảng `payments`, snapshot nghĩa vụ/hộ/khoản thu và thông tin người ghi nhận.
- Giao diện Thu phí và công nợ có tab “Lịch sử thanh toán”, lọc khoảng thời gian/hộ/khoản thu, phân trang, sắp xếp và dialog chi tiết; hiển thị mã giao dịch, hộ gia đình, căn hộ/chủ hộ, khoản thu, số tiền, thời gian và người ghi nhận.
- Phân quyền chỉ cho `ADMIN`/`MANAGER` thông qua cấu hình bảo vệ `/api/payments/**` hiện có. Không thêm test, không chạy test, không commit/push/merge. Không triển khai điều chỉnh/hủy giao dịch hoặc in biên nhận.
- Chưa xác minh bằng MySQL hoặc trình duyệt; trạng thái giữ IMPLEMENTED — NOT TESTED. Chưa có Issue Sprint 04 tại lần tra cứu; chưa cập nhật GitHub Project/Issue.

## Sprint 04 — Phase 02, 2026-12-10

- S04-T01/T02/T03/T07/T11: IMPLEMENTED — NOT TESTED. Bổ sung `GET /api/payments/receivables` có phân trang, tìm kiếm, lọc theo hộ/đợt/trạng thái và endpoint lựa chọn bộ lọc; danh sách chỉ lấy nghĩa vụ bắt buộc từ `household_fees`, tổng hợp payment để trả số phải đóng/đã đóng/còn thiếu và trạng thái.
- Thêm màn hình “Thu phí và công nợ” cho ADMIN/MANAGER, bảng đối chiếu theo hộ/khoản thu/đợt, bộ lọc, phân trang và hộp thoại xác nhận ghi nhận toàn phần hoặc một phần. Gọi `POST /api/payments` Phase 01 bằng idempotency key, khóa gửi lặp, cập nhật danh sách sau thành công; có loading, empty, validation và error state.
- Không sửa nghiệp vụ Sprint 03; khoản tự nguyện không xuất hiện trong danh sách hoặc công nợ. Frontend build/lint và backend package khi bỏ test đều PASS; không viết/chạy test, không commit/push/merge. Chưa xác minh bằng MySQL hoặc trình duyệt; trạng thái giữ IMPLEMENTED — NOT TESTED.
- Chưa có Issue Sprint 04 tại lần tra cứu; không cập nhật GitHub Project. API chi tiết tại [API thanh toán Sprint 04](api/Sprint_04_Payment_API.md).

## Sprint 04 — Phase 01, 2026-12-10

- Trên nhánh `feature/sprint-04`, đã bổ sung migration V16 và API `POST /api/payments`; Payment Service dùng snapshot `household_fees`, tiền `BigDecimal`/`DECIMAL`, khóa nghĩa vụ trong transaction, kiểm tra idempotency theo actor + key và trả tổng đã nộp/còn thiếu/trạng thái. Phân quyền dùng session `ADMIN`/`MANAGER` hiện có.
- S04-T04/T06/T08/T09/T10: IMPLEMENTED — NOT TESTED. S04-T05: PARTIAL, IMPLEMENTED — NOT TESTED cho khoản bắt buộc. Không viết hoặc chạy test theo yêu cầu; chưa kiểm thử migration trên MySQL.
- **Blocker đóng góp tự nguyện:** Sprint 03 không tạo hàng `household_fees` cho khoản tự nguyện và không cho phát hành khoản này; không có nguồn dữ liệu hợp lệ để Payment Service ghi nhận. Không sửa nghiệp vụ Sprint 03; cần thống nhất riêng điểm mở rộng. Chi tiết contract/phạm vi tại [API Sprint 04](api/Sprint_04_Payment_API.md).
- Chưa có Issue Sprint 04 theo lần tra cứu; không cập nhật GitHub Project/Issue. Phase 01 không bao gồm UI, danh sách phải thu, lịch sử, điều chỉnh/hủy hoặc biên nhận.

## Sprint 03 — nhánh sprint03, 2026-12-10

- Đã triển khai US11–US16: cấu hình loại phí, tạo khoản bắt buộc/tự nguyện, xem trước và phát hành theo hộ ACTIVE, lưu snapshot, lọc, sửa/xóa khoản nháp và in thông báo. Khoản đã phát hành bị khóa sửa/xóa; khoản tự nguyện không tạo công nợ. Hợp đồng tại [API Sprint 03](api/Sprint_03_Fee_API.md).
- Kiểm thử tập trung H2 và MySQL 8.4 cô lập bao gồm tính phí, snapshot, trùng kỳ, rollback và hai yêu cầu phát hành đồng thời; nâng cấp V13→V15 và bảo toàn dữ liệu đạt trên MySQL. Frontend 23 kiểm thử, lint và build đạt. Kiểm thử Edge headless dùng phiên và backend thật cho luồng khoản thu.
- Đã đối chiếu GitHub Project/Issues: chưa có Issue Sprint 03; chưa review độc lập. Theo yêu cầu chỉ chạy kiểm thử cần thiết; regression backend toàn bộ không chạy lại, các lỗi kiểm thử hộ cũ vẫn ghi bên dưới. Tiếp theo: review và tích hợp nhánh trước khi triển khai; Sprint 04 có thể tiếp tục dựa trên hợp đồng khoản phải thu.

## Database phát triển local — 2026-12-10

- Máy này dùng MySQL riêng `bluemoon-dev-mysql` tại `127.0.0.1:13317`, volume `bluemoon_dev_mysql`; schema sạch đã chạy V1–V13 và có hai vai trò `ADMIN`, `MANAGER`. Backend profile `apartments` và frontend đã trả HTTP 200 qua proxy.
- Cấu hình kết nối máy này nằm trong `.env.bluemoon-dev` bị Git bỏ qua; không đưa mật khẩu lên repository. Database cũ có lịch sử V4 khác vẫn được giữ nguyên. Mỗi thành viên tự thiết lập database riêng theo README; không chia sẻ file mật khẩu.
- Đây là schema của các chức năng đã triển khai, chưa có các bảng khoản thu/thanh toán thuộc sprint sau. Backend regression tổng thể còn các kiểm thử hộ theo hợp đồng cũ chưa đạt; xem mục thay đổi vai trò bên dưới.

## Thay đổi vai trò — 2026-12-10

- Đang thực hiện chuyển sang hai vai trò `ADMIN` và `MANAGER`; V13 chuyển tài khoản Kế toán cũ sang `MANAGER` và thu hồi phiên hiện có. Các báo cáo cũ bên dưới phản ánh vai trò tại thời điểm lập, không phải chính sách hiện tại.
- Kiểm thử tập trung trên H2 đạt 7/7; kiểm thử nâng cấp V12→V13 với tài khoản cũ trên MySQL 8.4 đạt. Frontend lint/build và 22 kiểm thử đạt. Kiểm thử backend toàn bộ ban đầu có 7 lỗi kiểm thử hộ dùng hợp đồng tạo hộ cũ và 1 lỗi đếm migration; đã cập nhật phép đếm, các kiểm thử hộ cũ vẫn cần xử lý riêng.
- Các chức năng khoản thu, thanh toán và thống kê chưa triển khai; Release Plan xác định Quản trị viên thực hiện khi phát triển các chức năng này.

## Điều chỉnh tạo hộ — 2026-12-10

- Mã hộ mới chuyển sang `H0001`, `H0002`, ... với bộ đếm trong V12; mã đã cấp không được tái sử dụng khi xóa hộ. Việc xóa dữ liệu hộ trên database thử nghiệm local là thao tác vận hành riêng, không nằm trong migration.

- Tạo hộ mới không nhập mã: backend sinh mã duy nhất và yêu cầu CCCD chủ hộ gồm 12 chữ số. Không thay đổi mã hoặc CCCD của hộ cũ.

- Đang phát triển trên `integration/sprint-01-02`: tra cứu hộ thu gọn; tạo hộ đang hoạt động cùng chủ hộ trong một giao dịch; thêm nhân khẩu từ màn hình quản lý qua API biến động. Một căn hộ không thể có hai hộ đang hoạt động.
- Có thể ngừng toàn bộ hộ cùng nhân khẩu đang cư trú; thao tác ghi lý do và lịch sử biến động, yêu cầu xử lý hồ sơ cư trú chưa kết thúc trước. API tạo hộ đã thay đổi hợp đồng; hộ nháp cũ vẫn được giữ. Các kiểm thử cũ dùng API tạo hộ nháp cần cập nhật.

Cập nhật lần cuối: 2026-12-09.

## Hoàn thiện 11 task Sprint 02 — 2026-12-09

- **Đã triển khai và kiểm thử cục bộ 11/11 task**, chờ review: T09/T10/T14 (tra cứu/nhân khẩu), T19–T22 (cư trú), T15–T18 (biến động/lịch sử). Backend/Frontend/Database dùng auth thật Sprint 01, không thêm dependency hoặc chức năng v2.0.
- Backend full regression **H2 90/90, MySQL 8.4.13 90/90**, 0 skipped, có browser session/CSRF/RBAC thật; frontend **21/21**, lint/build PASS. Sau review thêm test cạnh tranh tách hộ/đổi chủ hộ: H2 targeted **12/12**, MySQL targeted + browser **16/16**, không skipped. Xem [báo cáo bàn giao](planning/sprints/Sprint_02_Remaining_Report.md) và [API](api/Sprint_02_Resident_API.md).
- Migration mới **V8 residence_records, V9 resident_changes**; nâng V7→V8→V9 có dữ liệu, FK/CHECK/unique, validate/no-op PASS trên DB test riêng. Lịch sử/actor/transaction/idempotency và rollback/cạnh tranh đã kiểm tra. Không áp dụng migration mới vào database dev đang phục vụ người dùng trong phiên này.
- Nhánh **feature/sprint-02**, giữ merge/index có trước, chưa stage/commit/push. Chưa restart backend local hoặc triển khai production. Script local/test cho phép chọn MavenExecutable khi wrapper PowerShell 5 lỗi môi trường.
- **T23 vẫn PARTIAL / chưa nghiệm thu toàn Sprint**: D10/hợp đồng đọc Sprint 3 chưa chốt/kiểm tra, nhóm cần review/CI/UAT và xử lý merge hiện có. Đã đọc Issue/PR công khai; chưa có Issue Sprint 02, chưa cập nhật GitHub/Project riêng tư. Bước tiếp theo: review theo báo cáo, thống nhất D10 và cập nhật Issue/Project rồi quyết định commit/merge.

## Sửa tích hợp Sprint 1/2 — lịch sử trước khi hoàn thiện 11 task

- **DONE trong phạm vi chức năng đã triển khai**: adapter quyền thật ADMIN/MANAGER, profile apartments bật API/dữ liệu, điều hướng frontend và client session/CSRF đã tích hợp. ACCOUNTANT bị từ chối; không dùng mock xác thực.
- Regression **H2 68/68**, **MySQL 8.4.13 68/68**, không skipped; browser login/CRUD/role/session thật PASS trên cả hai. Frontend **15/15**, lint/build PASS. Chi tiết và danh sách file tại [báo cáo tích hợp](planning/sprints/Sprint_02_Integration_Report.md).
- Bổ sung sửa thông báo đổi mật khẩu: lỗi hiện tại/mật khẩu mới được trả cụ thể, không echo mật khẩu; targeted H2 5/5, MySQL 6/6 gồm browser đổi mật khẩu/đăng nhập lại, frontend 16/16 và lint/build PASS. Không đổi mật khẩu Admin local; xem mục bổ sung trong báo cáo tích hợp.
- Backend local đã chạy port 8080 với MySQL Compose 3306, migration nâng V1 → V7 thành công. Vite 5173 proxy CSRF/cookie trả 200; anonymous apartments trả 401. Đã bootstrap một Admin local theo yêu cầu người dùng qua đăng ký và transaction theo README; login, API quản trị và căn hộ đều trả 200. Không lưu thông tin đăng nhập vào repository.
- Giữ nguyên merge/staged changes có sẵn, chưa commit/push. Chưa xác minh Project riêng tư hoặc cập nhật GitHub. Bước tiếp theo: nhóm review diff/kết quả và xử lý commit merge theo quy trình; các task Sprint 2 chưa triển khai và nghiệm thu T23 giữ nguyên phạm vi cũ.

Đây là bản tóm tắt phục vụ bàn giao, không thay thế GitHub Issues/Projects để phân công và theo dõi tiến độ. Kiểm tra trạng thái thực tế và Issue/Project trước khi bắt đầu công việc.

## Kiểm tra merge Sprint 1 vào Sprint 2 — lịch sử trước khi sửa tích hợp

- Đã xử lý 4 file/6 vùng conflict theo Incoming Change của `origin/sprint-01`; giữ nguyên code Sprint 2 ngoài conflict. Merge đang chờ commit trên `feature/sprint-02`, chưa push. Chi tiết tại [báo cáo merge](planning/sprints/Sprint_02_Merge_Report.md).
- Frontend 13/13 test PASS; lint có 2 cảnh báo và build FAIL do import component Sprint 2 không được dùng khi giữ App Sprint 1. Backend toàn bộ verify: 67 tests, 2 failures, 29 errors, 1 skipped; package khi bỏ qua test PASS. Nhóm tài khoản kiểm tra riêng đạt 6/6; migration thật V1–V7 sạch/nâng cấp PASS trên H2 và MySQL tạm.
- Bước tiếp theo: xử lý cấu hình fixture migration, kỳ vọng test sau Sprint 1, rồi thống nhất adapter phân quyền và điều hướng Sprint 2. Chưa nghiệm thu tích hợp I01 hoặc browser CRUD với auth thật. Không tự triển khai các phần này trong lần giải quyết conflict.

## Hiện có

- Kế hoạch phát hành v1.0 và hướng dẫn agent tại thư mục gốc.
- Bộ tài liệu giới thiệu, phối hợp, thay đổi và quyết định dự án.
- Backlog riêng cho cả sáu sprint trong `docs/planning/sprints`, dựa trên kế hoạch phát hành; các ô chưa đánh dấu không khẳng định trạng thái thực tế.
- Đã liên kết remote `origin` và đẩy commit đầu tiên lên nhánh `main` của [repository GitHub của nhóm](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1). Repository là public. Đã tạo khung backend Spring Boot, frontend React, cấu hình MySQL/Flyway và workflow CI ban đầu.
- Đã có tài liệu yêu cầu, use case, kiến trúc và thiết kế ERD logic trong `docs/planning`; các chi tiết còn mở sẽ được chốt theo từng user story.
- Có [kế hoạch phân công đề xuất cho bốn người](planning/Ke_Hoach_Cong_Viec_4_Nguoi.md); chưa ánh xạ nhãn Người 1–4 sang thành viên hoặc cập nhật phân công trên GitHub.
- Có [quy tắc làm việc chung](QUY_TAC_LAM_VIEC_NHOM.md) cho thành viên và agent; nhóm cần áp dụng khi nhận và bàn giao task.

## Đang thực hiện

- Đã cập nhật local quản lý căn hộ: số căn hộ thay mã nội bộ ở giao diện, mã tự sinh; giới hạn tầng 6–30, diện tích 40–350 m² và lọc theo số, tầng, diện tích, trạng thái. Hồi quy MySQL đạt 97/97 gồm browser; frontend 22/22, lint và build đạt. Database thử nghiệm local đã được làm sạch dữ liệu cư dân theo yêu cầu, giữ tài khoản và áp dụng V11; thay đổi còn chờ review. Trên database khác, V11 yêu cầu xử lý dữ liệu cũ ngoài giới hạn trước khi chạy.
- Nhánh local `integration/sprint-01-02` tích hợp Sprint 1 dùng số điện thoại với Sprint 2 trên `main`; giữ migration căn hộ/cư dân V4–V9 và chuyển migration số điện thoại sang V10. Hồi quy MySQL tạm đạt 93/93, bao gồm browser và nâng cấp V9 lên V10; frontend đạt 21/21, lint và build. Cần review trước khi tích hợp vào `main`. Database đã áp dụng V4 số điện thoại từ nhánh Sprint 1 có lịch sử Flyway khác và cần kế hoạch chuyển dữ liệu riêng; không chạy trực tiếp nhánh tích hợp lên database đó.
- Đang thực hiện [#29](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/29): thêm số điện thoại khi đăng ký và đăng nhập bằng số điện thoại; cần bổ sung số đã xác minh cho các tài khoản cũ trước khi đăng nhập.
- Giao diện tài khoản đang được làm mới trên nhánh `feature/ui-enterprise-dashboard` theo hướng dẫn UI/UX: đã cập nhật đăng nhập, đăng ký, hồ sơ và quản lý tài khoản; frontend đã qua kiểm thử, lint và build. Chưa kiểm tra trực quan trên trình duyệt do công cụ truy cập trình duyệt không khả dụng.
- Kiểm thử bảo mật bước đầu cho US01–US04 được ghi tại [báo cáo Sprint 6](security/Sprint_06_Security_Test.md) và theo dõi ở [#28](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/28); các module cư dân và tài chính chưa được kiểm thử trong phạm vi này.
- US02–US04 đang phát triển trên nhánh `feature/s01-us02-us04-account-management`, dựa trên US01 chưa merge. Các issue #15–#25 đang thực hiện; migration bảo mật sử dụng V3 và cần phối hợp khi tích hợp. Cần review bảo mật, kiểm thử trình duyệt và MySQL trước khi nghiệm thu.
- US01 đang phát triển trên nhánh `feature/s01-us01-registration` cho các issue [#11](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/11), [#12](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/12), [#13](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/13) và [#14](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/14). Đã có giao diện và API đăng ký; cần review và kiểm thử giao diện trên trình duyệt. Migration tài khoản dùng V2, cần phối hợp khi tích hợp các nhánh khác.
- EP01 đã hoàn tất các task theo backlog. Frontend đã qua lint và build; backend đã qua `verify` với hai kiểm thử khởi động và OpenAPI trên H2. [GitHub Actions](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/actions/runs/48130196303) đã chạy thành công frontend và backend với MySQL, gồm migration baseline. Cấu hình Compose đã qua kiểm tra cú pháp.
- [GitHub Project BlueMoon](https://github.com/users/tuanhungnguyenvan01042006-glitch/projects/2) đã liên kết repository và có 26 issue Sprint 01: 10 Done, 16 Todo tại thời điểm cập nhật. Backlog Sprint 02–06 đã có trong tài liệu; chưa tạo issue tương ứng trong lượt cập nhật này.

## Trở ngại và liên kết

- GitHub Project đang ở chế độ riêng tư; chủ Project cần cấp quyền truy cập cho các thành viên phù hợp. Chưa gán người phụ trách cho các issue.
- Docker Desktop và MySQL Compose đã khởi động cục bộ; backend đã kết nối MySQL 8.4 và áp dụng migration V1–V3 trên schema sạch, API CSRF trả HTTP 200 qua proxy Vite. Chưa kiểm tra migration nâng cấp V2 có dữ liệu trên MySQL hoặc giao diện bằng trình duyệt.

## Bước tiếp theo

- Hoàn tất các kiểm tra Sprint 06 còn thiếu: security chuyên biệt, hiệu năng/truy vấn, production deployment, backup/restore và UAT/sign-off.
