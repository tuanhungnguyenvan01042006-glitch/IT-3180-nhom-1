# Quyết định dự án

## 2026-12-25 — Bỏ ngày chốt trên khoản thu gửi xe

- Theo yêu cầu chủ dự án, form và DTO tạo/sửa chỉ có tên, tháng thu, hạn đóng, mô tả. Hạn đóng chỉ cần không trước tháng thu; bỏ điều kiện ngày chốt, kể cả bản nháp đã lưu trước đó.
- Xe đăng ký/hủy có hiệu lực theo tháng, nên dùng đầu tháng thu làm mốc nội bộ để xác định số xe; không dùng hạn đóng để thay thế ngày chốt. Giữ nguyên tính tiền theo số xe/đơn giá, snapshot và khoản cũ đã phát hành. Không cần migration mới hoặc xóa cột cũ đang phục vụ API tương thích.

## 2026-12-24 — Quản lý khoản thu gửi xe thuộc nhà xe

- Yêu cầu mới thay giới hạn tạm bỏ qua nhà xe ở phase tiện ích trước: chuyển toàn bộ UI phát hành, công nợ, lịch sử và thống kê phí xe vào Quản lý nhà xe; tiện ích chỉ còn điện/nước/Internet.
- Đồng bộ vòng đời nháp → sửa/xóa → xác nhận phát hành trực tiếp với các module phí khác, giữ riêng cách xác định tiền theo xe đăng ký và đơn giá xe máy/ô tô. Không nhập tiền hộ thủ công hoặc dùng diện tích cho xe.
- Mở rộng parking_batches bằng V32, fee_id null là nháp. Khóa chung với đăng ký/duyệt/hủy và kiểm tra phiên bản để phát hành đúng dữ liệu đã xác nhận. Giữ ID nghĩa vụ/snapshot/thanh toán và điều chỉnh xe hiện hữu; category PARKING tách hiển thị, không di chuyển hoặc tạo lại giao dịch. [API](api/Parking_Billing_API.md).

## 2026-12-24 — Bỏ bước xem trước/phân bổ sau khi tạo nháp tiện ích

- Theo yêu cầu mới, người dùng tạo/sửa và nhập tiền cùng form, sau đó phát hành ngay từ danh sách. Giữ hộp xác nhận ngắn về dịch vụ/tháng/tổng tiền, không có bước nhập lại hoặc màn hình xem trước.
- issue đọc tiền đã lưu từ nguồn riêng tiện ích, không nhận số tiền từ client. draftVersion từ GET detail kiểm tra nhất quán dưới khóa nguồn trong transaction SERIALIZABLE, đồng thời tái sử dụng kiểm tra nghiệp vụ và chống phát hành trùng. Thay đổi ở phiên khác cần kiểm tra danh sách và xác nhận lại, không tự phát hành phiên bản mới.

## 2026-12-24 — Nhập tiền tại form và bỏ mã khoản thu tiện ích

- Theo yêu cầu bổ sung, đưa tiền theo hộ (VNĐ) vào ngay form tạo/sửa. Body Invoice nhận lines tùy chọn, metadata và tiền được lưu/rollback cùng transaction, vẫn giữ endpoint phân bổ riêng để sửa tiếp từ danh sách.
- Bỏ mã khỏi UI; reference chỉ là dữ liệu tương thích nội bộ, tự sinh khi thiếu ở POST và giữ mã cũ khi bỏ qua ở PUT. Không xóa cột/mã cũ hoặc sửa tên khoản đã phát hành. Nghĩa vụ mới lấy tên dịch vụ và tháng, không kèm mã.

## 2026-12-24 — Tiện ích theo từng dịch vụ, không đối chiếu hóa đơn nhà cung cấp

- Yêu cầu hiện tại: đồng bộ cách thao tác với phí nội bộ nhưng giữ xử lý tiền riêng. Mỗi đợt chỉ là ELECTRICITY, WATER hoặc INTERNET cho một tháng; giữ unique(service_type,period_month), không gộp ba dịch vụ hoặc áp dụng đơn giá diện tích.
- Theo trao đổi với chủ dự án (“bỏ cái nghiệp vụ đấy đi”, “riêng từng loại ... mỗi loại sẽ tạo khoản thu riêng”), bỏ nhập tổng hóa đơn và nghiệp vụ đối chiếu chênh lệch. Tổng đợt tính bằng số tiền các hộ của chính dịch vụ đó. total_amount hiện hữu được dùng làm tổng dẫn xuất; total gửi từ client cũ được bỏ qua. Dữ liệu đã có không bị sửa hàng loạt.
- Tiếp tục dùng utility_invoices/utility_lines riêng, không chuyển tiện ích sang FeeService AREA. utility_lines được lưu khi nháp để mở lại sau; đổi dịch vụ/tháng xóa phân bổ cũ trong cùng transaction với cập nhật, UI báo rõ để nhập lại. Nếu đụng kỳ thì rollback cả thay đổi và phân bổ.
- Preview trả số tiền thập phân chuỗi và fingerprint của thông tin/tiền từng hộ/phân bổ đã lưu. Publish bắt buộc X-Utility-Preview hợp lệ, tính lại dưới khóa invoice và transaction SERIALIZABLE; dữ liệu khác trả 409 để xem lại. Fingerprint chỉ kiểm tra phiên bản, không thay thế phân quyền.
- Khoản đã phát hành khóa sửa/xóa nguồn; điều chỉnh tiền từng hộ tiếp tục là luồng riêng có lý do/audit, không thấp hơn số đã đóng. Tổng hiển thị lấy từ nghĩa vụ hiệu lực để số cũ/điều chỉnh không lệch báo cáo.
- Không đổi schema/migration. Không chỉnh sửa luồng phát hành phí gửi xe, nhà xe hoặc phân loại phí gửi xe trong các trang dùng chung ở phase này.

## 2026-12-24 — Luồng tạo nháp và sửa kỳ phí nội bộ (thay thế luồng Lưu và xem trước)

