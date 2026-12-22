package vn.bluemoon.payment;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PaymentHistoryService {
    private static final String SELECT = """
            SELECT p.id, hf.id, h.id, h.code, r.full_name, a.apartment_number,
                   f.id, f.name, ft.name, cp.id, cp.period_month,
                   p.amount, p.recorded_at, u.id, u.full_name,
                   p.original_amount, p.status, p.adjusted_at, ua.id, ua.full_name
            FROM payments p
            LEFT JOIN household_fees hf ON hf.id = p.household_fee_id
            JOIN households h ON h.id = COALESCE(hf.household_id, p.voluntary_household_id)
            JOIN apartments a ON a.id = h.apartment_id
            LEFT JOIN residents r ON r.id = h.head_resident_id
            JOIN fees f ON f.id = COALESCE(hf.fee_id, p.voluntary_fee_id)
            JOIN fee_types ft ON ft.id = f.fee_type_id
            JOIN collection_periods cp ON cp.id = f.collection_period_id
            JOIN users u ON u.id = p.recorded_by
            LEFT JOIN users ua ON ua.id = p.adjusted_by
            """;

    private final JdbcTemplate jdbc;

    public PaymentHistoryService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public PaymentHistoryPage list(MultiValueMap<String, String> query) {
        int page = parsePage(query.getFirst("page"), "page");
        int size = parseSize(query.getFirst("size"));
        Long householdId = parseId(query.getFirst("householdId"), "householdId");
        Long feeId = parseId(query.getFirst("feeId"), "feeId");
        LocalDate fromDate = parseDate(query.getFirst("fromDate"), "fromDate");
        LocalDate toDate = parseDate(query.getFirst("toDate"), "toDate");
        if (fromDate != null && toDate != null && toDate.isBefore(fromDate)) {
            throw invalid("Ngày kết thúc không được trước ngày bắt đầu.");
        }

        Map<String, String> sorting = parseSort(query.getFirst("sort"));
        String orderBy = switch (sorting.get("field")) {
            case "amount" -> "p.amount";
            case "id" -> "p.id";
            default -> "p.recorded_at";
        } + ("asc".equals(sorting.get("direction")) ? " ASC" : " DESC");

        List<Object> parameters = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE 1 = 1" + sourceCondition(query.getFirst("source"), parameters));
        where.append(FeeCategory.condition(query.getFirst("feeCategory")));
        if (householdId != null) {
            where.append(" AND h.id = ?");
            parameters.add(householdId);
        }
        if (feeId != null) {
            where.append(" AND f.id = ?");
            parameters.add(feeId);
        }
        if (fromDate != null) {
            where.append(" AND p.recorded_at >= ?");
            parameters.add(LocalDateTime.of(fromDate, LocalTime.MIN).minusHours(7));
        }
        if (toDate != null) {
            where.append(" AND p.recorded_at < ?");
            parameters.add(LocalDateTime.of(toDate.plusDays(1), LocalTime.MIN).minusHours(7));
        }

        long total = jdbc.queryForObject(
                "SELECT COUNT(*) FROM payments p "
                        + "LEFT JOIN household_fees hf ON hf.id = p.household_fee_id "
                        + "JOIN households h ON h.id = COALESCE(hf.household_id, p.voluntary_household_id) "
                        + "JOIN apartments a ON a.id = h.apartment_id "
                        + "JOIN fees f ON f.id = COALESCE(hf.fee_id, p.voluntary_fee_id) "
                        + "JOIN fee_types ft ON ft.id = f.fee_type_id "
                        + "JOIN collection_periods cp ON cp.id = f.collection_period_id "
                        + "JOIN users u ON u.id = p.recorded_by"
                        + where,
                Long.class,
                parameters.toArray());

        List<Object> pageParameters = new ArrayList<>(parameters);
        pageParameters.add(size);
        pageParameters.add((long) page * size);
        List<PaymentHistoryView> items = jdbc.query(
                SELECT + where + " ORDER BY " + orderBy + ", p.id DESC LIMIT ? OFFSET ?",
                (rs, row) -> map(rs),
                pageParameters.toArray());
        int totalPages = (int) ((total + size - 1) / size);
        return new PaymentHistoryPage(items, page, size, total, totalPages);
    }

    public PaymentHistoryView detail(String idValue) {
        Long id = parseId(idValue, "Mã giao dịch không hợp lệ.");
        if (id == null) throw invalid("Mã giao dịch không hợp lệ.");
        List<PaymentHistoryView> rows = jdbc.query(SELECT + " WHERE p.id = ?", (rs, row) -> map(rs), id);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy giao dịch thanh toán.");
        }
        return rows.getFirst();
    }

    public PaymentHistoryOptions options(String source) {
        return options(source,null);
    }
    public PaymentHistoryOptions options(String source,String feeCategory) {
        List<Object> parameters = new ArrayList<>();
        String sourceWhere = " WHERE 1=1" + sourceCondition(source, parameters) + FeeCategory.condition(feeCategory);
        List<PaymentHistoryOptions.HouseholdOption> households = jdbc.query(
                """
                        SELECT DISTINCT h.id, h.code, r.full_name, a.apartment_number
                        FROM payments p
                        LEFT JOIN household_fees hf ON hf.id = p.household_fee_id
                        JOIN households h ON h.id = COALESCE(hf.household_id, p.voluntary_household_id)
                        JOIN apartments a ON a.id = h.apartment_id
                        LEFT JOIN residents r ON r.id = h.head_resident_id
                        JOIN fees f ON f.id = COALESCE(hf.fee_id,p.voluntary_fee_id)
                        JOIN fee_types ft ON ft.id=f.fee_type_id
                        JOIN collection_periods cp ON cp.id=f.collection_period_id
                        """ + sourceWhere + " ORDER BY h.code",
                (rs, row) -> new PaymentHistoryOptions.HouseholdOption(
                        Long.toString(rs.getLong(1)), rs.getString(2), rs.getString(3), rs.getString(4)), parameters.toArray());
        List<PaymentHistoryOptions.FeeOption> fees = jdbc.query(
                """
                        SELECT DISTINCT f.id, f.name, cp.period_month
                        FROM payments p
                        LEFT JOIN household_fees hf ON hf.id = p.household_fee_id
                        JOIN fees f ON f.id = COALESCE(hf.fee_id, p.voluntary_fee_id)
                        JOIN fee_types ft ON ft.id=f.fee_type_id
                        JOIN collection_periods cp ON cp.id = f.collection_period_id
                        """ + sourceWhere + " ORDER BY cp.period_month DESC, f.name ASC",
                (rs, row) -> new PaymentHistoryOptions.FeeOption(
                        Long.toString(rs.getLong(1)), rs.getString(2),
                        rs.getObject(3, LocalDate.class)), parameters.toArray());
        return new PaymentHistoryOptions(households, fees);
    }

    private String sourceCondition(String source, List<Object> parameters) {
        if (source == null || source.isBlank()) return "";
        if (source.equals("MANDATORY")) return " AND p.household_fee_id IS NOT NULL";
        if (source.equals("VOLUNTARY")) {
            var today = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
            parameters.add(today); parameters.add(today);
            return " AND p.voluntary_fee_id IS NOT NULL AND f.published=TRUE AND cp.starts_on<=? AND cp.ends_on>=?";
        }
        throw invalid("Nguồn thanh toán không hợp lệ.");
    }

    private PaymentHistoryView map(java.sql.ResultSet rs) throws java.sql.SQLException {
        LocalDateTime recordedAt = rs.getObject(13, LocalDateTime.class);
        return new PaymentHistoryView(
                Long.toString(rs.getLong(1)),
                rs.getString(2),
                Long.toString(rs.getLong(3)),
                rs.getString(4),
                rs.getString(5),
                rs.getString(6),
                Long.toString(rs.getLong(7)),
                rs.getString(8),
                rs.getString(9),
                Long.toString(rs.getLong(10)),
                rs.getObject(11, LocalDate.class),
                rs.getBigDecimal(12).toPlainString(),
                recordedAt.toString() + "Z",
                Long.toString(rs.getLong(14)),
                rs.getString(15),
                rs.getBigDecimal(16).toPlainString(),
                rs.getString(17),
                rs.getObject(18, LocalDateTime.class) == null
                        ? null : rs.getObject(18, LocalDateTime.class).toString() + "Z",
                rs.getObject(19, Long.class) == null ? null : Long.toString(rs.getLong(19)),
                rs.getString(20));
    }

    private int parsePage(String value, String name) {
        if (value == null || value.isBlank()) return 0;
        try {
            int page = Integer.parseInt(value);
            if (page < 0) throw new NumberFormatException();
            return page;
        } catch (NumberFormatException ex) {
            throw invalid("Trang phải là số nguyên không âm.");
        }
    }

    private int parseSize(String value) {
        if (value == null || value.isBlank()) return 20;
        try {
            int size = Integer.parseInt(value);
            if (size < 1 || size > 100) throw new NumberFormatException();
            return size;
        } catch (NumberFormatException ex) {
            throw invalid("Số dòng phải từ 1 đến 100.");
        }
    }

    private Long parseId(String value, String field) {
        if (value == null || value.isBlank()) return null;
        try {
            long id = Long.parseLong(value);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException ex) {
            throw invalid(field + " không hợp lệ.");
        }
    }

    private LocalDate parseDate(String value, String field) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value);
        } catch (Exception ex) {
            throw invalid(field + " phải theo định dạng yyyy-MM-dd.");
        }
    }

    private Map<String, String> parseSort(String value) {
        if (value == null || value.isBlank()) return Map.of("field", "recordedAt", "direction", "desc");
        String[] parts = value.split(",", -1);
        if (parts.length != 2
                || !List.of("recordedAt", "amount", "id").contains(parts[0])
                || !List.of("asc", "desc").contains(parts[1])) {
            throw invalid("Sắp xếp không hợp lệ.");
        }
        return Map.of("field", parts[0], "direction", parts[1]);
    }

    private ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
