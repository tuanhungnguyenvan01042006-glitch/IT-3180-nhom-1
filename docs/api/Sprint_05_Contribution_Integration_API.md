# Tích hợp đóng góp tự nguyện — Sprint 05

> Sau tích hợp vào `sprint03` ngày 2026-12-11: migration thanh toán là V17, điều chỉnh V18, nguồn đóng góp V19; V16 giữ phân loại đóng góp của Sprint 03. Số phiên bản cũ trong tài liệu/báo cáo trước tích hợp là lịch sử nhánh.

Ngày 2026-12-11. Phụ thuộc được hoàn thiện để thống kê và xuất đóng góp có nguồn dữ liệu thực. Không có chức năng v2.0.

## Phát hành

`GET /api/fees/{id}/preview` trả `[]` cho khoản tự nguyện. `POST /api/fees/{id}/publish` nhận `[]`, đánh dấu đã phát hành và không tạo bất kỳ nghĩa vụ `household_fees` nào. Phát hành lại trả 409. Khoản đã phát hành không sửa/xóa qua API.

## Ghi nhận

`POST /api/payments/contributions`, quyền `ADMIN`/`MANAGER`, phiên cookie và CSRF hiện có; header `Idempotency-Key` là UUID bắt buộc.

```json
{"feeId":"42","householdId":"12","amount":"125000.50"}
```

- Hộ phải ACTIVE; khoản thu phải tự nguyện và đã phát hành. Tiền dương, tối đa 17 chữ số nguyên/2 chữ số thập phân. Không áp dụng hạn mức công nợ bắt buộc; cho phép đóng nhiều lần.
- Thành công trả 201 với `id`, `feeId`, `householdId`, `amount` dạng chuỗi và `status`.
- Cùng actor/key và cùng nội dung trả giao dịch hiện có; khác nội dung trả 409. Payload chuẩn hóa theo giá trị tiền, không tin actor từ client. Khóa đợt/hộ và kiểm tra lại key trong transaction để chống gửi đồng thời.
- Dữ liệu sai trả 400; đợt không tồn tại trả 404; thiếu phiên/quyền hoặc CSRF bị từ chối bởi backend.

## Lịch sử, điều chỉnh và hủy

Các endpoint `/api/payments/history`, `/options`, `/{id}`, `PATCH /{id}` và `POST /{id}/cancel` hỗ trợ cả hai nguồn giao dịch. Với đóng góp, `householdFeeId` và `periodMonth` là null. Mốc thời gian trả UTC có `Z`; lọc ngày theo lịch Việt Nam.

Điều chỉnh/hủy bắt buộc lý do, giữ `original_amount`, trạng thái và audit before/after/người/thời điểm. Không xóa cứng; hủy lặp trả 409. Response điều chỉnh đóng góp có `amountDue=0.00`, `remainingAmount=0.00`, `paymentStatus=CONTRIBUTED`, `householdFeeId=null`.

## Thống kê

- Khoản tự nguyện có `collectionTrackingStatus=TRACKED`, `amountDue=0.00`, `amountOutstanding=0.00`; `amountCollected` là tổng tiền hiệu lực và `householdsPaid` là số hộ distinct đã góp. Các trường nghĩa vụ/đóng một phần/chưa đóng là null. Không xếp hộ chưa góp vào công nợ.
- Tổng `amountCollected` của báo cáo khoản thu cộng các khoản đã lọc, gồm đóng góp khi được chọn; các chỉ số phải thu/còn thiếu/trạng thái nghĩa vụ chỉ cộng khoản bắt buộc.
- Báo cáo theo hộ bổ sung `contributions` (id/feeId/feeName/amount/recordedAt/status) và `contributionTotal`. Tổng nghĩa vụ cũ giữ riêng. `voluntaryFeesNotTracked` giữ tương thích với giá trị 0.
- Khoản hủy còn trong lịch sử theo hộ nhưng không cộng tổng hoặc xuất Excel. Bộ lọc `feeId` áp dụng cho cả nghĩa vụ và đóng góp.
- Dashboard và chuỗi thời gian vẫn tổng hợp khoản bắt buộc; đóng góp có báo cáo riêng theo hộ/khoản thu và Excel.

## Dữ liệu

V18 chỉ thêm các cột nguồn nullable và CHECK/FK/index trong `payments`; không sửa migration cũ và không sửa giá trị giao dịch hiện có. Mỗi payment có nghĩa vụ bắt buộc hoặc đủ cặp đợt/hộ tự nguyện. Không dùng clean/repair/outOfOrder.