- Yêu cầu hiện hành trên nhánh `fix/phi-noi-bo`: “Tạo bản nháp” chỉ lưu bản nháp rồi mở danh sách tại năm/tháng vừa tạo; xem trước và phát hành riêng từ danh sách. Danh sách lọc theo năm/tháng, không theo trạng thái nháp/còn hạn.
- Bản nháp phí nội bộ được đổi đầy đủ loại phí, tên, tháng thu, hạn đóng, giá và mô tả. Chỉ nhận loại bắt buộc AREA đang sử dụng; SERVICE giữ giới hạn giá hiện hữu. Không sửa loại phí trong danh mục từ form khoản thu.
- Sửa loại phí/tháng phải cập nhật fees, collection_periods và mandatory_fee_months trong một transaction READ_COMMITTED; khóa các loại phí theo ID trước khi khóa khoản thu, xác minh loại phí ban đầu chưa đổi. Xung đột kỳ trả 409 và rollback toàn bộ, không chiếm kỳ mới hoặc mất kỳ cũ. Khoản đã phát hành bị chặn sửa/xóa tại backend.
- Form cho handler xử lý thông báo hạn đóng trước tháng thu khi người dùng bấm tạo/sửa; các ràng buộc bắt buộc còn lại vẫn được kiểm tra qua reportValidity. Backend kiểm tra ngày trước khi ghi dữ liệu. Không tự sửa hoặc xóa dữ liệu cũ.

## 2026-12-24 — Quản lý nháp phí nội bộ và hạn đóng

- “Lưu và xem trước” tiếp tục lưu bản nháp, giữ ràng buộc duy nhất loại phí/tháng. Bản nháp phải truy cập được qua Danh sách khoản thu để sửa, xóa hoặc phát hành sau; chỉ phát hành mới tạo nghĩa vụ. Không tự xóa bản nháp khi đóng hộp thoại.
- Theo yêu cầu xử lý khoản tháng 3 nhưng hạn tháng 1: hạn đóng không được trước ngày đầu tháng thu. Áp dụng ở tạo, sửa và phát hành, kể cả bản nháp cũ; vẫn cho nhập kỳ lịch sử với hạn hợp lệ so với tháng thu để lập khoản thu bổ sung. Không tự điều chỉnh hạn đóng của dữ liệu cũ.
- Danh sách hộ dựa trên lượt cư trú theo tháng và diện tích snapshot hiện hữu. Mỗi lần mở xem trước truy vấn lại; nếu phát hành gặp 409 thì cập nhật dữ liệu và yêu cầu người dùng kiểm tra, xác nhận lại. Không tự phát hành với số tiền mới.
- Lọc công nợ theo đợt dùng collectionPeriodId hiện hữu, hiển thị thêm tên khoản thu/loại phí để phân biệt nhiều đợt cùng tháng. Số hộ chỉ dùng khi chọn một đợt: cộng incompleteCount của hai phạm vi ngày không giao nhau, có áp dụng các bộ lọc hiện tại; một nghĩa vụ duy nhất trên mỗi hộ/khoản thu.

## Yêu cầu hủy đăng ký xe theo tháng

- Cư dân gửi yêu cầu hủy cho xe của hộ, kể cả xe chưa đến tháng bắt đầu; Admin duyệt/từ chối. Không cho gửi trùng yêu cầu chờ của một xe. Đơn hủy mặc định từ tháng kế tiếp tháng gửi, tháng hiệu lực không tính phí xe đó.
- Admin chỉ duyệt khi tháng hiệu lực còn ở tương lai. Đơn quá hạn cần từ chối để cư dân gửi lại, tránh thay đổi phí tháng đang diễn ra. Giữ nguyên phí trước tháng hủy.
- Duyệt hủy và hiệu chỉnh các kỳ tương lai chưa thanh toán chạy trong cùng transaction với khóa dùng chung khi phát hành phí. Lưu snapshot số xe và audit STOP; chặn khi hóa đơn bị ảnh hưởng có thanh toán hiệu lực (kể cả một phần) hoặc yêu cầu xác nhận thanh toán đang chờ.
- Bảo toàn hóa đơn đã phát hành; khoản phí gửi xe giảm về 0 không xuất hiện trong danh sách đóng tiền của cư dân. Các xe khác vẫn được tính phí bình thường.
- Migration V31 thêm loại yêu cầu REGISTER/CANCEL; ngày lập đơn dùng created_at hiện có. Bảng cư dân bỏ cột hộ/căn hộ, bổ sung loại yêu cầu, ngày lập đơn; bảng Admin thể hiện cùng thông tin để xét duyệt.


## Tạm trú ngoài hộ và thống kê dân cư trên main

- Mang chức năng tạm trú ngoài hộ từ `v2.1.1` sang main bằng migration V30, giữ nguyên V28 đăng ký xe và V29 giới hạn đăng nhập. Người tạm trú lưu riêng, không tạo nhân khẩu; ngày cuối vẫn hiệu lực, sau đó trạng thái được tính là đã kết thúc.
- Database đã dùng V28 tạm trú của `v2.1.1` không nâng cấp trực tiếp theo chuỗi main vì trùng số phiên bản với V28 đăng ký xe; phải có kế hoạch chuyển dữ liệu riêng và giữ bản sao lưu.
- Chủ hộ ban đầu được tổng hợp theo tháng chuyển đến của lượt cư trú đầu; tháng giao khoảng lọc được tính do không biết ngày cụ thể. Không tạo sự kiện lịch sử giả; không đếm trùng người đã có sự kiện ADD. Dữ liệu lịch sử phụ thuộc chất lượng lượt cư trú đầu.

## Hợp nhất hai chuỗi migration

- Chuỗi V20–V28 của v2.1 đã được dùng trên cơ sở dữ liệu local; giữ nguyên tên và checksum các migration này. Migration account_login_attempts từ main được đánh số V29.
- Kiểm tra nâng cấp từ V28 lên V29 và database mới. Database từng chạy V20__account_login_attempts của main cũ thuộc một lịch sử Flyway khác; cần kế hoạch chuyển đổi riêng trước khi dùng bản hợp nhất, không tự sửa flyway_schema_history hoặc bật repair trên database đó. Không thay đổi database đang chạy local trong thao tác merge.


