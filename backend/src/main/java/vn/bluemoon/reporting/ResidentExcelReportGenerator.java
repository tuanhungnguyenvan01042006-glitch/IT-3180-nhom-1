package vn.bluemoon.reporting;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class ResidentExcelReportGenerator {
    private final JdbcTemplate jdbc;

    public ResidentExcelReportGenerator(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    byte[] generate(Long householdId, String status, String search, LocalDate fromDate, LocalDate toDate) {
        return ExcelReportWorkbook.generate("Không thể tạo báo cáo nhân khẩu.", workbook -> {
            writeResidents(workbook, householdId, status, search);
            writeChanges(workbook, householdId, status, search, fromDate, toDate);
        });
    }

    private void writeResidents(org.apache.poi.ss.usermodel.Workbook workbook, Long householdId,
                                String status, String search) {
        Sheet sheet = workbook.createSheet("Nhan_khau");
        String[] headers = {"Mã hộ", "Căn hộ", "Họ và tên", "Ngày sinh", "Giới tính",
                "Quan hệ", "Trạng thái nhân khẩu", "Loại cư trú", "Ngày bắt đầu", "Ngày kết thúc", "Trạng thái cư trú"};
        int rowIndex = ExcelReportWorkbook.writeHeaders(workbook, sheet, headers);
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
            parameters.add("%" + ExcelReportWorkbook.escapeLike(search.trim().toLowerCase()) + "%");
        }
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        parameters.add(0, today);
        parameters.add(0, today);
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
        for (ResidentRow value : rows) {
            Row row = sheet.createRow(rowIndex++);
            ExcelReportWorkbook.setText(row, 0, value.householdCode());
            ExcelReportWorkbook.setText(row, 1, value.apartmentNumber());
            ExcelReportWorkbook.setText(row, 2, value.fullName());
            ExcelReportWorkbook.setDate(row, 3, value.dateOfBirth());
            ExcelReportWorkbook.setText(row, 4, residentGenderLabel(value.gender()));
            ExcelReportWorkbook.setText(row, 5, residentRelationshipLabel(value.relationship()));
            ExcelReportWorkbook.setText(row, 6, residentStatusLabel(value.status()));
            ExcelReportWorkbook.setText(row, 7, residenceTypeLabel(value.residenceType()));
            ExcelReportWorkbook.setDate(row, 8, value.residenceStart());
            ExcelReportWorkbook.setDate(row, 9, value.residenceEnd());
            ExcelReportWorkbook.setText(row, 10, value.residenceType() == null ? "Không có hồ sơ"
                    : value.residenceCancelled() ? "Đã hủy" : "Đang hiệu lực");
        }
        ExcelReportWorkbook.fitColumns(sheet, headers.length);
    }

    private void writeChanges(org.apache.poi.ss.usermodel.Workbook workbook, Long householdId, String status,
                              String search, LocalDate fromDate, LocalDate toDate) {
        Sheet sheet = workbook.createSheet("Bien_dong");
        String[] headers = {"Ngày biến động", "Mã nhân khẩu", "Loại biến động", "Mã hộ nguồn", "Mã hộ đích"};
        int rowIndex = ExcelReportWorkbook.writeHeaders(workbook, sheet, headers);
        StringBuilder where = new StringBuilder();
        List<Object> parameters = new ArrayList<>();
        if (fromDate != null) {
            where.append(where.isEmpty() ? " WHERE " : " AND ").append("effective_on >= ?");
            parameters.add(fromDate);
        }
        if (toDate != null) {
            where.append(where.isEmpty() ? " WHERE " : " AND ").append("effective_on <= ?");
            parameters.add(toDate);
        }
        if (householdId != null) {
            where.append(where.isEmpty() ? " WHERE " : " AND ")
                    .append("(from_household_id = ? OR to_household_id = ?)");
            parameters.add(householdId);
            parameters.add(householdId);
        }
        if (status != null && !status.isBlank()) {
            where.append(where.isEmpty() ? " WHERE " : " AND ").append("cr.status=?");
            parameters.add(status);
        }
        if (search != null && !search.isBlank()) {
            where.append(where.isEmpty() ? " WHERE " : " AND ").append("LOWER(cr.full_name) LIKE ? ESCAPE '!'");
            parameters.add("%" + ExcelReportWorkbook.escapeLike(search.trim().toLowerCase(java.util.Locale.ROOT)) + "%");
        }
        List<ChangeRow> rows = jdbc.query("""
                SELECT effective_on, resident_id, change_type, from_household_id, to_household_id
                FROM resident_changes rc JOIN residents cr ON cr.id=rc.resident_id
                """ + where + " ORDER BY effective_on DESC, rc.id DESC",
                (rs, row) -> new ChangeRow(
                        rs.getObject(1, LocalDate.class), rs.getLong(2), rs.getString(3),
                        rs.getObject(4, Long.class), rs.getObject(5, Long.class)),
                parameters.toArray());
        for (ChangeRow value : rows) {
            Row row = sheet.createRow(rowIndex++);
            ExcelReportWorkbook.setDate(row, 0, value.effectiveOn());
            ExcelReportWorkbook.setText(row, 1, Long.toString(value.residentId()));
            ExcelReportWorkbook.setText(row, 2, changeLabel(value.type()));
            ExcelReportWorkbook.setText(row, 3, value.fromHouseholdId() == null ? "" : Long.toString(value.fromHouseholdId()));
            ExcelReportWorkbook.setText(row, 4, value.toHouseholdId() == null ? "" : Long.toString(value.toHouseholdId()));
        }
        ExcelReportWorkbook.fitColumns(sheet, headers.length);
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

    private record ResidentRow(String householdCode, String apartmentNumber, String fullName, LocalDate dateOfBirth,
                               String gender, String relationship, String status, String residenceType,
                               LocalDate residenceStart, LocalDate residenceEnd, boolean residenceCancelled) {}

    private record ChangeRow(LocalDate effectiveOn, long residentId, String type,
                             Long fromHouseholdId, Long toHouseholdId) {}
}
