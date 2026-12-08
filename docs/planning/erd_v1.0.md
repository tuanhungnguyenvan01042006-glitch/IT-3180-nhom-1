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
