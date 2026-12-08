# ERD v1.0 — thiết kế khái niệm

Thiết kế này định hướng triển khai, chưa phải schema đã tạo. Mỗi thực thể dùng khóa chính ổn định; các quan hệ thực tế được bảo vệ bằng khóa ngoại và migration khi triển khai. Tên bảng theo kế hoạch; cột nghiệp vụ cụ thể được hoàn thiện theo từng user story.

```mermaid
erDiagram
    users ||--o{ user_roles : has
    roles ||--o{ user_roles : assigned
    apartments ||--o{ households : contains
    households ||--o{ residents : includes
    residents ||--o{ resident_changes : has
    residents ||--o{ residence_records : has
    fee_types ||--o{ fees : classifies
    collection_periods ||--o{ fees : groups
    fees ||--o{ household_fees : creates
    households ||--o{ household_fees : owes_or_contributes
    household_fees ||--o{ payments : records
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
      bigint apartment_id FK
      bigint head_resident_id FK
    }
    residents {
      bigint id PK
      bigint household_id FK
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
      decimal amount
    }
```

`households` tham chiếu chủ hộ là một `resident`; thứ tự tạo/cập nhật phải xử lý quan hệ vòng này an toàn. `household_fees` lưu căn cứ và số tiền tại thời điểm phát hành, còn `payments` lưu lịch sử thanh toán; điều chỉnh cần lưu người thực hiện và lý do, không xóa cứng. Quan hệ hộ/căn hộ theo thời gian và các ràng buộc chi tiết cần được xác định trong các sprint tương ứng. Không đưa thực thể phí v2.0 vào schema.

## Thuộc tính và ràng buộc thiết kế dự kiến

Đây là thiết kế logic phục vụ thảo luận và làm cơ sở cho migration từng sprint, không phải các bảng đã tồn tại. Mỗi bảng có khóa chính `id BIGINT` trừ `user_roles` dùng khóa ghép `(user_id, role_id)`; các mã và khóa tham chiếu giữ ổn định. Thời gian lưu UTC; ngày cư trú và kỳ thu là ngày lịch, không quy đổi múi giờ.

| Thực thể | Thuộc tính chính dự kiến | Ràng buộc chính |
| --- | --- | --- |
| `users` | `id`, `username`, `password_hash`, thông tin hồ sơ, `status`, thời điểm tạo/cập nhật | Tên đăng nhập duy nhất; trạng thái thể hiện chờ kích hoạt, hoạt động hoặc bị khóa; không lưu mật khẩu thuần. |
| `roles`, `user_roles` | Vai trò có `id`, `name`; bảng nối chứa `user_id`, `role_id` | Tên vai trò duy nhất; khóa ghép ngăn gán trùng, cả hai cột tham chiếu khóa chính tương ứng. |
| `apartments` | `id`, `code`, `floor`, `area` | Mã căn hộ duy nhất; diện tích DECIMAL dương. |
| `households` | `id`, mã hộ, `apartment_id`, `head_resident_id`, thông tin hộ | Mã hộ duy nhất; khóa ngoại đến căn hộ và chủ hộ; chủ hộ phải là nhân khẩu thuộc hộ, kiểm tra trong giao dịch nghiệp vụ. |
| `residents` | `id`, `household_id`, họ tên, ngày sinh, giới tính, số giấy tờ nếu có, quan hệ chủ hộ | Khóa ngoại đến hộ; số CCCD duy nhất khi có. Lưu thông tin giấy tờ theo quyền truy cập. |
| `resident_changes` | `id`, `resident_id`, loại biến động, thời điểm hiệu lực, thông tin hộ liên quan, người ghi nhận | Tham chiếu nhân khẩu, hộ và người thực hiện phù hợp; lưu lịch sử chuyển đến/đi, thay đổi chủ hộ và tách hộ. |
| `residence_records` | `id`, `resident_id`, loại tạm trú/vắng, ngày bắt đầu, ngày kết thúc, trạng thái | Tham chiếu nhân khẩu; ngày kết thúc không trước ngày bắt đầu; cho phép chưa có ngày kết thúc khi chưa xác định. |
| `fee_types` | `id`, mã và tên loại phí, tính bắt buộc, phương thức tính, đơn giá cấu hình | Mã duy nhất; tính bắt buộc tách khỏi phương thức tính; đơn giá không âm và tuân theo giới hạn nghiệp vụ tương ứng. |
| `collection_periods`, `fees` | Kỳ thu có `id`, thông tin tháng hoặc đợt; khoản thu có `id`, `fee_type_id`, `collection_period_id`, tên, hạn đóng, đơn giá | Khóa ngoại tới loại phí và kỳ thu; ngăn tạo trùng kỳ thu theo quy tắc nghiệp vụ từng loại. Khoản tự nguyện không tạo công nợ bắt buộc. |
| `household_fees` | `id`, `household_id`, `fee_id`, số tiền, diện tích và đơn giá tại thời điểm phát hành | Khóa ngoại tới hộ và khoản thu; duy nhất theo hộ/khoản thu; số tiền DECIMAL không âm, lưu căn cứ theo cách tính. |
| `payments` | `id`, `household_fee_id`, số tiền, thời điểm, người ghi nhận, trạng thái; thông tin điều chỉnh/hủy và lý do | Khóa ngoại tới khoản thu hộ và người thực hiện; số tiền DECIMAL dương; chống ghi nhận trùng, giữ lịch sử và không xóa cứng. |

Các trường tiền và diện tích sử dụng `DECIMAL` với độ chính xác được lựa chọn trong migration theo nhu cầu nghiệp vụ; xử lý tiền trong Java bằng `BigDecimal`. Không tự động xóa dây chuyền dữ liệu tài chính hoặc lịch sử cư trú. Một số ràng buộc phụ thuộc nhiều hàng, đặc biệt chủ hộ thuộc hộ và đối chiếu thanh toán, cần được thực thi trong service và transaction ngoài các khóa ngoại. Chi tiết trạng thái, bảng audit, cách xử lý tách hộ và điều chỉnh thanh toán phải được chốt khi triển khai user story tương ứng; không coi chúng là schema đã được phê duyệt.