## Bảo vệ đăng nhập và cấu hình HTTPS — 2026-12-17

- Tối đa năm lần thử mỗi cửa sổ 15 phút. Tài khoản đã đăng ký dùng bộ đếm trên hàng `users` trong MySQL với khóa hàng, dùng chung giữa các backend trỏ tới cùng DB. Chỉ số chưa đăng ký dùng tối đa 10.000 mục RAM mỗi tiến trình và giải phóng mục hết hạn. Đăng nhập thành công đặt lại cửa sổ tài khoản, hết lượt trả HTTP 429 và giữ trạng thái do Admin quản lý. Chính sách ingress và hành vi nhiều replica chưa được xác minh ở staging.
- Môi trường HTTPS bật `apartments,production`. Profile production dùng cookie Secure, tắt Swagger/OpenAPI và chặn bootstrap demo. Cấu hình phiên chỉ nhận cookie.

## Thay tài khoản đại diện đã dừng

- Cho phép cấp tài khoản cư dân thay thế khi tài khoản đại diện cũ đã LOCKED. Chuyển liên kết đại diện hiện tại trong cùng transaction; giữ tài khoản cũ bị khóa và vai trò. Tạo thất bại khôi phục liên kết cũ. Tên đăng nhập và điện thoại vẫn phải duy nhất.

## Admin cấp tài khoản

- Thay đăng ký công khai/chờ duyệt bằng Admin tạo tài khoản ACTIVE với duy nhất MANAGER hoặc RESIDENT; không cấp ADMIN qua biểu mẫu này.
- Cư dân phải gắn một hộ đang hoạt động, tuân thủ ràng buộc một tài khoản đại diện/hộ hiện có. Khóa hộ và tạo người dùng, cấp vai trò, gắn hộ trong cùng transaction; tên đăng nhập/điện thoại được kiểm tra trùng ở database.
- Tách hai danh sách tài khoản theo tính chất sử dụng; giữ quyền chỉ Admin quản lý tài khoản. Tài khoản cũ không tự thay trạng thái hoặc liên kết.


## Đăng ký phương tiện qua xét duyệt

- Yêu cầu gắn với hộ từ tài khoản cư dân; thông tin hộ không nhận từ client. Tháng bắt đầu tối thiểu tháng kế tiếp lúc gửi. Admin duyệt khi tháng đăng ký chưa qua; yêu cầu chờ không giữ chỗ và chưa phát sinh phí. Khi duyệt, khóa dữ liệu nhà xe để kiểm tra sức chứa và tạo phương tiện một lần.

## CCCD của chủ hộ mới

- Khi đổi chủ hộ, thành viên được chọn phải có CCCD. Nếu chưa khai báo, nhận CCCD trong cùng lệnh đổi chủ hộ; không thay CCCD đã có qua nghiệp vụ này. DTO nhân khẩu chỉ trả cờ đã khai báo để biểu mẫu xác định trường bắt buộc.

## Tháng cư trú căn hộ

- Một lượt cư trú bao gồm tháng chuyển đến và kết thúc trước tháng chuyển đi; các lượt cùng căn không được chồng lấn. Phí bắt buộc mới tham chiếu lượt cư trú của tháng thu và giữ snapshot khi phát hành.

## Trạng thái căn hộ theo hộ gia đình

- Căn hộ có hộ gia đình hoạt động được tính là đang được sử dụng; không có hộ hoạt động được tính là còn trống, trừ khi căn ở trạng thái bảo trì. Chỉ chuyển căn trống sang bảo trì và có thể mở lại thành căn trống.
- Số căn, tầng và diện tích được cập nhật khi căn còn trống; kiểm tra trạng thái và phiên bản trong transaction. Trạng thái `INACTIVE` trước đây được chuyển thành bảo trì.

## Thống kê tài chính hợp nhất — 2026-12-12

- Một trang thống kê dùng chung bộ lọc tính chất, loại phí/kỳ hoặc đợt đóng góp và hộ gia đình. Chọn hộ trực tiếp để đổi phạm vi tổng hợp và xem giao dịch của mỗi khoản. Đóng góp tự nguyện chỉ có số tiền đã thu.
- Phần dòng tiền có khoảng ngày riêng, tính theo ngày ghi nhận tại Việt Nam. Tổng hợp và bảng chi tiết phản ánh tất cả phát sinh của khoản thu đã chọn. API thời gian giữ mặc định bắt buộc cho client cũ. Hai báo cáo Excel dùng bộ lọc chung và hỗ trợ hộ gia đình.

## Đóng góp tự nguyện tạo và phát hành ngay — 2026-12-12

- Thay quy trình nháp/sắp diễn ra theo yêu cầu mới: đợt tự nguyện mới luôn có starts_on là ngày hiện tại ở Việt Nam, ends_on phải sau ngày này và published=true ngay khi tạo. Không nhận startsOn do client chọn. Do trường hạn là ngày, UI chọn từ ngày mai; nhận tiền đến hết ngày kết thúc.
- Tạo kỳ và khoản đã phát hành trong một transaction tại FeeService, tránh hai request tạo rồi phát hành. Không phát sinh household_fees. Không sửa hoặc xóa dữ liệu nháp, đợt tương lai hay giao dịch cũ; chúng không thuộc trang đang diễn ra. API phát hành cũ giữ tương thích dữ liệu trước thay đổi, không phải bước trong luồng tạo mới.
- Ghi nhận là biểu mẫu chính; đợt đang diễn ra/tổng tiền và lịch sử theo đợt là popup. Giữ ledger, quy tắc ghi nhận, chống lặp và báo cáo hiện hữu.

## Hai trang quản lý khoản thu và thời hạn đóng góp — 2026-12-11

