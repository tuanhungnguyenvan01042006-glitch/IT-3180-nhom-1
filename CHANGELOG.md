# Nhật ký thay đổi

## 2026-12-25 — Khoản thu gửi xe không cần ngày chốt

- Bỏ ngày chốt khỏi form tạo/sửa, danh sách và DTO khoản thu xe. Tự xác định xe tính phí theo tháng thu; xe đã hủy từ tháng thu hoặc bắt đầu tháng sau không bị tính nhầm.
- Tạo nháp/phát hành không yêu cầu trường ẩn; hạn đóng có thể từ đầu tháng thu. Giữ bảo vệ khoản đã phát hành và dữ liệu tài chính cũ, không thêm migration.

## 2026-12-24 — Chuyển khoản thu gửi xe sang Quản lý nhà xe

- Quản lý nhà xe → Phí gửi xe có tạo bản nháp khoản thu, danh sách năm/tháng, sửa toàn bộ thông tin/tháng/ngày chốt/hạn đóng, xóa nháp và phát hành trực tiếp tại danh sách. Khoản đã phát hành chặn sửa/xóa.
- Giữ tính tiền theo số xe đăng ký và đơn giá xe máy/ô tô. Kiểm tra ngày, kỳ trùng, thay đổi xe/đơn giá trong lúc xác nhận và phát hành đồng thời bằng transaction/khóa.
- Tách công nợ, lịch sử, thống kê và thẻ tổng quan phí xe khỏi tiện ích; bỏ nút phát hành xe trong tiện ích. Migration V32 bổ sung metadata bản nháp, giữ nghĩa vụ/thanh toán/snapshot cũ và nghiệp vụ đăng ký/hủy xe.

## 2026-12-24 — Phát hành tiện ích trực tiếp từ bản nháp đã lưu

- Nút Phát hành nằm ngay trong danh sách khoản thu; bỏ bước giao diện phân bổ/xem trước sau khi tạo nháp. Tiền được nhập và lưu ở form tạo/sửa.
- Endpoint issue lấy tiền đã lưu trong database, kiểm tra phiên bản bản nháp và phát hành trong cùng transaction. Giữ xác nhận ngắn, kiểm tra hạn/hộ/số tiền, chống nhấn lặp và từ chối dữ liệu đã thay đổi.

## 2026-12-24 — Sửa lệch phiên bản ứng dụng local khi tạo nháp điện

- Tái hiện lỗi 400 “Thiếu thông tin bắt buộc” trên backend cũ chạy từ 20:14: giao diện đã bỏ mã và gửi lines nhưng backend vẫn dùng Invoice cũ bắt buộc mã.
- Đã nạp backend JAR mới tại cổng 8080, giữ nguyên database bluemoon_demo. Tạo nháp không mã và xem trước trực tiếp trả 201/200; nháp thử được xóa. Flyway xác nhận V31, không migration mới; số bản ghi nghĩa vụ/thanh toán giữ nguyên.

## 2026-12-24 — Nhập tiền VNĐ ngay trong bản nháp tiện ích

- Form tạo/sửa tiện ích có ô Số tiền phải thu (VNĐ) theo từng hộ, lưu cùng thông tin nháp trong một transaction; lỗi tiền làm rollback toàn bộ.
- Bỏ trường và nhãn mã khoản thu khỏi form, danh sách, chi tiết, xác nhận xóa. Không còn bắt buộc gửi reference; mã nội bộ được tự tạo để tương thích schema, giữ nguyên dữ liệu cũ. Khoản phát hành mới hiển thị tên dịch vụ/tháng.

## 2026-12-24 — Đồng bộ luồng phí tiện ích, giữ riêng từng dịch vụ

