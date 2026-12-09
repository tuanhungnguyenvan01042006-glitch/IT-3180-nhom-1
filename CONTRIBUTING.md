# Hướng dẫn đóng góp

Áp dụng [quy tắc làm việc chung](docs/QUY_TAC_LAM_VIEC_NHOM.md) cho thành viên và agent; tài liệu đó quy định chi tiết về phụ thuộc, UI/UX, migration và cập nhật GitHub Project.

## Nhận và thực hiện công việc

1. Đọc [AGENTS.md](AGENTS.md), [trạng thái dự án](docs/STATE.md) và phần liên quan trong [kế hoạch phát hành](docs/planning/Release_Plan_v1.0.md).
2. Khi GitHub Issues/Projects đã được thiết lập, kiểm tra công việc đang được thực hiện, nhận hoặc tạo Issue và cập nhật người phụ trách/trạng thái trên Project. Trao đổi với nhóm khi công việc có thể chồng lấn.
3. Sau khi có Git repository, làm việc trên nhánh riêng gắn với Issue; kiểm tra trạng thái và các thay đổi sẵn có trước khi sửa. Không ghi đè hoặc xóa thay đổi của người khác khi chưa làm rõ.
4. Giữ thay đổi tập trung vào công việc được nhận; kiểm tra và chạy các kiểm thử phù hợp khi dự án có công cụ tương ứng. Ghi rõ kiểm thử đã chạy, kết quả và những gì chưa thể kiểm tra.

## Review và bàn giao

- Tạo PR liên kết Issue khi repository sẵn sàng; mô tả thay đổi, cách kiểm thử, rủi ro hoặc công việc còn lại. Đề nghị thành viên phù hợp review và xử lý phản hồi trước khi hợp nhất.
- Cập nhật [STATE.md](docs/STATE.md) khi hiện trạng hoặc bước tiếp theo thay đổi; cập nhật [CHANGELOG.md](CHANGELOG.md) cho thay đổi đáng chú ý và [DECISIONS.md](docs/DECISIONS.md) khi có quyết định lâu dài. Thực hiện cùng nhánh/PR với công việc liên quan.
- Nếu các nhánh cùng sửa tài liệu, người hợp nhất đối chiếu trạng thái thực tế và giải quyết xung đột; không mặc định một bản là mới nhất chỉ dựa trên thứ tự hợp nhất.
- Không ghi thông tin xác thực, dữ liệu cá nhân thật hoặc bí mật vào Issue, PR, tài liệu hay mã nguồn.