- Cập nhật theo phản hồi: Phí bắt buộc chỉ có nội dung công nợ/ghi nhận trên trang. Đợt thu còn hạn và lịch sử giao dịch là popup; danh sách đợt thu chỉ gồm khoản bắt buộc đã phát hành có hạn đóng >= hôm nay, không có phạm vi Tất cả/Bản nháp hoặc tìm kiếm. Tạo khoản mới chuyển ngay sang dự tính và xác nhận phát hành. Chủ dự án xác nhận không cần nơi truy cập lại bản nháp; không tự xóa bản ghi khi hủy/đóng trước phát hành. Lịch sử dùng một dialog cho danh sách, chi tiết, biên nhận và điều chỉnh/hủy, giữ API và các quy tắc tài chính hiện hữu.

- Theo kế hoạch được chủ dự án duyệt, Quản lý khoản thu là nhóm điều hướng, không có trang riêng. Phí bắt buộc kết hợp cấu hình/phát hành theo tháng với thanh toán và công nợ cũ; Đóng góp tự nguyện quản lý tạo/phát hành, đợt đang diễn ra, tổng tiền và lịch sử, chỉ cung cấp xem và ghi nhận mới.
- Đợt tự nguyện đang diễn ra phải đã phát hành và có `starts_on <= hôm nay <= ends_on` theo Asia/Ho_Chi_Minh. Tạo mới bắt buộc đủ hai ngày hợp lệ; nhận tiền ngoài khoảng bị từ chối tại service dùng chung, kể cả client cũ. Replay cùng actor/key/nội dung của giao dịch đã thành công vẫn trả kết quả sau khi hết hạn.
- Lịch sử tại trang đóng góp lọc theo thời hạn của đợt trước phân trang; đợt hết hạn và giao dịch của nó không bị xóa, báo cáo/lịch sử chung vẫn đọc được. Tổng đã nhận cộng giá trị giao dịch hiệu lực, loại giao dịch hủy; không tạo nghĩa vụ bắt buộc. Không tạo ledger hay migration mới. Các API điều chỉnh/hủy cũ vẫn phục vụ truy vết tài chính, không thêm thao tác này vào trang tự nguyện.
- Đợt tự nguyện cũ thiếu ngày không được coi là đang diễn ra hoặc nhận thêm tiền; giữ nguyên dữ liệu lịch sử. Nháp và đợt đã phát hành chưa đến ngày bắt đầu có khu vực quản lý riêng.

## Popup chi tiết hộ một lớp — 2026-12-11

- Theo lựa chọn của chủ dự án, chi tiết hộ sử dụng một dialog; thêm/sửa nhân khẩu, thêm nhân khẩu hộ nháp và xác nhận ngưng hộ là các màn hình nội dung bên trong. Không xếp chồng các popup.
- Quay lại giữ bộ lọc/phân trang/vị trí danh sách; đóng trả focus về nút Quản lý. Escape tại biểu mẫu quay về chi tiết; Escape tại chi tiết đóng popup. Khóa điều hướng khi đang gửi yêu cầu, giữ API và các quy tắc nghiệp vụ hiện có.


## Hạn đóng và phạm vi trang công nợ — 2026-12-11

- Theo yêu cầu chủ dự án: danh sách chính gồm mọi khoản phí bắt buộc đã phát hành chưa quá hạn đóng đã đặt, không giới hạn kỳ tháng. Đúng ngày hạn vẫn còn hạn; so sánh ngày theo Asia/Ho_Chi_Minh.
- Trễ hạn chỉ khi đã qua hạn và còn thiếu tiền; khoản nộp một phần vẫn trễ hạn, khoản nộp đủ không còn trong bảng trễ hạn. Không tự đổi trạng thái giao dịch hoặc nghĩa vụ; đây là phân loại khi truy vấn.
- Trang Thu phí bắt buộc và công nợ nêu rõ phạm vi, lịch sử trên trang lọc nguồn bắt buộc. Đóng góp tự nguyện được quản lý ở trang khác, không tạo công nợ; không triển khai thêm chức năng đóng góp trong đợt này.


## Tích hợp schema Sprint 03–05 — 2026-12-11

- Giữ nguyên V1–V16 trên `sprint03`; chuyển migration thanh toán từ nhánh Sprint 04/05 cũ sang V17 (payments), V18 (adjustments), V19 (voluntary sources), không đổi nội dung SQL. Đây là chuỗi phiên bản dùng sau tích hợp; các số V16–V18 trong báo cáo lịch sử Sprint 04/05 là số cũ.
- Chủ dự án cho phép bỏ dữ liệu hiện có. Database có lịch sử Sprint 04/05 cũ cần dùng database phát triển mới; không sửa lịch sử Flyway hoặc tự động xóa database. Database Sprint 03 V16 nâng cấp bình thường.
- Giữ UI, modal và hợp đồng tạo khoản thu của Sprint 03 mới; thêm phát hành đóng góp bằng dialog ứng dụng và danh sách nghĩa vụ rỗng. Đóng góp không tạo công nợ; chức năng thanh toán và thống kê dùng chung dữ liệu Sprint 04/05.


## Skill và chuẩn UI/UX — 2026-12-11

- Theo yêu cầu chủ dự án, lưu skill tại `.agents/skills` để chia sẻ qua repository. UI UX Pro Max là nguồn tham khảo; BlueMoon UI consistency và hướng dẫn thiết kế dự án xác định quy tắc áp dụng.
- UI UX Pro Max được lấy từ `nextlevelbuilder/ui-ux-pro-max-skill`, commit `95b29e8302d486bb41278b3e0d3602637d7e059a`, thư mục `.claude/skills/ui-ux-pro-max`; giữ kèm giấy phép MIT. Khi cập nhật phải review thay đổi và chạy lại script tra cứu, không tự cập nhật theo main.
- Chuẩn hóa typography, spacing, modal giữa viewport và thông báo bằng component ứng dụng theo mục 6 hướng dẫn UI/UX. Chỉ thay UI khi có công việc tương ứng; việc cài skill không tự thay đổi giao diện hiện hữu.