- Điện, nước, Internet có đợt thu riêng cho từng dịch vụ/tháng: tạo bản nháp, danh sách năm/tháng, sửa đủ thông tin, xóa nháp, phân bổ/xem trước/xác nhận phát hành tại danh sách. Khoản đã phát hành chặn sửa/xóa.
- Theo yêu cầu mới, bỏ nhập tổng hóa đơn nhà cung cấp và đối chiếu chênh lệch; tổng mỗi đợt tự cộng từ tiền từng hộ thuộc đúng dịch vụ. Tiện ích tiếp tục tính theo số tiền từng hộ, không dùng đơn giá diện tích của phí nội bộ.
- Lưu được phân bổ để mở lại sau; đổi dịch vụ/tháng có cảnh báo nhập lại phân bổ. Kiểm tra hạn đóng ở form/backend, giữ nguyên dữ liệu khi sửa bị trùng kỳ.
- Xác nhận phát hành cần token từ bản xem trước để chặn dữ liệu cũ; lưu snapshot và công nợ trong transaction, chặn phát hành đồng thời/trùng. Tên nghĩa vụ kèm mã khoản thu để tra cứu; tiền trả chuỗi thập phân chính xác.
- Giữ luồng điều chỉnh tiện ích có lý do/lịch sử và kiểm tra số đã đóng. Không thay đổi chức năng phát hành phí gửi xe hoặc module nhà xe.

## 2026-12-24 — Hoàn thiện bản nháp phí nội bộ trên fix/phi-noi-bo

- Thống nhất tên nút mở form, tiêu đề và nút lưu thành “Tạo bản nháp khoản thu”; hướng dẫn rõ thao tác sửa tháng thu/hạn đóng và phát hành ngay trong Danh sách khoản thu.
- Danh sách khoản thu chỉ lọc theo năm và tháng thu, mặc định tháng hiện tại; có thể xem tất cả tháng trong một năm. Sau khi tạo/sửa, chuyển đến đúng kỳ của khoản thu vừa lưu.
- Đổi “Lưu và xem trước” thành “Tạo bản nháp”; lưu xong trở về danh sách, xem trước/phát hành là thao tác riêng.
- Bản nháp sửa được tên, loại phí nội bộ, tháng thu, hạn đóng, đơn giá và mô tả. Chuyển loại phí/tháng cập nhật kỳ và ràng buộc chống trùng trong cùng transaction; nếu trùng thì giữ nguyên bản nháp cũ.
- Bấm tạo/sửa với hạn đóng trước tháng thu hiển thị lỗi tiếng Việt cạnh trường và không gửi yêu cầu lưu. Backend tiếp tục từ chối dữ liệu này, không tạo kỳ/nháp lỗi. Khoản đã phát hành không có nút xóa và API từ chối sửa/xóa.

## 2026-12-24 — Khoản thu nháp và lọc công nợ phí nội bộ

- Danh sách khoản thu hiển thị cả bản nháp và các khoản đã phát hành; bản nháp có thể sửa tên/hạn đóng/đơn giá, xóa hoặc mở lại xem trước sau khi tải lại trang. Xóa nháp giải phóng loại phí/tháng để tạo lại.
- Bỏ nút “Tải lại dự tính”; tính lại danh sách hộ khi mở xem trước, tự cập nhật bản xem trước khi phát hành gặp dữ liệu đã thay đổi và yêu cầu xác nhận lại.
- Chặn hạn đóng trước tháng thu ở tạo, sửa và phát hành. Bản nháp cũ nhập sai vẫn sửa/xóa được.
- Bộ lọc công nợ hiển thị tên khoản thu, loại phí và tháng; thêm trạng thái “Còn nợ” gồm chưa đóng và đóng một phần, kèm số hộ còn nợ theo đợt ở cả hai phạm vi còn hạn/trễ hạn.

## Số nhà và tra cứu phương tiện

- Danh sách xe quản lý hiển thị số nhà, trạng thái còn đăng ký/đã dừng theo ngày hiệu lực; lọc kết hợp số nhà, biển số, loại xe và trạng thái. Xe chờ đến tháng hủy vẫn còn đăng ký.
- Khoản thu cư dân hiển thị số nhà thay mã hộ. Hồ sơ trả thông tin căn hộ/mã căn hộ/mã hộ/số thành viên đang cư trú từ liên kết của chính tài khoản, chỉ xem.

