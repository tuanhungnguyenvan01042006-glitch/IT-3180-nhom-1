# Báo cáo Unit Testing BlueMoon

**Nhánh** `feature/codex-current` · **Ngày chạy** 16/12/2026 · **Backlog** [S06-T05](planning/sprints/Sprint_06_Backlog.md)

## Phạm vi và công cụ

- Backend dùng JDK 25, Maven Surefire, JUnit Jupiter và Mockito từ dependency hiện có. Test gọi trực tiếp service, dùng repository và JDBC giả lập, thực thi các bộ ánh xạ hàng với `ResultSet` giả lập khi cần. Test ngày dùng `Clock.fixed` theo giờ Việt Nam. `ResidentChangeService` nhận transaction manager giả lập để gọi logic nghiệp vụ.
- Frontend dùng Node.js v24.22.0, `node:test` và `node:assert/strict`. Gọi trực tiếp validation, tạo lệnh, định dạng tiền và xử lý dữ liệu thống kê. Các hàm xử lý thống kê được chuyển nguyên logic sang `statisticsReportModel.ts` để có thể import trực tiếp. Ca validation ngày cư trú hiện có được tách khỏi ca gọi API client.
- Các lượt chạy chỉ chọn unit test. Không khởi động database, Spring context, HTTP server hoặc trình duyệt.

## Lệnh chạy

Backend, từ thư mục `backend`:

```powershell
.\mvnw.cmd --batch-mode --offline '-Dtest=ApartmentValidationTests,*UnitTests' test
```

Frontend, từ thư mục `frontend`:

```powershell
node --test --test-name-pattern='^(unit:|form validation preserves|household and resident forms validate|household close command keeps|lost response retries|payment amount validation accepts)' tests/apartments.test.mjs tests/households.test.mjs tests/changes.test.mjs tests/payment-page.test.mjs tests/sprint02.test.mjs tests/statistics.test.mjs
.\node_modules\.bin\tsc.cmd --noEmit -p tsconfig.app.json
```

## Kết quả lần chạy cuối

| Thành phần | Ca hiện có | Ca bổ sung | Tổng | PASS | FAIL | Bỏ qua |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Backend | 27 | 41 | 68 | 68 | 0 | 0 |
| Frontend | 6 | 6 | 12 | 12 | 0 | 0 |
| **Tổng** | **33** | **47** | **80** | **80** | **0** | **0** |

Backend trả `BUILD SUCCESS` và Surefire báo 0 failures, 0 errors. Frontend báo 12 pass và TypeScript thoát với mã 0. Mỗi đầu vào tham số hóa được tính là một lượt chạy. Sáu ca frontend hiện có bao gồm phần validation ngày cư trú được tách từ ca kết hợp.

## Chi tiết ca kiểm thử

`AP` căn hộ · `RG` đăng ký · `FE` khoản thu · `PY` thanh toán · `HH` hộ · `RC` biến động nhân khẩu · `RS` cư trú · `UI` frontend.

