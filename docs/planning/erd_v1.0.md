# ERD v1.0 — mô hình logic và trạng thái triển khai

ERD này mô tả mô hình logic v1.0; các thực thể ngoài phạm vi đã triển khai vẫn là thiết kế định hướng. `apartments`, `households` và `residents` đã có schema Flyway tương ứng V4–V7 trong nhánh Sprint 2. Không đồng nghĩa auth Sprint 1 đã tích hợp hoặc API hộ/nhân khẩu đã được bật trong runtime thông thường.

```mermaid
erDiagram
    users ||--o{ user_roles : has
    roles ||--o{ user_roles : assigned
    apartments ||--o{ households : contains
    households ||--o{ residents : includes
    households o|--o| residents : designates_head
    residents ||--o{ resident_changes : has
    residents ||--o{ residence_records : has
    fee_types ||--o{ fees : classifies
    collection_periods ||--o{ fees : groups
    fees ||--o{ household_fees : creates
    households ||--o{ household_fees : owes
    household_fees o|--o{ payments : mandatory_receipt
    fees o|--o{ payments : voluntary_receipt
    households o|--o{ payments : contributes
    users ||--o{ payments : records
    payments ||--o{ payment_adjustments : audits
    users ||--o{ payment_adjustments : performs
    users {
      bigint id PK
      string username
      string password_hash
      string status
    }
    roles {
      bigint id PK
      string name
    }
    user_roles {
      bigint user_id FK
      bigint role_id FK
    }
    apartments {
      bigint id PK
      string code
      decimal area
    }
    households {
      bigint id PK
      string code UK
      bigint apartment_id FK
      bigint head_resident_id FK "nullable while DRAFT"
      string status
      date started_on
      date ended_on
      string note
      bigint version
    }
    residents {
      bigint id PK
      bigint household_id FK
      string full_name
      date date_of_birth
      string gender
      string identity_number UK "nullable"
      string relationship
      string status
      bigint version
    }
    resident_changes {
      bigint id PK
      bigint resident_id FK
    }
    residence_records {
      bigint id PK
      bigint resident_id FK
    }
    fee_types {
      bigint id PK
      boolean mandatory
    }
    collection_periods {
      bigint id PK
    }
    fees {
      bigint id PK
      bigint fee_type_id FK
      bigint collection_period_id FK
    }
    household_fees {
      bigint id PK
      bigint household_id FK
      bigint fee_id FK
      decimal amount
      decimal area_snapshot
      decimal unit_price_snapshot
    }
    payments {
      bigint id PK
      bigint household_fee_id FK
      bigint voluntary_fee_id FK
      bigint voluntary_household_id FK
      decimal amount
      decimal original_amount
      datetime recorded_at
      bigint recorded_by FK
      string idempotency_key
      string request_hash
      string status
      datetime adjusted_at
      bigint adjusted_by FK
    }
    payment_adjustments {
      bigint id PK
      bigint payment_id FK
      string action
      string reason
      bigint performed_by FK
      datetime performed_at
      decimal before_amount
      decimal after_amount
      string before_status
      string after_status
      json before_state
      json after_state
    }
```

`households` tham chiếu chủ hộ là một `resident`; V5 tạo households với head nullable, V6 tạo residents và V7 thêm composite FK `(head_resident_id, id) → residents(id, household_id)` để head thuộc chính hộ. Khi kích hoạt, transaction gán một resident ACTIVE làm head và đồng bộ `relationship=HEAD`; tối đa một hộ ACTIVE trên mỗi căn hộ theo contract đã duyệt. `household_fees` lưu căn cứ và số tiền tại thời điểm phát hành, còn `payments` lưu lịch sử thanh toán; điều chỉnh cần lưu người thực hiện và lý do, không xóa cứng. Không đưa thực thể phí v2.0 vào schema.

## Thuộc tính và ràng buộc thiết kế dự kiến

Đây là thiết kế logic phục vụ thảo luận và làm cơ sở cho migration từng sprint, không phải các bảng đã tồn tại. Mỗi bảng có khóa chính `id BIGINT` trừ `user_roles` dùng khóa ghép `(user_id, role_id)`; các mã và khóa tham chiếu giữ ổn định. Thời gian lưu UTC; ngày cư trú và kỳ thu là ngày lịch, không quy đổi múi giờ.

