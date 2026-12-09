# Trạng thái dự án

Cập nhật lần cuối: 2026-12-09.

Đây là bản tóm tắt phục vụ bàn giao, không thay thế GitHub Issues/Projects để phân công và theo dõi tiến độ. Kiểm tra trạng thái thực tế và Issue/Project trước khi bắt đầu công việc.

## Hiện có

- Kế hoạch phát hành v1.0 và hướng dẫn agent tại thư mục gốc.
- Bộ tài liệu giới thiệu, phối hợp, thay đổi và quyết định dự án.
- Backlog riêng cho cả sáu sprint trong `docs/planning/sprints`, dựa trên kế hoạch phát hành; các ô chưa đánh dấu không khẳng định trạng thái thực tế.
- Đã liên kết remote `origin` và đẩy commit đầu tiên lên nhánh `main` của [repository GitHub của nhóm](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1). Repository là public. Đã tạo khung backend Spring Boot, frontend React, cấu hình MySQL/Flyway và workflow CI ban đầu.
- Đã có tài liệu yêu cầu, use case, kiến trúc và thiết kế ERD logic trong `docs/planning`; các chi tiết còn mở sẽ được chốt theo từng user story.
- Có [kế hoạch phân công đề xuất cho bốn người](planning/Ke_Hoach_Cong_Viec_4_Nguoi.md); chưa ánh xạ nhãn Người 1–4 sang thành viên hoặc cập nhật phân công trên GitHub.
- Có [quy tắc làm việc chung](QUY_TAC_LAM_VIEC_NHOM.md) cho thành viên và agent; nhóm cần áp dụng khi nhận và bàn giao task.

## Đang thực hiện

- **US05 — Quản lý căn hộ:** T01 → T02 → T04 → T03 đã DONE trong phạm vi cô lập người dùng duyệt; xem [báo cáo US05](planning/sprints/Sprint_02_US05_Report.md). Backend H2/MySQL 41/41 mỗi bộ; frontend 8/8, lint/build và browser smoke PASS. Quyền/CSRF/schema S01 dùng fixture test-only, chưa nghiệm thu auth thật.
- **US06/US08 — Hộ và nhân khẩu:** T05, T06, T11, T12, T13, T07 DONE trong phạm vi cô lập; migration V5–V7, CRUD hộ/nhân khẩu, quan hệ HEAD và activation transaction đã có. Verify backend cuối H2/MySQL 8.4.13: 61 tests, 0 failure/error, 1 manual browser test skipped mỗi bộ; frontend 12/12, lint/build PASS. UI T08 đã có tạo hộ nháp, thêm cư dân ban đầu, chọn chủ hộ/kích hoạt và cập nhật hộ; giữ PARTIAL vì chưa kiểm thử route/auth và browser CRUD với Sprint 1 thật. Xem trạng thái chi tiết trong `task/sprint-02/STATE.md` (bị ignore, chỉ lưu cục bộ).
- Tiến độ Sprint 2: **10/23 task gốc DONE, T08 PARTIAL**, 12 task còn lại TODO; P00 bổ sung đã xong, I01 chưa tích hợp. V4 ở `db/apartments`, V5–V7 ở `db/apartments`; API mặc định fail-closed khi thiếu adapter thật. Không commit/push/merge/tạo PR; dừng sau giai đoạn hộ/nhân khẩu để review.
- Sprint 2 đã hoàn tất **P00 ở phạm vi audit và tài liệu** trên `feature/sprint-02`, baseline `e85c38f`. Xem [báo cáo preflight](planning/sprints/Sprint_02_Preflight.md) và [đặc tả](planning/sprints/Sprint_02_Technical_Spec.md): năm bảng, mapping đủ 23 task, API/UI/quyền, transaction, Flyway và test matrix. Phần US05 đã được người dùng duyệt và triển khai sau P00 như trên; quyết định ngoài phạm vi US05 vẫn chờ nhóm xác nhận.
- Baseline P00 local: Maven verify bằng JDK 25 PASS 2/2 test với H2 và 2/2 với MySQL 8.4.13 trong container test riêng đã dọn. Frontend ci/lint/build PASS trên snapshot nguồn sạch trong TEMP; cài tại repository bị EPERM do native binding đang khóa. Không coi auth/nghiệp vụ hoặc nâng cấp schema S01/S02 đã PASS.
- Đã kiểm tra remote: [PR #27](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/pull/27) của Sprint 1 có users/security và V2/V3 nhưng chưa merge vào main/sprint-02 tại thời điểm P00. Contract actor/quyền/API client giữa Sprint 1–2 vẫn chờ xác nhận; không dùng V2/V3 cho migration Sprint 2.
- EP01 đã hoàn tất các task theo backlog. Frontend đã qua lint và build; backend đã qua `verify` với hai kiểm thử khởi động và OpenAPI trên H2. [GitHub Actions](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/actions/runs/48130196303) đã chạy thành công frontend và backend với MySQL, gồm migration baseline. Cấu hình Compose đã qua kiểm tra cú pháp.
- [GitHub Project BlueMoon](https://github.com/users/tuanhungnguyenvan01042006-glitch/projects/2) đã liên kết repository và có 26 issue Sprint 01: 10 Done, 16 Todo tại thời điểm cập nhật. Backlog Sprint 02–06 đã có trong tài liệu; chưa tạo issue tương ứng trong lượt cập nhật này.

## Trở ngại và liên kết

- GitHub Project đang ở chế độ riêng tư; chủ Project cần cấp quyền truy cập cho các thành viên phù hợp. Chưa gán người phụ trách cho các issue.
- P00 đã xác minh Docker Engine đang chạy, Compose MySQL 8.4.13 healthy, schema dev chỉ có Flyway V1. Test ứng dụng/OpenAPI với MySQL riêng đã PASS; chưa chạy standalone backend trên DB dev. Mô tả Docker chưa chạy ở trạng thái trước đây đã được thay bằng bằng chứng này.
- JAVA_HOME mặc định trỏ Java 24; dùng JDK25 cài sẵn theo process khi chạy backend. node_modules frontend tại repo đang bị process giữ khóa; baseline dùng snapshot TEMP. `task/` bị ignore bởi thay đổi `.gitignore` có sẵn, các cập nhật STATE/contract local không tự vào PR; không thay đổi quy tắc ignore trong P00.

## Bước tiếp theo

- Người dùng review giai đoạn hộ/nhân khẩu; sau khi I01 tích hợp adapter/quyền/client và migration S01 đã review, chạy lại browser CRUD của T08 để chuyển PARTIAL khi có bằng chứng. Không bắt đầu T09 trở đi trước khi nghiệm thu giai đoạn này. D01/D05/D06/D10 vẫn mở; auth thật qua I01.
- Cấp quyền Project, thống nhất thành viên theo kế hoạch phân công và gán issue cho nhóm; giữ kết quả baseline cục bộ ở báo cáo P00 và xác minh lại khi S01 đã được review/đồng bộ.
- Xem [backlog Sprint 01](planning/sprints/Sprint_01_Backlog.md) để triển khai EP02 và kiểm thử chung.
