# Sprint 06 — Kiểm thử tổng thể và phát hành v1.0

**Mục tiêu:** Nghiệm thu, triển khai và bàn giao phiên bản v1.0.

**Thời lượng dự kiến:** 1 tuần, điều chỉnh theo nhân lực. Ngày bắt đầu, kết thúc và người phụ trách chưa được xác định.

**Nguồn:** [Kế hoạch phát hành v1.0](../Release_Plan_v1.0.md). [GitHub Project](https://github.com/users/tuanhungnguyenvan01042006-glitch/projects/2) và Issues là nơi phân công và theo dõi tiến độ; các ô chưa đánh dấu không khẳng định trạng thái thực tế. Đối chiếu với bằng chứng và Issue trước khi cập nhật.

## EP08 – Đảm bảo chất lượng và phát hành

### Technical Task – Code Review

- [ ] **S06-T01** — Review kiến trúc và khả năng mở rộng: xác minh có thể bổ sung nguồn tính phí theo phương tiện hoặc hóa đơn mà không sửa logic thanh toán chung; không triển khai các chức năng v2.0.
- [ ] **S06-T02** — Review Business Logic.
- [ ] **S06-T03** — Refactor code trùng lặp.
- [ ] **S06-T04** — Kiểm tra chất lượng API.

### Technical Task – Software Testing

- [ ] **S06-T05** — Bổ sung Unit Test.
- [ ] **S06-T06** — Integration Test với MySQL, kiểm tra Flyway migration từ schema trước và bảo toàn dữ liệu hiện có.
- [ ] **S06-T07** — End-to-End Test bằng Playwright.
- [ ] **S06-T08** — Regression Test.

### Technical Task – Security Testing

- [ ] **S06-T09** — Kiểm tra Authentication.
- [ ] **S06-T10** — Kiểm tra Authorization.
- [ ] **S06-T11** — Kiểm tra SQL Injection, XSS, CSRF theo cơ chế xác thực.
- [ ] **S06-T12** — Kiểm tra bảo mật dữ liệu cư dân và cấu hình bí mật.

### Technical Task – Performance Testing

- [ ] **S06-T13** — Đo tốc độ API trên dữ liệu kiểm thử đại diện.
- [ ] **S06-T14** — Kiểm tra truy vấn MySQL và index.
- [ ] **S06-T15** — Kiểm tra ghi nhận thanh toán đồng thời.

### Technical Task – UAT

- [ ] **S06-T16** — Kiểm thử các kịch bản nghiệp vụ.
- [ ] **S06-T17** — Tiếp nhận phản hồi người dùng/đại diện nghiệm thu.
- [ ] **S06-T18** — Sửa lỗi trước nghiệm thu.

### Technical Task – Deployment

- [ ] **S06-T19** — Dockerize frontend và backend.
- [ ] **S06-T20** — Cấu hình môi trường production.
- [ ] **S06-T21** — Cấu hình CI/CD.
- [ ] **S06-T22** — Triển khai hệ thống và smoke test; tạo Git tag v1.0.0 và release notes sau nghiệm thu.
- [ ] **S06-T23** — Kiểm tra sao lưu và phục hồi dữ liệu.

### Technical Task – Documentation

- [ ] **S06-T24** — Hoàn thiện SRS.
- [ ] **S06-T25** — Tài liệu thiết kế và ERD v1.0, ghi ngắn gọn các điểm mở rộng cho loại phí và nguồn tính phí.
- [ ] **S06-T26** — API Documentation.
- [ ] **S06-T27** — Test Report.
- [ ] **S06-T28** — Hướng dẫn cài đặt và sử dụng.

## Tiêu chí hoàn thành sprint

- Hoàn thành hoặc ghi rõ kết quả review, kiểm thử tổng thể, bảo mật, hiệu năng và UAT theo các task EP08.
- Chỉ triển khai, tạo tag và phát hành sau nghiệm thu; kiểm tra sao lưu/phục hồi và bàn giao tài liệu theo các task tương ứng.
- Các task được đối chiếu với Issue/Project và bằng chứng thực tế; ghi rõ kết quả kiểm thử, việc còn lại và kết quả review khi bàn giao.