## Yêu cầu hủy đăng ký xe theo tháng

- Cư dân gửi yêu cầu hủy cho xe của hộ, kể cả xe chưa đến tháng bắt đầu; Admin duyệt/từ chối. Không cho gửi trùng yêu cầu chờ của một xe. Đơn hủy mặc định từ tháng kế tiếp tháng gửi, tháng hiệu lực không tính phí xe đó.
- Admin chỉ duyệt khi tháng hiệu lực còn ở tương lai. Đơn quá hạn cần từ chối để cư dân gửi lại, tránh thay đổi phí tháng đang diễn ra. Giữ nguyên phí trước tháng hủy.
- Duyệt hủy và hiệu chỉnh các kỳ tương lai chưa thanh toán chạy trong cùng transaction với khóa dùng chung khi phát hành phí. Lưu snapshot số xe và audit STOP; chặn khi hóa đơn bị ảnh hưởng có thanh toán hiệu lực (kể cả một phần) hoặc yêu cầu xác nhận thanh toán đang chờ.
- Bảo toàn hóa đơn đã phát hành; khoản phí gửi xe giảm về 0 không xuất hiện trong danh sách đóng tiền của cư dân. Các xe khác vẫn được tính phí bình thường.
- Migration V31 thêm loại yêu cầu REGISTER/CANCEL; ngày lập đơn dùng created_at hiện có. Bảng cư dân bỏ cột hộ/căn hộ, bổ sung loại yêu cầu, ngày lập đơn; bảng Admin thể hiện cùng thông tin để xét duyệt.


## Quản lý dân cư trên main

- Mở rộng danh sách hộ; tổ chức lịch sử biến động và thống kê dân cư thành hai mục trong cùng trang.
- Cho phép đăng ký tạm trú người ngoài hộ bằng hồ sơ riêng, tính trạng thái theo hạn và lọc hồ sơ theo hộ; migration V30 tiếp nối chuỗi main.
- Chuyển đăng ký cư trú vào hộp thoại, ưu tiên danh sách hồ sơ và bộ lọc trên trang cư trú.
- Hiển thị căn hộ trên hồ sơ cư trú và các bộ lọc đang áp dụng.
- Thống kê bổ sung chủ hộ ban đầu theo tháng chuyển đến và tránh đếm trùng sự kiện thêm nhân khẩu.

## Hợp nhất v2.1 vào main local

- Kết hợp bảo vệ đăng nhập và refactor component/báo cáo của main với tài khoản cư dân, lịch sử căn hộ, phí tiện ích và duyệt xe của v2.1.
- Giữ tháng chuyển đến/chuyển đi khi dùng component hộ gia đình đã tách; giữ phân loại phí và giao diện hóa đơn khi dùng component thanh toán đã tách.
- Chuyển migration giới hạn đăng nhập sang V29 để tránh trùng V20 của nhà xe.


## 2026-12-17 — Final Review limiter đăng nhập

- Dùng hàng tài khoản MySQL để giữ số lượt đăng nhập qua các phiên và qua khởi động lại. Tách ngân sách bộ nhớ của số chưa đăng ký để tài khoản hợp lệ vẫn đăng nhập được khi map đạt sức chứa.
- Thêm hồi quy sức chứa, đồng thời, hết hạn và kiểm tra production không tạo tài khoản demo. [Báo cáo sửa lỗi](docs/BUG_FIX_REPORT.md) · [Hồi quy](docs/REGRESSION_TEST_REPORT.md)

## 2026-12-17 — Bảo mật và hồi quy v1.0

- Giới hạn đăng nhập sai liên tiếp theo số điện thoại. Profile production bật Secure Cookie và tắt Swagger/OpenAPI, bootstrap demo. Cập nhật Tomcat nhúng lên 11.0.30. [Báo cáo sửa lỗi](docs/BUG_FIX_REPORT.md)
- Ổn định hai ca browser khi chạy chung bộ MySQL, bổ sung kiểm tra cache và nội dung dữ liệu nhạy cảm. [Tổng kết kiểm thử](docs/FINAL_TESTING_SUMMARY.md)