## Đợt đóng góp tự nguyện và loại phí — 2026-12-10

- Loại phí mới là khoản bắt buộc theo diện tích, có mã do backend sinh. Đợt đóng góp tự nguyện được tạo trực tiếp từ khoản thu, không yêu cầu người dùng cấu hình loại phí.
- Để giữ liên kết và lịch sử trong schema hiện tại, V16 thêm một loại nội bộ cố định cho đợt mới; các loại và khoản tự nguyện cũ được giữ. Đợt tự nguyện không tạo công nợ bắt buộc.

> Cập nhật 2026-12-10: quyết định hai vai trò bên dưới thay thế các mô tả ba vai trò trong lịch sử tài liệu.

## Sprint 05 — Nguồn đóng góp tự nguyện và độ chính xác báo cáo

- **Ngày:** 2026-12-11. **Phạm vi:** hoàn thiện các phụ thuộc cần thiết cho S05-T08/T16 theo yêu cầu hoàn thành Sprint 05, giữ thay đổi local, không commit.
- **Quyết định:** V18 mở rộng sổ `payments` hiện có. Một giao dịch có đúng một nguồn: `household_fee_id` của nghĩa vụ bắt buộc, hoặc cặp `voluntary_fee_id`/`voluntary_household_id` của đóng góp tự nguyện. FK RESTRICT và CHECK bảo vệ liên kết; không tạo `household_fees` hoặc công nợ cho đóng góp.
- Phát hành đợt tự nguyện với danh sách nghĩa vụ rỗng, khóa sửa/xóa sau phát hành. Payment Service chung ghi nhận, chống trùng theo actor/key, điều chỉnh và hủy cùng audit V17; số tiền luôn dùng `BigDecimal`/`DECIMAL`. Quyết định này thay thế giới hạn nguồn dữ liệu tự nguyện trong các mục Sprint 04/05 bên dưới.
- Thống kê theo khoản thu cộng tiền đóng góp thực; số hộ đã góp đếm distinct theo từng đợt. Công nợ và Dashboard tài chính bắt buộc không cộng khoản tự nguyện. Báo cáo theo hộ có lịch sử/tổng đóng góp riêng; giao dịch hủy giữ trong lịch sử nhưng loại khỏi tổng và Excel.
- Ngày thu tiền dùng lịch Việt Nam (UTC+7), dữ liệu thời điểm lưu UTC và trả ISO có `Z`. Excel lưu tiền dạng chuỗi thập phân chính xác để tránh giới hạn 15 chữ số của số Excel; không chuyển tiền sang `double`. Mỗi nhân khẩu xuất một hàng với hồ sơ cư trú đang hiệu lực; ngày lọc chỉ áp dụng biến động.
- Báo cáo và bằng chứng nghiệm thu local: [Sprint 05 Acceptance](planning/sprints/Sprint_05_Acceptance_Report.md). Trạng thái review/merge/GitHub tách khỏi kết quả kiểm thử local.

## Sprint 05 — Xuất báo cáo Excel

- **Ngày:** 2026-12-10. **Trạng thái:** IMPLEMENTED — NOT TESTED.
- **Quyết định:** Dùng Apache POI `poi-ooxml` để tạo `.xlsx` chung; công nợ xuất từ cùng nghĩa vụ/payment hiện có, nhân khẩu xuất dữ liệu được phép xem nhưng không kèm CCCD/giấy tờ hoặc JSON audit.
- **Hệ quả:** Endpoint `/api/statistics/reports/**` bảo vệ bởi quyền `ADMIN`/`MANAGER`, bám bộ lọc tương ứng và loại chuỗi công thức nguy hiểm. Khoản đóng góp tự nguyện không có nguồn giao dịch theo hộ nên sheet báo cáo được trả rỗng kèm ghi chú, không suy diễn số tiền. Xem [API xuất Excel](api/Sprint_05_Excel_Export_API.md) và [báo cáo Phase 05](planning/sprints/Sprint_05_Phase_05_Report.md).

## Sprint 05 — Nhóm tuổi thống kê dân cư

- **Ngày:** 2026-12-10. **Trạng thái:** IMPLEMENTED — NOT TESTED.
- **Quyết định:** Tuổi tính theo số năm tròn tại ngày thống kê (`Asia/Ho_Chi_Minh`); nhóm mặc định là `0-17`, `18-59`, `60+`. Cấu hình qua `bluemoon.statistics.resident.age-bands`; các nhóm phải liên tục từ 0, không chồng lấn và kết thúc bằng nhóm tuổi mở.
- **Hệ quả:** Số tuổi phản ánh ảnh chụp hiện tại, không bị lọc theo ngày biến động. Bộ lọc thời gian chỉ áp dụng `resident_changes.effective_on`. Không lưu thêm dữ liệu hoặc thay đổi nghiệp vụ Sprint 02. Xem [API](api/Sprint_05_Resident_Statistics_API.md) và [báo cáo Phase 03](planning/sprints/Sprint_05_Phase_03_Report.md).

## Sprint 04 — Biên nhận thanh toán Phase 05

- **Ngày:** 2026-12-10. **Trạng thái:** IMPLEMENTED — NOT TESTED.
- **Quyết định:** Dùng dữ liệu giao dịch thật từ API lịch sử hiện có để xem trước/in trên trình duyệt; không tạo bảng, migration hoặc API riêng cho biên nhận. Bản in chỉ chứa mẫu biên nhận, không chứa màn hình lịch sử.
- **Hệ quả:** Biên nhận hiển thị trạng thái và số tiền hiệu lực; giao dịch đã điều chỉnh kèm số tiền ban đầu. Giao dịch đã hủy được đánh dấu không có giá trị xác nhận thanh toán và bị chặn in. Mẫu này không thay thế thông báo thu phí Sprint 03. Xem [API thanh toán Sprint 04](api/Sprint_04_Payment_API.md) và [báo cáo Phase 05](planning/sprints/Sprint_04_Phase_05_Report.md).

