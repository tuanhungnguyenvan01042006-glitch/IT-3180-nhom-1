# Trạng thái dự án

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

- Review US01–US04, kiểm thử luồng giao diện trên trình duyệt và migration V2/V3 với MySQL từ schema sạch và phiên bản trước; thống nhất quyền cho các module nghiệp vụ và quy trình bootstrap Admin trước khi vận hành.
- Cấp quyền Project, thống nhất thành viên theo kế hoạch phân công và gán issue cho nhóm; xác minh khởi động cục bộ với MySQL khi môi trường sẵn sàng.
- Xem [backlog Sprint 01](planning/sprints/Sprint_01_Backlog.md) để triển khai EP02 và kiểm thử chung.