## 2026-12-17 — Xuất Excel công nợ trên thống kê phí bắt buộc

- Thêm nút xuất công nợ vào màn thống kê đang được mount; gọi API hiện có với loại phí và kỳ tháng đang chọn. Vô hiệu hóa ở chế độ năm vì endpoint chỉ hỗ trợ một kỳ thu. Kiểm tra Edge tải file và Apache POI xác minh dữ liệu trên MySQL cô lập.

## 2026-12-16 — System/E2E Testing v1.0

- Cập nhật các kịch bản trình duyệt theo luồng tạo hộ có chủ hộ và điều hướng hiện tại. Bổ sung các bước kiểm tra thanh toán, biên nhận, công nợ và nội dung Excel tải từ giao diện. [Báo cáo System/E2E](docs/E2E_TEST_REPORT.md)

## 2026-12-16 — Integration Testing v1.0

- Mở rộng runner MySQL cô lập cho các fixture migration và tạo hộ. Bổ sung ca hai yêu cầu thanh toán bắt buộc đồng thời và ghi nhận kết quả tích hợp backend/frontend. [Báo cáo Integration Testing](docs/INTEGRATION_TEST_REPORT.md)

## 2026-12-16 — Unit Testing v1.0

- Bổ sung 41 ca unit test backend và 6 ca frontend cho khoản thu, thanh toán, dân cư, đăng ký và thống kê. [Báo cáo Unit Testing](docs/UNIT_TEST_REPORT.md)

## Thay tài khoản đại diện đã dừng

- Cho phép cấp tài khoản cư dân thay thế khi tài khoản đại diện cũ đã LOCKED. Chuyển liên kết đại diện hiện tại trong cùng transaction; giữ tài khoản cũ bị khóa và vai trò. Tạo thất bại khôi phục liên kết cũ. Tên đăng nhập và điện thoại vẫn phải duy nhất.

## Chọn thành viên khi cấp tài khoản cư dân

- Chọn mã hộ trước, sau đó chọn họ tên từ thành viên đang cư trú; hiển thị năm sinh để phân biệt trùng tên. Đổi hộ xóa lựa chọn cũ.
- Backend kiểm tra thành viên thuộc đúng hộ và lấy tên từ hồ sơ cư dân, không dùng tên nhập tùy ý.


## Cấp tài khoản từ trang quản trị

- Tách danh sách Admin & Quản lý và danh sách Cư dân, có phân trang riêng; cư dân hiển thị mã hộ gia đình.
- Thêm trang Tạo tài khoản trong Quản trị hệ thống: Admin cấp tài khoản Quản lý/Cư dân hoạt động ngay, cư dân bắt buộc liên kết hộ đang hoạt động chưa có đại diện.
- Ngừng tự đăng ký công khai; giữ đường dẫn cũ trả 410 và hướng dẫn liên hệ Ban quản lý. Tài khoản hiện có giữ nguyên.


## Danh sách tài khoản gọn

- Chuyển quản lý tài khoản sang bảng 10 dòng/trang có số trang. Vai trò và trạng thái chỉ xem; thao tác duy nhất là Dừng hoạt động có xác nhận.
- Endpoint dừng tài khoản giữ vai trò/liên kết hộ, thu hồi phiên đăng nhập, chống tự dừng và xử lý gửi lặp.

## Tổng quan quản lý theo tháng

- Dashboard tập trung vào kỳ thu tháng hiện tại: phải thu, đã thu, còn thiếu của phí nội bộ và tiện ích, tình trạng hóa đơn từng nhóm cùng số hộ/cư dân. Bỏ bộ lọc, cơ cấu giới tính/tuổi và tình hình cư trú.
- Bổ sung lối vào Công nợ, Thống kê từng nhóm phí, quản lý hộ và thống kê dân cư. Số tiền đã thu trên tổng quan là số thu cho các hóa đơn thuộc kỳ tháng hiện tại.

