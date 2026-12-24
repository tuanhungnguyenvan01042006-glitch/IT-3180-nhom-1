package vn.bluemoon.payment;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReceivableService {
    private static final String FROM_AND_JOINS = """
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
            """;

    private final JdbcTemplate jdbc;

    public ReceivableService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public ReceivablePage list(
            int page, int size, String search, String householdId, String collectionPeriodId, String status, String scope, String feeTypeId) {
        return list(page,size,search,householdId,collectionPeriodId,status,scope,feeTypeId,null);
    }
    public ReceivablePage list(
            int page, int size, String search, String householdId, String collectionPeriodId, String status, String scope, String feeTypeId, String feeCategory) {
        if (page < 0 || size < 1 || size > 100) {
            throw invalid("Trang phải không âm; số dòng từ 1 đến 100.");
        }
        if (search != null && search.length() > 120) {
            throw invalid("Từ khóa tìm kiếm không được quá 120 ký tự.");
        }
        Long household = parseId(householdId, "Mã hộ gia đình không hợp lệ.");
        Long period = parseId(collectionPeriodId, "Mã đợt thu không hợp lệ.");
        Long type = parseId(feeTypeId, "Loại phí không hợp lệ.");
        if (status != null && !status.isBlank()
                && !List.of("UNPAID", "PARTIALLY_PAID", "PAID", "OUTSTANDING").contains(status)) {
            throw invalid("Trạng thái thanh toán không hợp lệ.");
        }

        if (scope == null || scope.isBlank()) scope = "ACTIVE";
        if (!List.of("ACTIVE", "OVERDUE", "ALL").contains(scope)) throw invalid("Phạm vi khoản thu không hợp lệ.");
        var today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        StringBuilder where = new StringBuilder(" WHERE ft.mandatory = TRUE AND f.published = TRUE");
        where.append(FeeCategory.condition(feeCategory));
        List<Object> parameters = new ArrayList<>();
        if (type != null) {
            where.append(" AND ft.id = ?");
            parameters.add(type);
        }
        if (scope.equals("ACTIVE")) {
            where.append(" AND f.due_date >= ?"); parameters.add(today);
        } else if (scope.equals("OVERDUE")) {
            where.append(" AND f.due_date < ? AND COALESCE(p.paid_amount, 0) < hf.amount"); parameters.add(today);
        }
        if (household != null) {
            where.append(" AND h.id = ?");
            parameters.add(household);
        }
        if (period != null) {
            where.append(" AND cp.id = ?");
            parameters.add(period);
        }
        if (search != null && !search.isBlank()) {
            where.append(" AND LOWER(CONCAT_WS(' ', h.code, r.full_name, a.apartment_number, f.name, ft.name)) LIKE ? ESCAPE '!'");
            parameters.add("%" + escapeLike(search.trim().toLowerCase(Locale.ROOT)) + "%");
        }
        if (status != null && !status.isBlank()) {
            switch (status) {
                case "OUTSTANDING" -> where.append(" AND COALESCE(p.paid_amount, 0) < hf.amount");
                case "UNPAID" -> where.append(" AND COALESCE(p.paid_amount, 0) = 0");
                case "PARTIALLY_PAID" -> where.append(" AND COALESCE(p.paid_amount, 0) > 0 AND COALESCE(p.paid_amount, 0) < hf.amount");
                case "PAID" -> where.append(" AND COALESCE(p.paid_amount, 0) >= hf.amount");
                default -> throw invalid("Trạng thái thanh toán không hợp lệ.");
            }
        }

        var counts = jdbc.queryForObject(
                "SELECT COUNT(*), COALESCE(SUM(CASE WHEN COALESCE(p.paid_amount, 0) < hf.amount THEN 1 ELSE 0 END), 0) " + FROM_AND_JOINS + where,
                (rs, row) -> new Counts(rs.getLong(1), rs.getLong(2)),
                parameters.toArray());
        long total = counts.total();
        List<Object> pageParameters = new ArrayList<>(parameters);
        pageParameters.add(size);
        pageParameters.add((long) page * size);
        List<ReceivableView> items = jdbc.query(
                """
                        SELECT hf.id, h.id, h.code, r.full_name, a.apartment_number,
                               f.id, f.name, ft.name, cp.id, cp.period_month, f.due_date,
                               hf.amount, COALESCE(p.paid_amount, 0)
                        """ + FROM_AND_JOINS + where
                        + " ORDER BY CASE WHEN COALESCE(p.paid_amount, 0) = 0 THEN 0 WHEN COALESCE(p.paid_amount, 0) < hf.amount THEN 1 ELSE 2 END, f.due_date ASC, h.code ASC, hf.id ASC LIMIT ? OFFSET ?",
                (rs, row) -> {
                    var amountDue = rs.getBigDecimal(12);
                    var paidAmount = rs.getBigDecimal(13);
                    var remainingAmount = amountDue.subtract(paidAmount);
                    String paymentStatus = paidAmount.signum() == 0
                            ? "UNPAID"
                            : remainingAmount.signum() == 0 ? "PAID" : "PARTIALLY_PAID";
                    return new ReceivableView(
                            Long.toString(rs.getLong(1)),
                            Long.toString(rs.getLong(2)),
                            rs.getString(3),
                            rs.getString(4),
                            rs.getString(5),
                            Long.toString(rs.getLong(6)),
                            rs.getString(7),
                            rs.getString(8),
                            Long.toString(rs.getLong(9)),
                            rs.getObject(10, java.time.LocalDate.class),
                            rs.getObject(11, java.time.LocalDate.class),
                            amountDue.toPlainString(),
                            paidAmount.toPlainString(),
                            remainingAmount.toPlainString(),
                            paymentStatus);
                },
                pageParameters.toArray());
        int totalPages = (int) ((total + size - 1) / size);
        return new ReceivablePage(items, page, size, total, totalPages, counts.incomplete());
    }

    private record Counts(long total, long incomplete) {}

    public ReceivableFilterOptions filterOptions() {
        return filterOptions(null);
    }
    public ReceivableFilterOptions filterOptions(String feeCategory) {
        String category = FeeCategory.condition(feeCategory);
        List<ReceivableFilterOptions.HouseholdOption> households = jdbc.query(
                """
                        SELECT DISTINCT h.id, h.code, r.full_name, a.apartment_number
                        FROM household_fees hf
                        JOIN fees f ON f.id = hf.fee_id
                        JOIN fee_types ft ON ft.id = f.fee_type_id AND ft.mandatory = TRUE
                        JOIN households h ON h.id = hf.household_id
                        JOIN apartments a ON a.id = h.apartment_id
                        LEFT JOIN residents r ON r.id = h.head_resident_id
                        """ + " WHERE f.published=TRUE" + category + " ORDER BY h.code",
                (rs, row) -> new ReceivableFilterOptions.HouseholdOption(
                        Long.toString(rs.getLong(1)), rs.getString(2), rs.getString(3), rs.getString(4)));
        List<ReceivableFilterOptions.PeriodOption> periods = jdbc.query(
                """
                        SELECT DISTINCT cp.id, cp.period_month, f.name, ft.name
                        FROM household_fees hf
                        JOIN fees f ON f.id = hf.fee_id
                        JOIN fee_types ft ON ft.id = f.fee_type_id AND ft.mandatory = TRUE
                        JOIN collection_periods cp ON cp.id = f.collection_period_id
                        """ + " WHERE f.published=TRUE" + category + " ORDER BY cp.period_month DESC, cp.id DESC",
                (rs, row) -> new ReceivableFilterOptions.PeriodOption(
                        Long.toString(rs.getLong(1)), rs.getObject(2, java.time.LocalDate.class), rs.getString(3), rs.getString(4)));
        var types = jdbc.query("""
            SELECT DISTINCT ft.id,ft.name FROM fee_types ft JOIN fees f ON f.fee_type_id=ft.id
            JOIN household_fees hf ON hf.fee_id=f.id WHERE ft.mandatory=TRUE AND f.published=TRUE
            """ + category + " ORDER BY ft.name", (rs,row) -> new ReceivableFilterOptions.TypeOption(rs.getString(1),rs.getString(2)));
        return new ReceivableFilterOptions(households, periods, types);
    }

    private Long parseId(String value, String message) {
        if (value == null || value.isBlank()) return null;
        try {
            long id = Long.parseLong(value);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException ex) {
            throw invalid(message);
        }
    }

    private String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