## Sprint 04 — Điều chỉnh giao dịch Phase 04

- **Ngày:** 2026-12-10. **Trạng thái:** IMPLEMENTED — NOT TESTED.
- **Quyết định:** Giao dịch thanh toán không bị xóa cứng. V17 lưu `original_amount` và trạng thái hiệu lực `ACTIVE/ADJUSTED/CANCELLED`; điều chỉnh thay số tiền hiệu lực trên row gốc và hủy đặt số tiền hiệu lực bằng 0/cờ hủy.
- **Hệ quả:** Payment Service khóa nghĩa vụ và giao dịch trong transaction, kiểm tra điều chỉnh không vượt nghĩa vụ gốc, chặn hủy trùng và loại giao dịch hủy khỏi tổng đã đóng. `payment_adjustments` lưu action, lý do, người thực hiện, thời gian và JSON before/after. Giao diện chi tiết bắt buộc lý do khi điều chỉnh/hủy. Không thay đổi `household_fees.amount`, không tạo công nợ cho khoản tự nguyện và không sửa nghiệp vụ điều chỉnh khoản thu Sprint 03.

## Sprint 04 — Lịch sử thanh toán Phase 03

- **Ngày:** 2026-12-10. **Trạng thái:** IMPLEMENTED — NOT TESTED.
- **Quyết định:** Lịch sử là truy vấn đọc trên bảng `payments` và các quan hệ nghĩa vụ/hộ/khoản thu hiện có; không thêm migration hoặc thay đổi giao dịch tài chính. Bộ lọc hạn chế theo ngày, hộ và khoản thu; danh sách hỗ trợ phân trang và sắp xếp whitelist. Chi tiết giao dịch trả thêm người ghi nhận có sẵn trong `recorded_by/users`.
- **Hệ quả:** Không xóa, điều chỉnh hay hủy giao dịch trong Phase này. Giao diện chỉ xem/tra cứu, không biên nhận/in. Hợp đồng chi tiết tại [API thanh toán Sprint 04](api/Sprint_04_Payment_API.md).

## Sprint 04 — Ghi nhận thanh toán Phase 01

- **Ngày:** 2026-12-10. **Trạng thái:** Đã triển khai code trên `feature/sprint-04`, chưa kiểm thử.
- **Quyết định:** Giao dịch tham chiếu `household_fees` làm nguồn duy nhất của số tiền phải thu; mỗi request dùng UUID `Idempotency-Key` duy nhất theo actor, lưu hash payload chuẩn hóa và không xóa cứng giao dịch. Khóa hàng nghĩa vụ, tính lại phần còn thiếu và ghi khoản nộp trong transaction `READ_COMMITTED`; không cho vượt số còn thiếu của khoản bắt buộc.
- **Hệ quả:** Mọi loại phí bắt buộc được xử lý qua cùng luồng, không hard-code mã loại phí. Đóng góp tự nguyện chưa được mở vì Sprint 03 hiện không tạo `household_fees` cho khoản đó; cần bổ sung dependency qua thay đổi riêng đã thống nhất, không sửa lén nghiệp vụ cũ. Hợp đồng tại [API Sprint 04](api/Sprint_04_Payment_API.md).

## Hai vai trò hệ thống

- **Ngày:** 2026-12-10. **Trạng thái:** Yêu cầu mới của chủ dự án.
- **Quyết định:** Chỉ hỗ trợ `ADMIN` (Admin) và `MANAGER` (Quản trị viên). Các nghiệp vụ thu phí, đóng góp, thanh toán và thống kê dành cho Quản trị viên; quản lý tài khoản vẫn dành cho Admin.
- **Chuyển đổi:** Migration V13 chuyển tài khoản Kế toán cũ sang `MANAGER`, giữ vai trò khác và vô hiệu phiên cũ. Các báo cáo lịch sử giữ nguyên bối cảnh tại thời điểm lập.

## Tạo hộ cùng chủ hộ

- **Bổ sung 2026-12-10:** Mã hộ sinh theo thứ tự `H0001`, `H0002`, ...; bộ đếm khóa theo giao dịch và tăng không tái sử dụng sau khi xóa hộ. Bỏ qua mã trùng dữ liệu đã có, không sửa mã cũ qua migration.

- **Ngày:** 2026-12-10. **Trạng thái:** đang phát triển, chờ review.
- Mã hộ mới sinh ở backend, giữ mã hiện có; CCCD chủ hộ là bắt buộc khi tạo hộ mới. Các luồng quản lý nhân khẩu khác và dữ liệu cũ không bị thay đổi.
- Tạo hộ mới và chủ hộ trong cùng giao dịch, sau đó hộ ở trạng thái hoạt động. Mỗi căn hộ chỉ có một hộ hoạt động; nhân khẩu bổ sung dùng luồng biến động để lưu lịch sử.
- Không tạo hộ nháp mới qua API; vẫn giữ khả năng xử lý hộ nháp cũ. Khi cả hộ chuyển đi, ngừng hộ và các thành viên đang cư trú trong một giao dịch, ghi lịch sử từng người; hồ sơ cư trú chưa kết thúc cần được xử lý trước. Cần cập nhật các client, kiểm thử cũ theo hợp đồng API mới.

Ghi các quyết định kiến trúc hoặc nghiệp vụ có ảnh hưởng lâu dài. Với mỗi quyết định mới, nêu ngày, trạng thái, bối cảnh, lựa chọn và hệ quả; dẫn Issue/PR hoặc tài liệu liên quan nếu có. Khi thay thế một quyết định, giữ lại lịch sử và liên kết đến quyết định mới.

## Số căn hộ và giới hạn dữ liệu

- **Ngày ghi nhận:** 2026-12-10
- **Trạng thái:** Đang thực hiện trên nhánh tích hợp, chờ kiểm thử và review.
- **Quyết định:** Dùng số căn hộ duy nhất làm định danh hiển thị và tra cứu, tạo mã nội bộ tự động; tầng 6–30, diện tích 40–350 m².
- **Hệ quả:** Giữ khóa ID và liên kết hộ gia đình. V11 không xóa dữ liệu: dữ liệu cũ ngoài giới hạn phải được xử lý trước migration, căn hộ cũ hợp lệ cần bổ sung số sau nâng cấp.

