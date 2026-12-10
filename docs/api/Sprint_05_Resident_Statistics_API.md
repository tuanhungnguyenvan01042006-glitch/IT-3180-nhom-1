# API thống kê dân cư — Sprint 05

**Trạng thái:** IMPLEMENTED — NOT TESTED  
**Phạm vi:** S05-T12, S05-T13, S05-T14.

## Quyền và điều kiện

- `GET /api/statistics/residents` yêu cầu session hiện hành và vai trò `ADMIN` hoặc `MANAGER`, theo bảo vệ `/api/statistics/**`.
- Endpoint chỉ được đăng ký khi bật `bluemoon.apartments.api-enabled=true`; dữ liệu cư dân và migration Sprint 02 hiện hữu phải sẵn sàng.
- API chỉ trả số liệu tổng hợp, không trả tên, ngày sinh, giấy tờ, mã hộ hoặc định danh cư dân.

## Request

`GET /api/statistics/residents?fromDate=2026-12-01&toDate=2026-12-10`

`fromDate` và `toDate` tùy chọn nhưng phải cùng có hoặc cùng vắng mặt; ngày theo `YYYY-MM-DD`, tính cả hai đầu và ngày bắt đầu không được sau ngày kết thúc. Khoảng thời gian lọc các dòng biến động theo `resident_changes.effective_on`. Nếu không có khoảng lọc, thống kê toàn bộ lịch sử biến động.

Quy mô hộ/cư dân, giới tính, tuổi và tạm trú/tạm vắng luôn là ảnh chụp hiện tại tại `asOfDate`, không bị ảnh hưởng bởi bộ lọc lịch sử.

## Response

```json
{
  "asOfDate": "2026-12-10",
  "changePeriod": { "fromDate": "2026-12-01", "toDate": "2026-12-10" },
  "totals": { "households": 72, "residents": 186 },
  "genderDistribution": [
    { "category": "MALE", "label": "Nam", "count": 91 },
    { "category": "FEMALE", "label": "Nữ", "count": 88 },
    { "category": "OTHER", "label": "Khác", "count": 4 },
    { "category": "UNSPECIFIED", "label": "Chưa xác định", "count": 3 }
  ],
  "ageDistribution": [
    { "category": "0-17", "label": "0-17", "count": 35 },
    { "category": "18-59", "label": "18-59", "count": 119 },
    { "category": "60+", "label": "60+", "count": 32 }
  ],
  "residence": { "temporaryStay": 8, "temporaryAbsence": 5 },
  "changesByType": [
    { "type": "ADD", "label": "Thêm nhân khẩu", "count": 2 },
    { "type": "MOVE_IN", "label": "Chuyển đến", "count": 1 },
    { "type": "MOVE_OUT", "label": "Chuyển đi", "count": 0 },
    { "type": "TRANSFER", "label": "Chuyển hộ", "count": 1 },
    { "type": "HEAD_CHANGE", "label": "Thay đổi chủ hộ", "count": 0 },
    { "type": "SPLIT", "label": "Tách hộ", "count": 0 }
  ],
  "totalChanges": 4
}
```

Ví dụ số liệu chỉ minh họa cấu trúc response, không phải dữ liệu môi trường.

## Phương pháp tổng hợp

- Hộ là số hàng `households` có `status = ACTIVE`. Cư dân hiện tại là người `ACTIVE` thuộc hộ `ACTIVE`; truy vấn đếm distinct ID và không nối nhiều bảng nghiệp vụ.
- Giới tính lấy từ `residents.gender`, trả đủ các giá trị enum hiện có kể cả nhóm bằng 0.
- Tuổi tròn được tính bằng `TIMESTAMPDIFF(YEAR, date_of_birth, asOfDate)` tại database; ngày thống kê dùng đồng hồ `Asia/Ho_Chi_Minh`.
- Nhóm mặc định là `0-17`, `18-59`, `60+`. Có thể cấu hình qua `bluemoon.statistics.resident.age-bands`, gồm các khoảng liên tục, không chồng lấn, bắt đầu từ 0 và kết thúc bằng nhóm mở (`60+`).
- Tạm trú/tạm vắng là số cư dân distinct hiện đang ACTIVE trong hộ ACTIVE, có hồ sơ loại tương ứng chưa hủy với `start_date <= asOfDate` và `end_date` null hoặc `>= asOfDate`. Ngày biên tính bao gồm cả hai đầu như trạng thái cư trú Sprint 02.
- Biến động nhóm theo `change_type`, lọc theo `effective_on` inclusive; các loại hiện có đều trả kể cả số 0. Mỗi dòng là một lượt nhân khẩu theo loại, nên một thao tác ảnh hưởng nhiều người có thể tạo nhiều lượt. Không nối bảng cư dân hoặc cư trú vào lịch sử để tránh nhân số liệu.

Sai tham số hoặc ngày sai định dạng/thứ tự trả HTTP 400. Lỗi xác thực/quyền theo cơ chế session hiện hành trả 401/403.