| Thực thể | Thuộc tính chính dự kiến | Ràng buộc chính |
| --- | --- | --- |
| `users` | `id`, `username`, `password_hash`, thông tin hồ sơ, `status`, thời điểm tạo/cập nhật | Tên đăng nhập duy nhất; trạng thái thể hiện chờ kích hoạt, hoạt động hoặc bị khóa; không lưu mật khẩu thuần. |
| `roles`, `user_roles` | Vai trò có `id`, `name`; bảng nối chứa `user_id`, `role_id` | Tên vai trò duy nhất; khóa ghép ngăn gán trùng, cả hai cột tham chiếu khóa chính tương ứng. |
| `apartments` | `id`, `code`, `floor`, `area` | Mã căn hộ duy nhất; diện tích DECIMAL dương. |
| `households` | **Đã triển khai V5–V7:** `id`, `code`, `apartment_id`, `head_resident_id?`, `status`, `started_on?`, `ended_on?`, `note?`, `version`, timestamps | Code unique; FK căn hộ RESTRICT; head nullable khi DRAFT và composite FK bảo đảm resident thuộc chính household; ACTIVE đòi head/start, ended NULL; activation kiểm tra head ACTIVE và khóa cạnh tranh ở service. |
| `residents` | **Đã triển khai V6–V7:** `id`, `household_id`, `full_name`, `date_of_birth`, `gender`, `identity_number?`, `relationship`, `status`, `version`, timestamps | FK household RESTRICT; CCCD nullable/unique; enum CHECK; quan hệ HEAD chỉ được gán bởi activation, CRUD không nhận HEAD. API DTO thường không trả CCCD. |
| `resident_changes` | `id`, `resident_id`, loại biến động, thời điểm hiệu lực, thông tin hộ liên quan, người ghi nhận | Tham chiếu nhân khẩu, hộ và người thực hiện phù hợp; lưu lịch sử chuyển đến/đi, thay đổi chủ hộ và tách hộ. |
| `residence_records` | `id`, `resident_id`, loại tạm trú/vắng, ngày bắt đầu, ngày kết thúc, trạng thái | Tham chiếu nhân khẩu; ngày kết thúc không trước ngày bắt đầu; cho phép chưa có ngày kết thúc khi chưa xác định. |
| `fee_types` | `id`, mã và tên loại phí, tính bắt buộc, phương thức tính, đơn giá cấu hình | Mã duy nhất; tính bắt buộc tách khỏi phương thức tính; đơn giá không âm và tuân theo giới hạn nghiệp vụ tương ứng. |
| `collection_periods`, `fees` | Kỳ thu có `id`, thông tin tháng hoặc đợt; khoản thu có `id`, `fee_type_id`, `collection_period_id`, tên, hạn đóng, đơn giá | Khóa ngoại tới loại phí và kỳ thu; ngăn tạo trùng kỳ thu theo quy tắc nghiệp vụ từng loại. Khoản tự nguyện không tạo công nợ bắt buộc. |
| `household_fees` | `id`, `household_id`, `fee_id`, số tiền, diện tích và đơn giá tại thời điểm phát hành | Khóa ngoại tới hộ và khoản thu; duy nhất theo hộ/khoản thu; số tiền DECIMAL không âm, lưu căn cứ theo cách tính. |
| `payments` | **Đã triển khai V16–V18:** `id`, `household_fee_id`, `amount`, `original_amount`, `recorded_at`, `recorded_by`, `idempotency_key`, `request_hash`, `status`, `adjusted_at?`, `adjusted_by?` | V18: đúng một nguồn nghĩa vụ `household_fee_id` hoặc cặp `voluntary_fee_id`/`voluntary_household_id`; FK RESTRICT tới nghĩa vụ/đợt/hộ và `users`; `amount`/`original_amount` DECIMAL dương, ngoại trừ `amount=0` khi `status=CANCELLED`; status `ACTIVE/ADJUSTED/CANCELLED`; unique `(recorded_by, idempotency_key)` và index theo nghĩa vụ/thời điểm. |
| `payment_adjustments` | **Đã triển khai V17:** `id`, `payment_id`, action, lý do, actor, thời gian, số tiền/trạng thái trước-sau và JSON before/after | FK RESTRICT tới `payments` và `users`; action `ADJUST/CANCEL`; lý do không rỗng; audit lịch sử điều chỉnh/hủy, không xóa cứng. |

Các trường tiền và diện tích sử dụng `DECIMAL` với độ chính xác được lựa chọn trong migration theo nhu cầu nghiệp vụ; xử lý tiền trong Java bằng `BigDecimal`. Không tự động xóa dây chuyền dữ liệu tài chính hoặc lịch sử cư trú. Một số ràng buộc phụ thuộc nhiều hàng, đặc biệt chủ hộ thuộc hộ và đối chiếu thanh toán, cần được thực thi trong service và transaction ngoài các khóa ngoại. Sơ đồ đã phản ánh phần thanh toán đang triển khai tại V16/V17; nội dung này chưa phải xác nhận migration đã được kiểm thử trên MySQL.
