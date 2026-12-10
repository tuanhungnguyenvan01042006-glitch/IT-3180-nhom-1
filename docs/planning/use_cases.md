# Use case tổng quan v1.0

```mermaid
flowchart LR
  A[Admin] --> U1(Quản lý tài khoản và phân quyền)
  M[Thành viên Ban quản trị] --> U2(Đăng ký, đăng nhập và quản lý cá nhân)
  M --> U3(Quản lý căn hộ, hộ và nhân khẩu)
  M --> U4(Quản lý biến động, tạm trú và tạm vắng)
  M --> U5(Tra cứu, thống kê và báo cáo)
  K[Quản trị viên] --> U6(Quản lý loại phí và khoản thu)
  K --> U7(Tính phí và lập thông báo)
  K --> U8(Ghi nhận, điều chỉnh thanh toán và in biên nhận)
  K --> U9(Theo dõi công nợ và thống kê)
```

Các chức năng quản trị yêu cầu đăng nhập và quyền phù hợp; tài khoản đăng ký chờ Admin kích hoạt. Vai trò và quyền chi tiết được xác định khi triển khai EP02.