| ID | Hàm/class | Đầu vào hoặc điều kiện | Mong đợi | Thực tế | Kết quả |
| --- | --- | --- | --- | --- | --- |
| AP-01 | `ApartmentRequests.Create.from` | Số căn hộ rỗng | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-02 | `ApartmentRequests.Create.from` | Số căn hộ chỉ khoảng trắng | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-03 | `ApartmentRequests.Create.from` | Số căn hộ A_01 | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-04 | `ApartmentRequests.Create.from` | Số căn hộ é01 | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-05 | `ApartmentRequests.Create.from` | Số căn hộ 33 ký tự | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-06 | `ApartmentRequests.Create.from` | Số căn hộ Ａ1 (chữ cái full-width) | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-07 | `ApartmentRequests.Create.from` | Tầng 0 | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-08 | `ApartmentRequests.Create.from` | Tầng −1 | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-09 | `ApartmentRequests.Create.from` | Tầng 5 | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-10 | `ApartmentRequests.Create.from` | Tầng 31 | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-11 | `ApartmentRequests.Create.from` | Tầng 1,2 | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-12 | `ApartmentRequests.Create.from` | Tầng chuỗi "6" | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-13 | `ApartmentRequests.Create.from` | Diện tích 39,99 | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-14 | `ApartmentRequests.Create.from` | Diện tích 350,01 | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-15 | `ApartmentRequests.Create.from` | Diện tích −1 | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-16 | `ApartmentRequests.Create.from` | Diện tích 40,001 | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-17 | `ApartmentRequests.Create.from` | Diện tích 100000000 | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-18 | `ApartmentRequests.Create.from` | Diện tích 1e2 | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-19 | `ApartmentRequests.Create.from` | Diện tích NaN | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-20 | `ApartmentRequests.Create.from` | Diện tích rỗng | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-21 | `ApartmentRequests.Create.from` | Diện tích 040 | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-22 | `ApartmentRequests.Create.from` | Diện tích số JSON 40,5 | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-23 | `ApartmentRequests.Create.from` | Thiếu tầng | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-24 | `ApartmentRequests.Create.from` | Thiếu diện tích | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-25 | `ApartmentRequests.Create.from` | Có trường actorId ngoài hợp đồng | Ném `ApartmentException` | Đã ném `ApartmentException` | PASS |
| AP-26 | `ApartmentRequests.Create.from` | Tầng 6/30, diện tích 40/350, số căn hộ có khoảng trắng hoặc 32 ký tự | Nhận giá trị biên và chuẩn hóa | `A-01`, `40.00`, `350.00` | PASS |
| AP-27 | `ApartmentRequests.Update.from` và `Update` | Cố đổi mã, version âm/sai kiểu/vượt giới hạn, diện tích 40,001 | Từ chối từng đầu vào | Tất cả đầu vào ném `ApartmentException` | PASS |
| RG-01 | `RegistrationService.register` | Tên hỗn hợp chữ hoa/thường, họ tên có khoảng trắng, mật khẩu 72 byte UTF-8 | Chuẩn hóa, băm mật khẩu, tạo `PENDING` | Lưu đúng dữ liệu và trả ID 42, BCrypt đối chiếu đúng | PASS |
| RG-02 | `RegistrationService.register` | Username đã tồn tại sau chuẩn hóa | `DuplicateUsernameException`, không lưu | Đúng ngoại lệ, không gọi lưu | PASS |
| RG-03 | `RegistrationService.register` | Username mới, số điện thoại trùng | `DuplicatePhoneNumberException`, không lưu | Đúng ngoại lệ, không gọi lưu | PASS |
| RG-04 | `RegistrationService.register` | Mật khẩu 73 byte UTF-8 | Từ chối trước khi truy cập repository | `IllegalArgumentException`, không tương tác repository | PASS |
| FE-01 | `FeeCalculationService.preview` | 40,00 m² × 2.500,00 | Giữ diện tích và đơn giá, số tiền 100000.00 | Trả đúng snapshot và 100000.00 | PASS |
| FE-02 | `FeeCalculationService.preview` | 350,00 m² × 16.500,00 | Giữ diện tích và đơn giá, số tiền 5775000.00 | Trả đúng snapshot và 5775000.00 | PASS |
| FE-03 | `FeeCalculationService.preview` | 40,05 m² × 2.500,10 | Giữ diện tích và đơn giá, số tiền 100129.01 | Trả đúng snapshot và 100129.01 | PASS |
| FE-04 | `FeeCalculationService.preview` | Khoản tự nguyện, đơn giá null | Danh sách phải thu rỗng | Danh sách rỗng, không truy vấn hộ | PASS |
| FE-05 | `FeeCalculationService.publish` | Preview bắt buộc còn đúng | Lưu snapshot và tiền trước khi đánh dấu phát hành | Ghi 40.05, 2500.10 và 100129.01 theo đúng thứ tự | PASS |
| FE-06 | `FeeCalculationService.publish` | Preview dùng đơn giá cũ | 409, không ghi | 409, không ghi | PASS |
| FE-07 | `FeeCalculationService.publish` | Khoản tự nguyện, danh sách rỗng | Phát hành và không tạo khoản phải thu | Cập nhật phát hành, không chèn khoản phải thu | PASS |
| FE-08 | `FeeCalculationService.publish` | Khoản tự nguyện có dòng nghĩa vụ | 400, không ghi | 400, không ghi | PASS |
| FE-09 | `FeeService.updateType` | Đơn giá dịch vụ 2499.99 | 400 trước truy cập JDBC | 400, không tương tác JDBC | PASS |
| FE-10 | `FeeService.updateType` | Đơn giá dịch vụ 16500.01 | 400 trước truy cập JDBC | 400, không tương tác JDBC | PASS |
| FE-11 | `FeeService.updateType` | Đơn giá dịch vụ 2500.001 | 400 trước truy cập JDBC | 400, không tương tác JDBC | PASS |
| PY-01 | `PaymentService.record` | Phải thu 100, nộp 40.25 | Giao dịch 40.25, còn 59.75, thanh toán một phần | Lệnh ghi đúng và trả `PARTIALLY_PAID`, còn 59.75 | PASS |
| PY-02 | `PaymentService.record` | Còn 59.75, nộp 59.76 | 409, không chèn | 409, không chèn | PASS |
| PY-03 | `PaymentService.record` | Khóa cũ, 40.5 tương đương 40.50 | Trả giao dịch cũ, không chèn lại | ID 11, số tiền 40.50, còn 59.50, không chèn | PASS |
| PY-04 | `PaymentService.record` | Khóa cũ, số tiền đã đổi | 409, không chèn | 409, không chèn | PASS |
| PY-05 | `PaymentService.record` | Số tiền 0.00 | 400 trước truy cập JDBC | 400, không tương tác JDBC | PASS |
| PY-06 | `PaymentService.record` | Số tiền −0.01 | 400 trước truy cập JDBC | 400, không tương tác JDBC | PASS |
| PY-07 | `PaymentService.record` | Số tiền 1.001 | 400 trước truy cập JDBC | 400, không tương tác JDBC | PASS |
| PY-08 | `PaymentService.record` | Số tiền 100000000000000000.00 | 400 trước truy cập JDBC | 400, không tương tác JDBC | PASS |
| PY-09 | `PaymentService.adjust` | 40.25 → 75.00, giao dịch khác 25.00, phải thu 100.00 | Vừa đủ số dư, lưu original và audit | `PAID`, còn 0.00, original 40.25, audit `ADJUST` | PASS |
| PY-10 | `PaymentService.adjust` | Điều chỉnh thành 75.01, giao dịch khác 25.00 | 409, không ghi | 409, không ghi | PASS |
| PY-11 | `PaymentService.cancel` | Hủy lần nộp 40.25 đang hiệu lực | Tiền giao dịch 0, phục hồi công nợ 100.00, lưu audit | `CANCELLED`, `UNPAID`, còn 100.00, audit `CANCEL` | PASS |
| PY-12 | `PaymentService.cancel` | Giao dịch đã hủy | 409, không ghi | 409, không ghi | PASS |
| HH-01 | `HouseholdService.activate` | Hộ nháp, căn hộ trống, nhân khẩu hoạt động thuộc hộ | Kích hoạt hộ và gán chủ hộ đúng ngày | `ACTIVE`, chủ hộ 9, ngày 16/12/2026 | PASS |
| HH-02 | `HouseholdService.activate` | Version không khớp | `STALE_VERSION`, hộ giữ trạng thái nháp | Đúng mã lỗi, không kiểm tra hoặc đổi nhân khẩu | PASS |
| HH-03 | `HouseholdService.activate` | Chủ hộ được chọn thuộc hộ khác | `INVALID_HEAD`, không đổi hộ/quan hệ | Đúng mã lỗi, hộ nháp và quan hệ `CHILD` | PASS |
| HH-04 | `HouseholdService.activate` | Căn hộ đã có hộ hoạt động | `ACTIVE_HOUSEHOLD_EXISTS`, hộ giữ trạng thái nháp | Đúng mã lỗi, không truy cập repository nhân khẩu | PASS |
| RC-01 | `ResidentChangeService.execute` | Đổi chủ hộ 9 sang 10, khai báo đầy đủ quan hệ | Đổi đúng hai quan hệ và lưu lịch sử | Chủ hộ 10, người cũ là `PARENT`, có hai mục lịch sử | PASS |
| RC-02 | `ResidentChangeService.execute` | Đổi chủ hộ nhưng thiếu quan hệ của người cũ | `INVALID_RELATIONSHIPS`, không ghi lịch sử | Đúng mã lỗi, chủ hộ vẫn là 9 | PASS |
| RC-03 | `ResidentChangeService.execute` | Tách nhân khẩu 10 sang căn hộ trống | Hai hộ có chủ hộ riêng, lịch sử chỉ đúng hộ đích | Hộ nguồn chủ hộ 9, hộ đích hoạt động với chủ hộ 10 | PASS |
| RC-04 | `ResidentChangeService.execute` | Chọn tách hết nhân khẩu | `INVALID_MEMBERS`, không tạo hộ mới | Đúng mã lỗi, nhân khẩu vẫn thuộc hộ nguồn | PASS |
| RC-05 | `ResidentChangeService.execute` | Ngày hiệu lực trước hôm nay tại Việt Nam | Từ chối trường `effectiveOn` | Đúng trường lỗi, không truy cập hộ/nhân khẩu | PASS |
| RS-01 | `ResidenceService.create` | Ngày bắt đầu = ngày kết thúc = hôm nay tại Việt Nam | Có hiệu lực ở cả hai đầu mút | `ACTIVE`, giữ đúng hai mốc ngày | PASS |
| RS-02 | `ResidenceService.create` | Bắt đầu ngày mai, không có ngày kết thúc | Lịch sắp tới, ngày kết thúc null | `SCHEDULED`, ngày kết thúc null | PASS |
| RS-03 | `ResidenceService.create` | Ngày kết thúc trước ngày bắt đầu | Lỗi trường `endDate` trước truy cập repository | Đúng trường lỗi, không truy cập repository | PASS |
| RS-04 | `ResidenceService.create` | Repository báo trùng tại mốc chung | `RESIDENCE_OVERLAP`, không lưu | Đúng mã lỗi, không lưu | PASS |
| RS-05 | `ResidenceService.end` | Kết thúc hồ sơ mở vào ngày mai | Lỗi trường `endDate`, giữ ngày kết thúc null | Đúng trường lỗi, không flush | PASS |
| UI-01 | `validateDraft` | Biên diện tích 40–350, tầng 6–30, số căn hộ hợp lệ và sai định dạng | Chấp nhận biên, trả lỗi đúng trường | Tất cả kiểm tra hợp lệ và lỗi đều đúng trường | PASS |
| UI-02 | `PendingChange.prepare` | Gửi lại với cùng dữ liệu, đổi đầu vào, xóa lệnh chờ | Giữ khóa và payload khi gửi lại, đổi khóa khi cần | Khóa/payload giữ nguyên khi retry, tạo khóa mới khi đổi/xóa | PASS |
| UI-03 | `validateHouseholdDraft` / `validateResidentDraft` | Form hợp lệ, ghi chú quá dài, thiếu căn hộ, ngày sinh/CCCD sai | Chấp nhận dữ liệu hợp lệ và báo lỗi đúng trường | Form hợp lệ trả rỗng, từng lỗi trả đúng trường | PASS |
| UI-04 | `createHouseholdCloseCommand` | ID lớn, múi giờ Việt Nam, lý do có khoảng trắng | Giữ ID/version, chuẩn hóa ngày và lý do | Đúng đường dẫn, payload và chữ ký lệnh | PASS |
| UI-05 | `validPaymentAmount` | 0.01, cùng/vượt số dư, số lớn, âm, sai định dạng | So sánh chính xác, từ chối dữ liệu lỗi | Đúng cả số lớn hơn giới hạn số nguyên an toàn | PASS |
| UI-06 | `validateResidence` | Ngày mở, cùng ngày, ngày không có thật, ngày kết thúc trước ngày bắt đầu | Chấp nhận hai biên hợp lệ và báo lỗi đúng trường | Hai đầu vào hợp lệ và hai lỗi ngày đúng kỳ vọng | PASS |
| UI-07 | `sumMoney` | Số lớn, phần lẻ và mảng rỗng | Cộng chính xác bằng đơn vị nhỏ nhất | 9007199254741006.00 và 0.00 | PASS |
| UI-08 | `getReportRows` / `outstanding` | Thống kê toàn chung cư, nhiều khoản phí | Giữ thứ tự và công nợ của từng khoản | Đúng thứ tự 8, 7 và số còn thiếu 0.00, 50.00 | PASS |
| UI-09 | `getReportRows` / `outstanding` | Hộ có nghĩa vụ khớp và không khớp bộ lọc phí | Chỉ nối dòng hợp lệ, dùng số tiền của hộ | Một dòng khớp, đã thu 25.00, còn thiếu 75.00 | PASS |
| UI-10 | `getReportRows` | Đóng góp đã hủy, đã điều chỉnh và ngoài bộ lọc | Giữ lịch sử hủy, loại tiền hủy khỏi tổng | Hai nhóm 9007199254740994.00 và 0.00, bỏ ngoài bộ lọc | PASS |
| UI-11 | `formatVnd` | 9007199254740993.10 và 0.00 | Hiển thị tiền Việt chính xác | 9.007.199.254.740.993,1 đ và 0 đ | PASS |
| UI-12 | `validPaymentAmount` | Số dư rỗng, NaN, số mũ, âm, quá hai chữ số lẻ hoặc bằng 0 | Từ chối khoản nộp 0.01 trong từng trường hợp | Tất cả trả false | PASS |

## Lỗi phát hiện và phạm vi chưa kiểm thử

- Chưa phát hiện lỗi nghiệp vụ trong các ca đã chạy. Lượt backend đầu có 1 failure và 5 errors do fixture khoản thu trải mảng cột thành các phần tử riêng. Đã sửa fixture để gọi bộ ánh xạ hàng thật với `ResultSet` giả lập. Các kỳ vọng nghiệp vụ được giữ nguyên.
- Maven ghi cảnh báo về kiểu generic trong test và cơ chế tự nạp agent Mockito trên JDK 25. Lượt cuối vẫn chạy đủ 68 ca backend.
- Phạm vi kiểm thử tiếp theo gồm hành vi transaction, rollback, tranh chấp đồng thời, khóa và ràng buộc DB, Flyway, Spring Security/phân quyền, tích hợp API/CSRF, E2E và Security Testing. Kết quả hiện tại cũng chưa xác nhận mọi nhánh lỗi backend hoặc tương tác giao diện.
