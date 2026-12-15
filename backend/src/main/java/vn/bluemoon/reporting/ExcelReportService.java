package vn.bluemoon.reporting;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
@org.springframework.transaction.annotation.Transactional(readOnly = true)
public class ExcelReportService {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final JdbcTemplate jdbc;

    public ExcelReportService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public byte[] debtReport(String search, Long householdId, Long feeId, Long feeTypeId,
                             Long collectionPeriodId, String status, Boolean mandatory) {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Cong_no");
            String[] headers = {"Mã hộ", "Họ tên chủ hộ", "Căn hộ", "Khoản thu", "Loại phí",
                    "Kỳ thu", "Hạn đóng", "Phải đóng", "Đã đóng", "Còn thiếu", "Trạng thái thanh toán"};
            int rowIndex = writeHeaders(workbook, sheet, headers);

            StringBuilder where = new StringBuilder("""
                    WHERE f.published = TRUE AND ft.mandatory = TRUE
                    """);
            List<Object> parameters = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                where.append(" AND LOWER(CONCAT_WS(' ', h.code, r.full_name, a.apartment_number, f.name, ft.name)) LIKE ? ESCAPE '!'");
                parameters.add("%" + escapeLike(search.trim().toLowerCase()) + "%");
            }
            if (householdId != null) {
                where.append(" AND h.id = ?");
                parameters.add(householdId);
            }
            if (feeId != null) {
                where.append(" AND f.id = ?");
                parameters.add(feeId);
            }
            if (feeTypeId != null) {
                where.append(" AND ft.id = ?");
                parameters.add(feeTypeId);
            }
            if (collectionPeriodId != null) {
                where.append(" AND cp.id = ?");
                parameters.add(collectionPeriodId);
            }
            if (mandatory != null) {
                where.append(" AND ft.mandatory = ?");
                parameters.add(mandatory);
            }
            if (status != null && !status.isBlank()) {
                switch (status) {
                    case "UNPAID" -> where.append(" AND COALESCE(p.paid_amount, 0) = 0");
                    case "PARTIALLY_PAID" -> where.append(" AND COALESCE(p.paid_amount, 0) > 0 AND COALESCE(p.paid_amount, 0) < hf.amount");
                    case "PAID" -> where.append(" AND COALESCE(p.paid_amount, 0) >= hf.amount");
                    default -> throw new IllegalArgumentException("Trạng thái thanh toán không hợp lệ.");
                }
            }

            List<DebtRow> rows = jdbc.query("""
                    SELECT h.code, r.full_name, a.apartment_number, f.name, ft.name,
                           cp.period_month, f.due_date, hf.amount, COALESCE(p.paid_amount, 0)
                    FROM household_fees hf
                    JOIN households h ON h.id = hf.household_id
                    JOIN apartments a ON a.id = h.apartment_id
                    LEFT JOIN residents r ON r.id = h.head_resident_id
                    JOIN fees f ON f.id = hf.fee_id
                    JOIN fee_types ft ON ft.id = f.fee_type_id
                    JOIN collection_periods cp ON cp.id = f.collection_period_id
                    LEFT JOIN (
                        SELECT household_fee_id, SUM(amount) AS paid_amount
                        FROM payments
                        WHERE status <> 'CANCELLED'
                        GROUP BY household_fee_id
                    ) p ON p.household_fee_id = hf.id
                    """ + where + " ORDER BY cp.period_month DESC, h.code ASC, f.id ASC",
                    (rs, row) -> new DebtRow(
                            rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                            rs.getString(5), rs.getObject(6, LocalDate.class), rs.getObject(7, LocalDate.class),
                            rs.getBigDecimal(8), rs.getBigDecimal(9)),
                    parameters.toArray());