## Phong cách thanh điều hướng

- Đổi sidebar sang navy tối, nhóm chữ thường, biểu tượng nét mảnh và trạng thái chọn có vạch nhấn vàng nhạt. Danh sách cuộn độc lập với logo và chân thanh bên trên desktop.

## Nhóm điều hướng và hồ sơ cá nhân

- Thanh bên chia nhóm Tổng quan & căn hộ, Quản lý dân cư, Quản lý khoản thu, Quản lý nhà xe và Quản trị hệ thống; các chức năng con hiển thị trực tiếp theo quyền.
- Chuyển lối vào Hồ sơ cá nhân sang ảnh đại diện/tên trên thanh trên cùng. Đồng bộ trang con nhà xe với điều hướng thanh bên.

## Trang quản lý nhà xe thống nhất

- Gộp danh sách phương tiện và duyệt đăng ký thành hai trang con của Quản lý nhà xe. Liên kết Phát hành phí gửi xe mở chức năng hiện có trong Phí tiện ích; chỉ Admin thấy trang duyệt.

## Duyệt đăng ký phương tiện theo tháng

- Cư dân gửi yêu cầu kèm hộ/căn hộ từ tài khoản, chọn tháng bắt đầu từ tháng kế tiếp. Admin có trang riêng để duyệt hoặc từ chối kèm lý do.
- Chỉ yêu cầu được duyệt mới tạo xe và tính phí từ tháng đăng ký. Lưu người gửi, người duyệt và trạng thái; kiểm tra lại biển số, hộ và sức chứa khi duyệt.

## Ba trang con đóng góp tự nguyện

- Gộp Đợt đóng góp, Lịch sử giao dịch và Thống kê trong Đóng góp tự nguyện; bỏ nhóm thống kê khoản thu riêng trên thanh bên. Thống kê tiếp tục có bộ lọc và xuất Excel, không tạo công nợ tự nguyện.

## Đồng bộ phí tiện ích

- Phí tiện ích dùng cùng ba trang con Công nợ và thu phí, Lịch sử giao dịch, Thống kê như phí nội bộ; cùng thanh công cụ và nhãn hóa đơn.
- Bổ sung lọc tháng trong danh sách khoản thu tiện ích, thống kê riêng nhóm điện/nước/Internet/gửi xe, giữ luồng phân bổ và phát hành đặc thù.

- Sửa thanh chuyển trang con Phí nội bộ nhận nhầm hiệu ứng nền xanh từ lớp nút hành động; dùng lớp điều hướng riêng và giữ chỉ báo gạch chân.

## Thống kê trong phí nội bộ

- Chuyển thống kê thu phí bắt buộc vào trang con Thống kê của Phí nội bộ; lọc riêng phí nội bộ, loại trừ điện, nước, Internet và gửi xe. Giữ đường dẫn từ tổng quan tới trang thống kê mới.
- Thu gọn bộ chọn kỳ, các chỉ số và trạng thái theo hộ; thay biểu đồ tròn bằng thanh trạng thái có thể mở danh sách hộ.

## Bố cục phí nội bộ

- Thu gọn nút đợt thu/danh mục phí thành thanh công cụ; thống nhất khoảng cách giữa các bảng và gom số hóa đơn vào tiêu đề. Đổi cách gọi các dòng phải thu thành hóa đơn.

## Hai trang con phí nội bộ

- Tách Công nợ và thu phí với Lịch sử giao dịch trong trang Phí nội bộ. Lịch sử hiển thị trực tiếp cùng bộ lọc, phân trang, chi tiết và biên nhận hiện có.

## CCCD khi đổi chủ hộ

- Bắt buộc bổ sung CCCD 12 chữ số nếu chủ hộ mới chưa khai báo; lưu cùng giao dịch đổi chủ hộ và kiểm tra trùng. Thành viên đã có CCCD dùng thông tin đã lưu.

