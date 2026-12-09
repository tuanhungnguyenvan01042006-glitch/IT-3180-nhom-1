# Sprint 02 — Quản lý căn hộ, hộ gia đình và nhân khẩu

**Mục tiêu:** Có dữ liệu căn hộ, hộ gia đình và cư dân phục vụ quản lý và tính phí.

**Thời lượng dự kiến:** 1 tuần, điều chỉnh theo nhân lực. Ngày bắt đầu, kết thúc và người phụ trách chưa được xác định.

**Nguồn:** [Kế hoạch phát hành v1.0](../Release_Plan_v1.0.md). [GitHub Project](https://github.com/users/tuanhungnguyenvan01042006-glitch/projects/2) và Issues là nơi phân công và theo dõi tiến độ; các ô chưa đánh dấu không khẳng định trạng thái thực tế. Đối chiếu với bằng chứng và Issue trước khi cập nhật.

## EP03 – Căn hộ và hộ gia đình

### US05 – Quản lý căn hộ

Là Ban quản trị, tôi muốn quản lý căn hộ để nắm được thông tin căn hộ và diện tích tính phí.

- [ ] **S02-T01** — Thiết kế bảng apartments.
- [ ] **S02-T02** — API CRUD căn hộ.
- [ ] **S02-T03** — Giao diện danh sách và biểu mẫu căn hộ.
- [ ] **S02-T04** — Kiểm tra mã căn hộ, tầng và diện tích.

### US06 – Quản lý hộ gia đình

Là Ban quản trị, tôi muốn quản lý thông tin hộ gia đình để xác định chủ hộ và căn hộ liên quan.

- [ ] **S02-T05** — Thiết kế bảng households.
- [ ] **S02-T06** — API CRUD hộ gia đình.
- [ ] **S02-T07** — Liên kết hộ gia đình với căn hộ và chủ hộ.
- [ ] **S02-T08** — Giao diện quản lý hộ gia đình.

### US07 – Tra cứu hộ gia đình

Là Ban quản trị, tôi muốn tìm kiếm hộ gia đình để tra cứu thông tin nhanh chóng.

- [x] **S02-T09** — API tìm kiếm, lọc và phân trang.
- [x] **S02-T10** — Giao diện tìm kiếm theo mã hộ, chủ hộ, căn hộ.

## EP04 – Nhân khẩu và cư trú

### US08 – Quản lý nhân khẩu

Là Ban quản trị, tôi muốn quản lý nhân khẩu từng hộ để nắm được thông tin cư dân.

- [ ] **S02-T11** — Thiết kế bảng residents (thông tin cá nhân, giấy tờ, quan hệ với chủ hộ).
- [ ] **S02-T12** — API CRUD nhân khẩu.
- [ ] **S02-T13** — Quản lý quan hệ với chủ hộ.
- [x] **S02-T14** — Giao diện quản lý nhân khẩu.

### US09 – Quản lý biến động nhân khẩu

Là Ban quản trị, tôi muốn ghi nhận biến động nhân khẩu để theo dõi thay đổi và lịch sử cư trú.

- [x] **S02-T15** — Thiết kế bảng resident_changes.
- [x] **S02-T16** — Xử lý chuyển đến, chuyển đi, thêm nhân khẩu.
- [x] **S02-T17** — Xử lý thay đổi chủ hộ và tách hộ.
- [x] **S02-T18** — Giao diện lịch sử biến động.

### US10 – Tạm trú, tạm vắng

Là Ban quản trị, tôi muốn quản lý tạm trú, tạm vắng để theo dõi tình trạng cư trú theo thời gian.

- [x] **S02-T19** — Thiết kế bảng residence_records.
- [x] **S02-T20** — API đăng ký tạm trú, tạm vắng.
- [x] **S02-T21** — Quản lý ngày bắt đầu, kết thúc và trạng thái.
- [x] **S02-T22** — Giao diện quản lý cư trú.

### Kiểm thử chung của Sprint

- [ ] **S02-T23** — Kiểm thử: Trùng mã căn hộ, trùng CCCD khi có, diện tích không hợp lệ, chuyển hộ, thay đổi chủ hộ, toàn vẹn dữ liệu và phân quyền.

## Tiêu chí hoàn thành sprint

- Căn hộ, hộ gia đình, nhân khẩu và thông tin cư trú được quản lý, tra cứu theo các user story và quyền được cấp.
- Các tình huống tại **S02-T23** được kiểm tra; ghi nhận kết quả và các giới hạn còn lại.
- Các task được đối chiếu với Issue/Project và bằng chứng thực tế; ghi rõ kết quả kiểm thử, việc còn lại và kết quả review khi bàn giao.


## Bằng chứng cập nhật 11 task — 2026-12-09

Các ô T09/T10/T14/T15–T22 được đánh dấu theo implementation và kiểm thử cục bộ; chưa khẳng định GitHub Done, review hoặc merge. Backend full H2/MySQL 90/90 mỗi bộ, targeted concurrency bổ sung H2 12/12 và MySQL/browser 16/16; frontend 21/21 lint/build PASS. T23 chưa nghiệm thu vì D10/Sprint 3, review/CI/UAT/Project chưa hoàn tất. Các ô task trước đó giữ nguyên, trạng thái thực đối chiếu [báo cáo và ma trận regression](Sprint_02_Remaining_Report.md).