## Thứ tự migration khi tích hợp Sprint 1 và Sprint 2

- **Ngày ghi nhận:** 2026-12-10
- **Trạng thái:** Đề xuất trên nhánh tích hợp, chờ review.
- **Bối cảnh:** Nhánh Sprint 1 dùng V4 cho số điện thoại; `main` đã dùng V4–V9 cho căn hộ và cư dân.
- **Quyết định:** Giữ nguyên các migration V4–V9 của `main`, đưa thay đổi số điện thoại vào V10 và luôn nạp hai thư mục migration theo cùng thứ tự.
- **Hệ quả:** Có thể kiểm thử database sạch và nâng cấp từ chuỗi của `main`. Database đã áp dụng V4 số điện thoại không dùng chung lịch sử Flyway và cần kế hoạch chuyển dữ liệu riêng; không tự sửa lịch sử, xóa dữ liệu hay chạy repair.

## Định danh và bảo vệ mật khẩu đăng ký

- **Ngày ghi nhận:** 2026-12-09
- **Trạng thái:** Đề xuất trong nhánh US01, chờ review.
- **Bối cảnh:** Tên đăng nhập phải duy nhất và tài khoản đăng ký chưa được cấp quyền.
- **Quyết định:** Chuẩn hóa tên đăng nhập ASCII thành chữ thường trước khi lưu, dùng ràng buộc duy nhất trong database; lưu mật khẩu bằng BCrypt, giới hạn đầu vào 72 byte UTF-8; tài khoản mới ở trạng thái `PENDING` và không có vai trò.
- **Hệ quả:** Đăng nhập và quản trị tài khoản ở các task sau cần dùng cùng quy tắc chuẩn hóa, kiểm tra trạng thái và vai trò. Xem [#11](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/11), [#12](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/12) và [#14](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/14).

## Phiên đăng nhập và vai trò tài khoản

- **Ngày ghi nhận:** 2026-12-09
- **Trạng thái:** Đề xuất trong nhánh US02–US04, chờ review.
- **Bối cảnh:** Cần kiểm soát tài khoản chờ duyệt, khóa và phân quyền ở backend.
- **Quyết định:** Dùng phiên phía server, cookie HttpOnly/SameSite và CSRF token; kiểm tra trạng thái, phiên bản xác thực và vai trò trong database mỗi yêu cầu. Ba vai trò khởi đầu là ADMIN, ACCOUNTANT, MANAGER; chỉ ADMIN quản lý tài khoản. Không tạo tài khoản hoặc mật khẩu mặc định.
- **Hệ quả:** Thay mật khẩu hoặc vai trò/trạng thái thu hồi phiên cũ. Từng module cần thống nhất quyền nghiệp vụ trước khi mở API; vận hành cần HTTPS, cookie Secure và quy trình tạo Admin đầu tiên được phê duyệt.

## Phạm vi v1.0 và hướng mở rộng

- **Ngày ghi nhận:** 2026-12-09
- **Trạng thái:** Đã xác lập trong kế hoạch phát hành.
- **Bối cảnh:** BlueMoon cần quản lý dân cư, khoản thu và thanh toán, đồng thời có nhu cầu mở rộng loại phí trong tương lai.
- **Quyết định:** Xây dựng v1.0 theo modular monolith với Spring Boot, React và MySQL; tách quy tắc tính phí khỏi thanh toán chung. Phí gửi xe, điện, nước và Internet thuộc v2.0.
- **Hệ quả:** V1.0 cần các điểm mở rộng phù hợp nhưng không triển khai trước tính năng hoặc bảng nghiệp vụ v2.0. Chi tiết xem [kế hoạch phát hành](planning/Release_Plan_v1.0.md).

## Theo dõi công việc nhóm

- **Ngày ghi nhận:** 2026-12-09
- **Trạng thái:** Đã thống nhất; chờ thiết lập công cụ.
- **Bối cảnh:** Nhiều thành viên và agent cần tránh nhận trùng hoặc bỏ sót công việc.
- **Quyết định:** Dùng GitHub Issues/Projects để phân công và theo dõi tiến độ; `STATE.md` chỉ tóm tắt hiện trạng và dẫn liên kết liên quan.
- **Hệ quả:** Nhóm cần thiết lập và duy trì Issue/Project; trạng thái trong tài liệu không thay thế việc kiểm tra công việc thực tế.

## Công nghệ nền tảng ban đầu

- **Ngày ghi nhận:** 2026-12-09
- **Trạng thái:** Áp dụng cho khung dự án ban đầu.
- **Bối cảnh:** Cần thống nhất công cụ khởi tạo và môi trường kiểm tra giữa các thành viên.
- **Quyết định:** Dùng Java 25, Spring Boot 4.0.10 và Maven Wrapper cho backend; Node.js 24, React, TypeScript và Vite cho frontend; MySQL 8.4 và Flyway cho dữ liệu.
- **Hệ quả:** Thành viên và CI cần các phiên bản môi trường tương ứng; cập nhật phiên bản và kiểm thử tương thích khi nhóm thay đổi nền tảng.

## US05 — Quy tắc căn hộ và tích hợp có điều kiện

- **Ngày ghi nhận:** 2026-12-09.
- **Trạng thái:** Người dùng đã chấp thuận phần US05 và kế hoạch cô lập trong phiên triển khai; chưa xác nhận thay nhóm các contract S01/S03 ngoài phạm vi này. Chưa có commit/PR mới theo yêu cầu người dùng.
- **Quyết định:** Mã căn hộ trim/uppercase ASCII, 1–32 ký tự chữ/số/gạch ngang, bất biến; tầng 1–100; area DECIMAL(10,2) dương; xóa bằng vô hiệu hóa và giữ mã/ID. API `/api/apartments`, ID/area JSON chuỗi, kiểm version khi ghi. Chi tiết tại [báo cáo US05](planning/sprints/Sprint_02_US05_Report.md).
- **Hệ quả:** V4 được đặt ngoài location Flyway mặc định; profile apartments chỉ dùng sau khi V2/V3 thật được đồng bộ. Entity/repository căn hộ được đăng ký có điều kiện, default API không có mapping; bật API cần adapter ApartmentAccess thật của S01. Giả lập quyền/CSRF/schema S01 chỉ trong test source và DB test riêng. Trước merge cần đối chiếu lại registry Flyway/PR đang mở; không dùng outOfOrder hoặc sửa migration cũ.
- **Giới hạn:** Kiểm thử cô lập PASS không thay I01/auth integration thật; hộ/nhân khẩu, số hộ/căn, quyền PII và contract tính phí chưa được quyết định tại đây.

## I01 — Quyền cư dân và profile tích hợp Sprint 1/2

- **Ngày:** 2026-12-09.
- **Trạng thái:** Người dùng xác nhận trực tiếp trong phiên sửa tích hợp: ADMIN/MANAGER được đọc/ghi căn hộ, hộ gia đình và nhân khẩu; ACCOUNTANT bị từ chối. Không suy rộng quyền sang module khác.
- **Quyết định:** Adapter `account.ResidentAccessAdapter` triển khai port `resident.api.ApartmentAccess`, dùng Authentication do `SessionAccountFilter` của Sprint 1 cung cấp. Filter tiếp tục kiểm tra ACTIVE, auth_version và vai trò hiện tại từ DB mỗi request; adapter không tạo tài khoản, không nhận vai trò từ header/client và không triển khai lại đăng nhập. Cả interceptor và service dùng port này. Session cookie cùng origin và CSRF giữ nguyên.
- **Cấu hình:** Profile `apartments` bật cả cờ API và dữ liệu, dùng migration production V1–V7 từ hai location hiện có. Default vẫn đóng resident. Giữ EntityScan/EnableJpaRepositories riêng cho resident; bỏ guard kiểm tra file S01 chỉ dành cho giai đoạn chưa merge. Flyway validate và Hibernate validate tiếp tục bắt lỗi schema. Không sửa migration đã áp dụng. Loại bỏ auto-config tài khoản in-memory mặc định không được sử dụng; giữ SecurityFilterChain tài khoản thật.
- **Frontend:** Điều hướng resident theo quyền trong App hiện có, chung request client gửi cookie và CSRF, trả về login khi nhận 401; 403 giữ phiên và hiển thị lỗi. API tài khoản giữ nguyên response 200 body rỗng.
- **Hệ quả:** Cập nhật phần fail-closed chờ adapter trong quyết định US05 ở trên: adapter thật nay đã có; không dùng test-only authorization hoặc fixture V2/V3 cho runtime/regression. Phạm vi chỉ các chức năng đã triển khai, không mở task mới của Sprint 2. Xem [báo cáo tích hợp](planning/sprints/Sprint_02_Integration_Report.md).
## Sprint 02 — Cư trú, biến động và bảo toàn lịch sử

- **Ngày:** 2026-12-09. **Trạng thái:** đã triển khai trong phạm vi 11 task người dùng yêu cầu trên feature/sprint-02; chờ review, chưa commit/merge.
- **Phạm vi:** dùng phương án D05/D06: ngày biến động chỉ hôm nay theo Asia/Ho_Chi_Minh; cư trú dành cho nhân khẩu/hộ ACTIVE đã tồn tại; khoảng ngày đóng hai đầu, end NULL vô hạn, cấm overlap mọi loại; xử lý hồ sơ hiện tại/tương lai trước khi chuyển người. Tách một phần hộ, chủ hộ hai bên thuộc đúng tập thành viên sau tách. Không xây temporal billing hoặc chức năng v2.0.
- **Schema:** V8 residence_records, V9 resident_changes sau production V1–V7. Không sửa migration cũ; FK users thật, RESTRICT, snapshot membership tối thiểu không CCCD/DOB; history immutable, không có API sửa/xóa. Phiên bản đăng ký tại tài liệu repository; chưa cập nhật registry/Issue trên GitHub.
- **Transaction:** khóa apartment theo ID → household theo ID → resident theo ID → record. READ_COMMITTED cho cư trú/biến động: MySQL REPEATABLE_READ đã gây đọc snapshot overlap cũ sau khi chờ khóa; phát hiện và sửa bằng test cạnh tranh. Khi tách chủ hộ cũ, flush FK chủ hộ nguồn mới trước khi đổi resident.household_id.
- **Chống lặp:** Idempotency-Key UUID; hash DTO chuẩn hóa + actor. Unique command_key chỉ ở dòng audit đầu operation, race ở bất kỳ hộ nào rollback toàn transaction rồi replay trong transaction mới. UI giữ request/key khi mất response; expectedVersions map household:ID/resident:ID lấy từ dữ liệu đang hiển thị, không nhận actor từ client.
- **Tích hợp:** account cung cấp AuthenticatedActor (ID thật và tên theo batch), giữ session/CSRF/RBAC. ADMIN/MANAGER quản lý cư dân, ACCOUNTANT bị từ chối; không thêm dependency. Bỏ identityNumber khi sửa giữ CCCD cũ; thay/xóa phải tường minh, không trả giấy tờ qua DTO và tắt logger SQL constraint có thể lộ giá trị.
- **Hệ quả:** hồ sơ kết thúc hôm nay còn ACTIVE hết ngày; không gia hạn/kết thúc tương lai hoặc sửa hồ sơ đã hủy/kết thúc. Không tách toàn bộ hộ/chuyển chủ hộ qua CRUD. D10/hợp đồng đọc Sprint 3 cần thống nhất riêng. [API](api/Sprint_02_Resident_API.md), [báo cáo bàn giao](planning/sprints/Sprint_02_Remaining_Report.md).
