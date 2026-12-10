# API xuất Excel — Sprint 05

**Trạng thái hiện tại:** xem [nghiệm thu local Sprint 05](../planning/sprints/Sprint_05_Acceptance_Report.md).

## Phân quyền

- Tất cả endpoint nằm dưới `/api/statistics/reports/**`.
- Backend yêu cầu vai trò `ADMIN` hoặc `MANAGER`.
- Endpoint nhân khẩu chỉ được đăng ký khi profile cư dân bật.
- Báo cáo nhân khẩu không xuất CCCD/giấy tờ cá nhân; chỉ xuất tên, ngày sinh, giới tính, quan hệ, trạng thái, căn hộ/hộ và hồ sơ cư trú phù hợp.

## Dependency

- Apache POI `poi-ooxml` phiên bản `5.3.0`.

## Công nợ

`GET /api/statistics/reports/debts.xlsx`

Tham số tùy chọn:

- `search`
- `householdId`
- `feeId`
- `feeTypeId`
- `collectionPeriodId`
- `status`: `UNPAID`, `PARTIALLY_PAID`, `PAID`
- `mandatory`: `true`, `false`

Bộ lọc và số liệu cùng nguồn với danh sách công nợ thống kê hiện có: `household_fees`, `payments` hiệu lực không hủy, `fees`, `fee_types`, `collection_periods`, `households`, `apartments`.

Sheet `Cong_no` có các cột: mã hộ, chủ hộ, căn hộ, khoản thu, loại phí, kỳ thu, hạn đóng, phải đóng, đã đóng, còn thiếu, trạng thái thanh toán.

## Đóng góp

`GET /api/statistics/reports/contributions.xlsx`

Tham số lọc được tiếp nhận:

- `feeTypeId`
- `collectionPeriodId`
- `mandatory`

Sheet `Dong_gop` có các cột yêu cầu: mã hộ, căn hộ, chủ hộ, đợt đóng góp, số tiền đóng góp, thời gian ghi nhận.

V18 bổ sung nguồn đóng góp trong sổ `payments`. Báo cáo lấy giao dịch theo `voluntary_fee_id` và `voluntary_household_id`, dùng số tiền hiệu lực và loại `CANCELLED`. Bộ lọc loại phí/kỳ thu được áp dụng thật; `mandatory=true` trả sheet chỉ có header vì đây là báo cáo tự nguyện. Thời điểm hiển thị theo UTC+7. Không tạo nghĩa vụ hoặc công nợ bắt buộc.

## Nhân khẩu

`GET /api/statistics/reports/residents.xlsx`

Tham số tùy chọn:

- `householdId`
- `status`: `ACTIVE`, `INACTIVE`
- `search`
- `fromDate`, `toDate`: định dạng `yyyy-MM-dd`

Sheet `Nhan_khau` xuất mỗi nhân khẩu một hàng trong hộ đang hoạt động, cùng hồ sơ cư trú hiện tại còn hiệu lực; loại hồ sơ cũ/tương lai/đã hủy khỏi phép nối để tránh lặp người. Sheet `Bien_dong` áp dụng bộ lọc ngày, hộ, tên và trạng thái khi có, không xuất JSON audit hoặc giấy tờ cá nhân. Bộ lọc ngày không thay đổi ảnh chụp nhân khẩu hiện tại.

## Hành vi file

- File trả về là `.xlsx` hợp lệ.
- Tiêu đề sheet bằng tiếng Việt không dấu, cột tiếng Việt rõ ràng.
- Header được đóng băng; tiền là ô văn bản thập phân chính xác (không chuyển qua `double`/giới hạn số 15 chữ số của Excel), ngày `dd/MM/yyyy`.
- Chuỗi do người dùng nhập bắt đầu `=`, `+`, `-`, `@` được thêm dấu apostrophe để không diễn giải thành công thức.
- Không có dữ liệu: giữ title/header, không thêm dòng dữ liệu giả. Tìm kiếm `%` và `_` được xử lý như ký tự literal.
