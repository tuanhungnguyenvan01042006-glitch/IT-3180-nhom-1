# Nhật ký thay đổi

Các thay đổi đáng chú ý được ghi dưới `Unreleased` cho đến khi phát hành. Khi phát hành, chuyển các mục liên quan sang phiên bản và ngày phát hành đã xác nhận.

## Unreleased

### Bổ sung

- Quản lý căn hộ US05: schema/entity V4 tách khỏi Flyway mặc định, API CRUD/vô hiệu hóa với validation và version, giao diện tiếng Việt gọi API/CSRF, cùng kiểm thử unit/HTTP/MySQL/browser. H2 và MySQL cuối đạt 41/41 test mỗi bộ, frontend 8/8, lint/build PASS; auth thật S01 vẫn chờ tích hợp, runtime mặc định đóng. Xem báo cáo US05 và hướng dẫn review local.
- Giai đoạn hộ/nhân khẩu US06/US08: migration V5–V7, entity/repository, CRUD hộ và nhân khẩu, validation quan hệ, API kích hoạt hộ khóa căn hộ/hộ/nhân khẩu và đồng bộ chủ hộ trong transaction; UI quản lý hộ tích hợp API. Backend verify H2/MySQL 8.4.13 61 tests mỗi bộ (0 failure/error, 1 manual browser test skipped), frontend 12/12, lint/build PASS. UI/API smoke với auth Sprint 1 thật chưa xác minh; T08 giữ PARTIAL đến khi I01 hoàn tất.
- Báo cáo preflight Sprint 2 và đặc tả kỹ thuật đề xuất cho US05–US10: schema năm bảng, mapping 23 task, API/UI/quyền, transaction, Flyway và test matrix; ghi rõ gate chờ duyệt, dependency S01 PR #27/V2–V3 và bằng chứng baseline H2/MySQL/frontend snapshot. Chưa triển khai nghiệp vụ Sprint 2.
- Kế hoạch phát hành v1.0 và hướng dẫn agent cho dự án BlueMoon.
- Tài liệu giới thiệu, trạng thái, quy trình đóng góp và các quyết định dự án để hỗ trợ phối hợp nhóm.
- Backlog riêng cho Sprint 01 dựa trên kế hoạch phát hành v1.0.
- Tài liệu yêu cầu, use case, kiến trúc module và ERD khái niệm v1.0; khung backend, frontend, MySQL/Flyway và CI ban đầu.
- Bổ sung thuộc tính và ràng buộc dự kiến cho thiết kế dữ liệu v1.0.
- Thiết lập GitHub Project cho BlueMoon và tạo các issue theo task Sprint 01.
- Kế hoạch phân công bốn người theo module, epic và toàn bộ task v1.0.
- Backlog riêng cho Sprint 02–06 theo kế hoạch phát hành v1.0.
- Quy tắc làm việc chung cho thành viên và agent về tích hợp, UI/UX, dependency và GitHub Project.