            for (DebtRow row : rows) {
                BigDecimal remaining = row.amountDue().subtract(row.amountPaid()).max(BigDecimal.ZERO);
                String paymentStatus = row.amountPaid().signum() == 0 ? "Chưa thanh toán"
                        : remaining.signum() == 0 ? "Đã thanh toán đủ" : "Thanh toán một phần";
                Row excelRow = sheet.createRow(rowIndex++);
                setText(excelRow, 0, row.householdCode());
                setText(excelRow, 1, row.headName());
                setText(excelRow, 2, row.apartmentNumber());
                setText(excelRow, 3, row.feeName());
                setText(excelRow, 4, row.feeTypeName());
                setDate(excelRow, 5, row.periodMonth(), workbook);
                setDate(excelRow, 6, row.dueDate(), workbook);
                setMoney(excelRow, 7, row.amountDue(), workbook);
                setMoney(excelRow, 8, row.amountPaid(), workbook);
                setMoney(excelRow, 9, remaining, workbook);
                setText(excelRow, 10, paymentStatus);
            }
            fitColumns(sheet, headers.length);
            return toBytes(workbook);
        } catch (Exception exception) {
            throw new IllegalStateException("Không thể tạo báo cáo công nợ.", exception);
        }
    }

    public byte[] contributionReport(Long feeTypeId, Long periodId, Boolean mandatory) {
        return contributionReport(feeTypeId, periodId, mandatory, null);
    }

    public byte[] contributionReport(Long feeTypeId, Long periodId, Boolean mandatory, Long householdId) {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Dong_gop");
            String[] headers = {"Mã hộ", "Căn hộ", "Chủ hộ", "Đợt đóng góp", "Số tiền đóng góp", "Thời gian ghi nhận"};
            int rowIndex = writeHeaders(workbook, sheet, headers);
            List<Object> parameters = new ArrayList<>();
            String where = " WHERE f.published=TRUE AND p.status <> 'CANCELLED'";
            if (feeTypeId != null) { where += " AND f.fee_type_id=?"; parameters.add(feeTypeId); }
            if (periodId != null) { where += " AND f.collection_period_id=?"; parameters.add(periodId); }
            if (householdId != null) { where += " AND p.voluntary_household_id=?"; parameters.add(householdId); }
            if (Boolean.TRUE.equals(mandatory)) where += " AND 1=0";
            var rows = jdbc.queryForList("""
                    SELECT h.code,a.apartment_number,r.full_name,f.name,p.amount,p.recorded_at
                    FROM payments p JOIN fees f ON f.id=p.voluntary_fee_id
                    JOIN households h ON h.id=p.voluntary_household_id
                    JOIN apartments a ON a.id=h.apartment_id
                    LEFT JOIN residents r ON r.id=h.head_resident_id
                    """ + where + " ORDER BY p.recorded_at,p.id", parameters.toArray());
            for (var values : rows) {
                Row row = sheet.createRow(rowIndex++);
                var ordered = new ArrayList<>(values.values());
                for (int i=0; i<4; i++) setText(row,i,(String)ordered.get(i));
                setMoney(row,4,(BigDecimal)ordered.get(4),workbook);
                Object timestamp = ordered.get(5);
                java.time.LocalDateTime recordedAt = timestamp instanceof java.sql.Timestamp t ? t.toLocalDateTime() : (java.time.LocalDateTime)timestamp;
                setText(row,5,recordedAt.plusHours(7).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")));
            }
            fitColumns(sheet, headers.length);
            return toBytes(workbook);
        } catch (Exception exception) {
            throw new IllegalStateException("Không thể tạo báo cáo đóng góp.", exception);
        }
    }

    public byte[] residentReport(Long householdId, String status, String search, LocalDate fromDate, LocalDate toDate) {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Nhan_khau");
            String[] headers = {"Mã hộ", "Căn hộ", "Họ và tên", "Ngày sinh", "Giới tính",
                    "Quan hệ", "Trạng thái nhân khẩu", "Loại cư trú", "Ngày bắt đầu", "Ngày kết thúc", "Trạng thái cư trú"};
            int rowIndex = writeHeaders(workbook, sheet, headers);

            StringBuilder where = new StringBuilder(" WHERE h.status = 'ACTIVE'");
            List<Object> parameters = new ArrayList<>();
            if (householdId != null) {
                where.append(" AND h.id = ?");
                parameters.add(householdId);
            }
            if (status != null && !status.isBlank()) {
                if (!List.of("ACTIVE", "INACTIVE").contains(status)) throw new IllegalArgumentException("Trạng thái nhân khẩu không hợp lệ.");
                where.append(" AND r.status = ?");
                parameters.add(status);
            }
            if (search != null && !search.isBlank()) {
                where.append(" AND LOWER(r.full_name) LIKE ? ESCAPE '!'");
                parameters.add("%" + escapeLike(search.trim().toLowerCase()) + "%");
            }
            LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
            parameters.add(0, today); parameters.add(0, today);
            List<ResidentRow> rows = jdbc.query("""
                    SELECT h.code, a.apartment_number, r.full_name, r.date_of_birth, r.gender,
                           r.relationship, r.status, rr.type, rr.start_date, rr.end_date, rr.cancelled_at
                    FROM residents r
                    JOIN households h ON h.id = r.household_id
                    JOIN apartments a ON a.id = h.apartment_id
                    LEFT JOIN residence_records rr ON rr.id = (
                        SELECT current_rr.id FROM residence_records current_rr
                        WHERE current_rr.resident_id=r.id AND current_rr.cancelled_at IS NULL
                          AND current_rr.start_date <= ? AND (current_rr.end_date IS NULL OR current_rr.end_date >= ?)
                        ORDER BY current_rr.start_date DESC,current_rr.id DESC LIMIT 1)
                    """ + where + " ORDER BY h.code ASC, r.full_name ASC, rr.start_date DESC",
                    (rs, row) -> new ResidentRow(
                            rs.getString(1), rs.getString(2), rs.getString(3), rs.getObject(4, LocalDate.class),
                            rs.getString(5), rs.getString(6), rs.getString(7), rs.getString(8),
                            rs.getObject(9, LocalDate.class), rs.getObject(10, LocalDate.class),
                            rs.getTimestamp(11) != null),
                    parameters.toArray());
            for (ResidentRow row : rows) {
                Row excelRow = sheet.createRow(rowIndex++);
                setText(excelRow, 0, row.householdCode());
                setText(excelRow, 1, row.apartmentNumber());
                setText(excelRow, 2, row.fullName());
                setDate(excelRow, 3, row.dateOfBirth(), workbook);
                setText(excelRow, 4, residentGenderLabel(row.gender()));
                setText(excelRow, 5, residentRelationshipLabel(row.relationship()));
                setText(excelRow, 6, residentStatusLabel(row.status()));
                setText(excelRow, 7, residenceTypeLabel(row.residenceType()));
                setDate(excelRow, 8, row.residenceStart(), workbook);
                setDate(excelRow, 9, row.residenceEnd(), workbook);
                setText(excelRow, 10, row.residenceType() == null ? "Không có hồ sơ" : row.residenceCancelled() ? "Đã hủy" : "Đang hiệu lực");
            }
            fitColumns(sheet, headers.length);

            Sheet changes = workbook.createSheet("Bien_dong");
            String[] changeHeaders = {"Ngày biến động", "Mã nhân khẩu", "Loại biến động", "Mã hộ nguồn", "Mã hộ đích"};
            int changeRow = writeHeaders(workbook, changes, changeHeaders);
            StringBuilder changeWhere = new StringBuilder();
            List<Object> changeParameters = new ArrayList<>();
            if (fromDate != null) {
                changeWhere.append(changeWhere.isEmpty() ? " WHERE " : " AND ").append("effective_on >= ?");
                changeParameters.add(fromDate);
            }
            if (toDate != null) {
                changeWhere.append(changeWhere.isEmpty() ? " WHERE " : " AND ").append("effective_on <= ?");
                changeParameters.add(toDate);
            }
            if (householdId != null) {
                changeWhere.append(changeWhere.isEmpty() ? " WHERE " : " AND ")
                        .append("(from_household_id = ? OR to_household_id = ?)");
                changeParameters.add(householdId);
                changeParameters.add(householdId);
            }
            if (status != null && !status.isBlank()) {
                changeWhere.append(changeWhere.isEmpty() ? " WHERE " : " AND ").append("cr.status=?");
                changeParameters.add(status);
            }
            if (search != null && !search.isBlank()) {
                changeWhere.append(changeWhere.isEmpty() ? " WHERE " : " AND ").append("LOWER(cr.full_name) LIKE ? ESCAPE '!'");
                changeParameters.add("%" + escapeLike(search.trim().toLowerCase(java.util.Locale.ROOT)) + "%");
            }
            List<ChangeRow> changeRows = jdbc.query("""
                    SELECT effective_on, resident_id, change_type, from_household_id, to_household_id
                    FROM resident_changes rc JOIN residents cr ON cr.id=rc.resident_id
                    """ + changeWhere + " ORDER BY effective_on DESC, rc.id DESC",
                    (rs, row) -> new ChangeRow(
                            rs.getObject(1, LocalDate.class), rs.getLong(2), rs.getString(3),
                            rs.getObject(4, Long.class), rs.getObject(5, Long.class)),
                    changeParameters.toArray());
            for (ChangeRow row : changeRows) {
                Row excelRow = changes.createRow(changeRow++);
                setDate(excelRow, 0, row.effectiveOn(), workbook);
                setText(excelRow, 1, Long.toString(row.residentId()));
                setText(excelRow, 2, changeLabel(row.type()));
                setText(excelRow, 3, row.fromHouseholdId() == null ? "" : Long.toString(row.fromHouseholdId()));
                setText(excelRow, 4, row.toHouseholdId() == null ? "" : Long.toString(row.toHouseholdId()));
            }
            fitColumns(changes, changeHeaders.length);
            return toBytes(workbook);
        } catch (Exception exception) {
            throw new IllegalStateException("Không thể tạo báo cáo nhân khẩu.", exception);
        }
    }

    private int writeHeaders(Workbook workbook, Sheet sheet, String[] headers) {
        Row title = sheet.createRow(0);
        title.createCell(0).setCellValue(headers.length > 0 ? sheet.getSheetName().replace('_', ' ') : "");
        CellStyle titleStyle = workbook.createCellStyle();
        Font titleFont = workbook.createFont();
        titleFont.setBold(true);
        titleFont.setFontHeightInPoints((short) 14);
        titleFont.setColor(IndexedColors.DARK_BLUE.getIndex());
        titleStyle.setFont(titleFont);
        title.getCell(0).setCellStyle(titleStyle);

        Row header = sheet.createRow(1);
        CellStyle headerStyle = workbook.createCellStyle();
        headerStyle.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        headerStyle.setBorderBottom(BorderStyle.THIN);
        Font headerFont = workbook.createFont();
        headerFont.setBold(true);
        headerFont.setColor(IndexedColors.DARK_BLUE.getIndex());
        headerStyle.setFont(headerFont);
        for (int index = 0; index < headers.length; index++) {
            Cell cell = header.createCell(index);
            cell.setCellValue(headers[index]);
            cell.setCellStyle(headerStyle);
        }
        sheet.createFreezePane(0, 2);
        return 2;
    }

    private void fitColumns(Sheet sheet, int columns) {
        for (int index = 0; index < columns; index++) { sheet.autoSizeColumn(index); sheet.setColumnWidth(index, Math.min(sheet.getColumnWidth(index) + 512, 12000)); }
    }

    private void setText(Row row, int column, String value) {
        String safe = sanitizeText(value);
        row.createCell(column).setCellValue(safe);
    }

    private void setDate(Row row, int column, LocalDate value, Workbook workbook) {
        if (value == null) {
            setText(row, column, "");
            return;
        }
        Cell cell = row.createCell(column);
        cell.setCellValue(value.format(DATE_FORMAT));

    }

    private void setMoney(Row row, int column, BigDecimal value, Workbook workbook) {
        Cell cell = row.createCell(column);
        cell.setCellValue(value == null ? "0.00" : value.toPlainString());

    }

    private String sanitizeText(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        if (!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0) trimmed = "'" + trimmed;
        return trimmed.replace("\r", " ").replace("\n", " ");
    }

    private String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private byte[] toBytes(Workbook workbook) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        workbook.write(output);
        return output.toByteArray();
    }

    private String residentGenderLabel(String value) {
        return switch (value) {
            case "MALE" -> "Nam";
            case "FEMALE" -> "Nữ";
            case "OTHER" -> "Khác";
            default -> "Chưa xác định";
        };
    }

    private String residentRelationshipLabel(String value) {
        return switch (value) {
            case "HEAD" -> "Chủ hộ";
            case "SPOUSE" -> "Vợ/chồng";
            case "CHILD" -> "Con";
            case "PARENT" -> "Cha/mẹ";
            case "SIBLING" -> "Anh/chị/em";
            case "GRANDPARENT" -> "Ông/bà";
            case "GRANDCHILD" -> "Cháu";
            default -> "Khác";
        };
    }

    private String residentStatusLabel(String value) {
        return "ACTIVE".equals(value) ? "Đang hoạt động" : "Ngừng hoạt động";
    }

    private String residenceTypeLabel(String value) {
        if (value == null) return "";
        return "TEMPORARY_STAY".equals(value) ? "Tạm trú" : "Tạm vắng";
    }

    private String changeLabel(String value) {
        return switch (value) {
            case "ADD" -> "Thêm nhân khẩu";
            case "MOVE_IN" -> "Chuyển đến";
            case "MOVE_OUT" -> "Chuyển đi";
            case "TRANSFER" -> "Chuyển hộ";
            case "HEAD_CHANGE" -> "Thay đổi chủ hộ";
            case "SPLIT" -> "Tách hộ";
            default -> value;
        };
    }

    private record DebtRow(String householdCode, String headName, String apartmentNumber, String feeName,
                           String feeTypeName, LocalDate periodMonth, LocalDate dueDate,
                           BigDecimal amountDue, BigDecimal amountPaid) {}
    private record ResidentRow(String householdCode, String apartmentNumber, String fullName, LocalDate dateOfBirth,
                               String gender, String relationship, String status, String residenceType,
                               LocalDate residenceStart, LocalDate residenceEnd, boolean residenceCancelled) {}
    private record ChangeRow(LocalDate effectiveOn, long residentId, String type, Long fromHouseholdId, Long toHouseholdId) {}
}
