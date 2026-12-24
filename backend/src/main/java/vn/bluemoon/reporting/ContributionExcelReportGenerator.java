package vn.bluemoon.reporting;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class ContributionExcelReportGenerator {
    private static final DateTimeFormatter RECORDED_AT_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private final JdbcTemplate jdbc;

    public ContributionExcelReportGenerator(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    byte[] generate(Long feeTypeId, Long periodId, Boolean mandatory, Long householdId) {
        return ExcelReportWorkbook.generate("Không thể tạo báo cáo đóng góp.", workbook -> {
            Sheet sheet = workbook.createSheet("Dong_gop");
            String[] headers = {"Mã hộ", "Căn hộ", "Chủ hộ", "Đợt đóng góp", "Số tiền đóng góp", "Thời gian ghi nhận"};
            int rowIndex = ExcelReportWorkbook.writeHeaders(workbook, sheet, headers);
            var parameters = new ArrayList<>();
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
                for (int i = 0; i < 4; i++) ExcelReportWorkbook.setText(row, i, (String) ordered.get(i));
                ExcelReportWorkbook.setMoney(row, 4, (BigDecimal) ordered.get(4));
                Object timestamp = ordered.get(5);
                LocalDateTime recordedAt = timestamp instanceof java.sql.Timestamp t
                        ? t.toLocalDateTime() : (LocalDateTime) timestamp;
                ExcelReportWorkbook.setText(row, 5, recordedAt.plusHours(7).format(RECORDED_AT_FORMAT));
            }
            ExcelReportWorkbook.fitColumns(sheet, headers.length);
        });
    }
}