## Lịch sử căn hộ theo tháng

- Trang Căn hộ gồm hai trang con Danh sách căn hộ và Lịch sử căn hộ, chuyển trực tiếp trong nội dung trang.
- Sửa bản local phục vụ JavaScript cũ thiếu API lịch sử; bật polling theo dõi tệp trên Windows và xử lý lỗi tải trong trang lịch sử.
- Thêm trang tra cứu lịch sử theo căn hộ; ghi tháng bắt đầu và kết thúc cư trú khi tạo, kích hoạt hoặc ngưng hộ.
- Phí bắt buộc chọn hộ theo tháng cư trú; tháng chuyển đến được tính và tháng chuyển đi không tính. Khoản đã phát hành được giữ nguyên.

## Đổi chủ hộ

- Cho phép chọn chủ hộ mới trong các thành viên đang cư trú, cập nhật quan hệ với chủ hộ mới và ghi nhận lý do trong lịch sử biến động.

## Trạng thái căn hộ

- Hiển thị căn còn trống, đang được sử dụng theo hộ gia đình hoạt động, và bảo trì; thêm thống kê toàn chung cư và bộ lọc mở bằng nút Tìm kiếm.
- Cho phép cập nhật số căn, tầng và diện tích khi căn còn trống; căn đang sử dụng có nút xem hộ gia đình và thành viên. Chỉ căn trống được chuyển sang bảo trì; căn bảo trì có thể mở lại và không nhận hộ gia đình mới.
- Chuyển trạng thái `INACTIVE` cũ sang `MAINTENANCE` bằng migration V26.

## Tự khởi động bản V2 bằng Docker

- Chạy frontend và backend bằng Compose, tự khởi động cùng MySQL khi Docker Engine mở.
- Dùng lại database và volume cư dân hiện có. Giao diện giữ địa chỉ http://127.0.0.1:15175/.

## Đăng ký xe theo hộ

- Cho phép cư dân đăng ký và ngừng xe theo sức chứa và giới hạn từng hộ. Trang quản trị hiển thị danh sách, chỗ trống và phí gửi xe.
- Cập nhật khoản thu theo thời hạn đóng, giữ giao dịch đã ghi nhận và lưu lịch sử điều chỉnh.

## Cổng đóng góp tự nguyện của hộ

- Hiển thị đợt đóng góp, lịch sử và gửi minh chứng để quản lý duyệt. Khoản đóng góp không tạo công nợ.

## 2026-12-19 — Xác nhận thanh toán của cư dân

- Thêm gửi ảnh minh chứng, duyệt và từ chối thanh toán, thống kê tình trạng theo hạn và làm rõ thao tác sửa phí của từng hộ.

## 2026-12-19 — Cổng cư dân

- Bổ sung tài khoản đại diện hộ, màn hình xem hóa đơn và lịch sử thanh toán theo hộ. Hướng dẫn tại [Cổng cư dân](docs/Resident_Portal.md).

- Bổ sung hướng dẫn cài đặt local và profile demo tạo tài khoản thử trên database MySQL riêng khi chưa có người dùng.

## 2026-12-12 — Điều hướng thống kê khoản thu

- Tách thống kê phí bắt buộc và đóng góp tự nguyện thành hai trang con trong nhóm Thống kê khoản thu. Làm nổi bật nút đổi kỳ và loại phí trong bảng.

## 2026-12-12 — Biểu đồ thu phí theo năm

- Khi thống kê phí bắt buộc theo năm, hiển thị biểu đồ cột phải thu và đã thu theo từng tháng của kỳ thu.

## 2026-12-12 — Thống kê trạng thái hộ theo loại phí

- Biểu đồ phân nhóm hộ theo loại phí được chọn trong tháng hoặc năm; có thể chọn loại phí từ bảng và xem danh sách hộ trong từng nhóm.

## 2026-12-12 — Thống kê khoản thu hợp nhất

