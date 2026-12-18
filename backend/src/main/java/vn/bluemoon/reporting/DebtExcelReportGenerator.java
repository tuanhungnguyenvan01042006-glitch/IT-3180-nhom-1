package vn.bluemoon.reporting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class DebtExcelReportGenerator {
    private final JdbcTemplate jdbc;

    public DebtExcelReportGenerator(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    byte[] generate(String search, Long householdId, Long feeId, Long feeTypeId,
                    Long collectionPeriodId, String status, Boolean mandatory) {
        return ExcelReportWorkbook.generate("Không thể tạo báo cáo công nợ.", workbook -> {
            Sheet sheet = workbook.createSheet("Cong_no");
            String[] headers = {"Mã hộ", "Họ tên chủ hộ", "Căn hộ", "Khoản thu", "Loại phí",
                    "Kỳ thu", "Hạn đóng", "Phải đóng", "Đã đóng", "Còn thiếu", "Trạng thái thanh toán"};
            int rowIndex = ExcelReportWorkbook.writeHeaders(workbook, sheet, headers);
            List<Object> parameters = new ArrayList<>();
            StringBuilder where = new StringBuilder("WHERE f.published = TRUE AND ft.mandatory = TRUE");
            addFilters(where, parameters, search, householdId, feeId, feeTypeId, collectionPeriodId, status, mandatory);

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
                ExcelReportWorkbook.setText(excelRow, 0, row.householdCode());
                ExcelReportWorkbook.setText(excelRow, 1, row.headName());
                ExcelReportWorkbook.setText(excelRow, 2, row.apartmentNumber());
                ExcelReportWorkbook.setText(excelRow, 3, row.feeName());
                ExcelReportWorkbook.setText(excelRow, 4, row.feeTypeName());
                ExcelReportWorkbook.setDate(excelRow, 5, row.periodMonth());
                ExcelReportWorkbook.setDate(excelRow, 6, row.dueDate());
                ExcelReportWorkbook.setMoney(excelRow, 7, row.amountDue());
                ExcelReportWorkbook.setMoney(excelRow, 8, row.amountPaid());
                ExcelReportWorkbook.setMoney(excelRow, 9, remaining);
                ExcelReportWorkbook.setText(excelRow, 10, paymentStatus);
            }
            ExcelReportWorkbook.fitColumns(sheet, headers.length);
        });
    }

    private void addFilters(StringBuilder where, List<Object> parameters, String search,
                            Long householdId, Long feeId, Long feeTypeId, Long collectionPeriodId,
                            String status, Boolean mandatory) {
        if (search != null && !search.isBlank()) {
            where.append(" AND LOWER(CONCAT_WS(' ', h.code, r.full_name, a.apartment_number, f.name, ft.name)) LIKE ? ESCAPE '!'");
            parameters.add("%" + ExcelReportWorkbook.escapeLike(search.trim().toLowerCase()) + "%");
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
    }

    private record DebtRow(String householdCode, String headName, String apartmentNumber, String feeName,
                           String feeTypeName, LocalDate periodMonth, LocalDate dueDate,
                           BigDecimal amountDue, BigDecimal amountPaid) {}
}