- Dùng một bộ lọc chung cho số liệu tổng hợp, dòng tiền và chi tiết khoản thu. Chọn hộ ngay trong bộ lọc để xem số liệu và mở giao dịch từ từng khoản. Bảng công nợ ưu tiên các khoản còn thiếu; xuất Excel hỗ trợ lọc theo hộ cho cả phí bắt buộc và đóng góp tự nguyện.

## 2026-12-12 — Theo dõi khoản chưa hoàn thành

- Hiển thị số khoản còn thiếu tiền (chưa thanh toán hoặc đã thanh toán một phần) trên toàn bộ kết quả lọc của bảng công nợ còn hạn; bảng trễ hạn chỉ hiện tổng số khoản.
- Thu gọn bảng còn hạn/trễ hạn còn 5 khoản mỗi trang, bổ sung khoảng dòng và tổng số khoản tại phân trang.

## 2026-12-12 — Đóng góp tự nguyện phát hành ngay

- Đổi nút Ghi nhận đóng góp mới; bổ sung bộ lọc lịch sử kết hợp đợt/hộ gia đình và Xóa bộ lọc, giữ phân trang theo kết quả API.

- Điều chỉnh theo phản hồi: danh sách đợt đang diễn ra là nội dung chính, ghi nhận mở popup từ từng đợt; nhấn nút Tạo đợt bằng màu xanh chính. Giữ lịch sử trong popup.

- Đưa ghi nhận đóng góp thành nội dung chính; danh sách đợt và lịch sử chuyển vào popup, đồng bộ trang Phí bắt buộc. Bỏ Nháp và sắp diễn ra, thu nhỏ nút tải lại thành icon.
- Tạo đợt tự nguyện tự bắt đầu hôm nay và phát hành ngay trong một transaction; chỉ nhập ngày kết thúc sau hôm nay, tên và mô tả. Backend chặn ngày không hợp lệ, không tạo công nợ tự nguyện và giữ lịch sử cũ.

## 2026-12-12 — Nhãn và bố cục trang Phí bắt buộc

- Đổi thứ tự nút thành Đợt thu còn hạn → Các phí bắt buộc → Lịch sử giao dịch. Bỏ tiêu đề công nợ lặp phía trên bảng; đổi tiêu đề bảng thành Công nợ và ghi nhận, viết lại mô tả và đưa nút tìm kiếm vào đầu bảng.

## 2026-12-11 — Quản lý khoản thu

- Phí bắt buộc lấy công nợ và ghi nhận làm nội dung duy nhất trên trang; chuyển đợt thu còn hạn và lịch sử giao dịch thành nút mở popup. Bỏ bộ chọn Tất cả/Bản nháp và tìm kiếm ở danh sách đợt thu; tạo xong chuyển thẳng sang dự tính/phát hành.
- Bố trí lại nhóm thao tác với icon, nhấn nút tạo khoản và số còn thiếu; bộ lọc lịch sử nằm trong popup, chi tiết/biên nhận/điều chỉnh chuyển bước trong cùng dialog thay vì chồng cửa sổ.

- Gom điều hướng thành Quản lý khoản thu với hai trang Phí bắt buộc và Đóng góp tự nguyện. Tạo khoản theo tháng và quản lý loại phí chuyển vào trang Phí bắt buộc, giữ các nghiệp vụ thanh toán/công nợ hiện có.
- Trang Đóng góp tự nguyện có tạo/phát hành, nháp/sắp diễn ra, các đợt đang diễn ra và tổng đã nhận, lịch sử theo đợt/hộ/người ghi nhận, cùng biểu mẫu ghi nhận mới.
- Bắt buộc ngày bắt đầu/kết thúc khi tạo đợt tự nguyện; backend chỉ nhận tiền trong khoảng hai ngày này (bao gồm cả hai). Lịch sử trang đóng góp chỉ hiện đợt đang diễn ra; dữ liệu hết hạn vẫn được bảo toàn cho báo cáo. Không đổi schema.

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
