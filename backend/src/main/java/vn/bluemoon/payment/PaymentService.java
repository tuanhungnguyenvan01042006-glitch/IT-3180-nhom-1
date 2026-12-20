package vn.bluemoon.payment;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PaymentService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public PaymentService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PaymentView record(PaymentRequest request, UUID idempotencyKey, String username) {
        long householdFeeId = parseHouseholdFeeId(request.householdFeeId());
        BigDecimal amount = request.amount();
        if (amount == null || amount.signum() <= 0 || amount.scale() > 2
                || amount.precision() - amount.scale() > 17) {
            throw invalid("Số tiền phải lớn hơn 0 và có tối đa hai chữ số thập phân.");
        }
        if (idempotencyKey == null || username == null || username.isBlank()) {
            throw new AuthenticationCredentialsNotFoundException("Authenticated account required");
        }

        long actorId = activeActorId(username);
        String key = idempotencyKey.toString();
        String hash = requestHash(actorId, householdFeeId, amount);
        PaymentRecord existing = findByIdempotencyKey(actorId, key);
        if (existing != null) {
            return replay(existing, hash);
        }

        Obligation obligation = lockObligation(householdFeeId);
        if (!obligation.mandatory()) {
            throw invalid("Khoản tự nguyện không phát sinh công nợ thanh toán.");
        }

        existing = findByIdempotencyKey(actorId, key);
        if (existing != null) {
            return replay(existing, hash);
        }

        Balance before = balance(householdFeeId);
        BigDecimal remaining = before.amountDue().subtract(before.paidAmount());
        if (amount.compareTo(remaining) > 0) {
            throw conflict("Số tiền nộp vượt quá số tiền còn thiếu.");
        }

        long paymentId;
        try {
            KeyHolder keyHolder = new GeneratedKeyHolder();
            jdbc.update(connection -> {
                var statement = connection.prepareStatement(
                        "INSERT INTO payments (household_fee_id, amount, original_amount, recorded_at, recorded_by, idempotency_key, request_hash) "
                                + "VALUES (?, ?, ?, UTC_TIMESTAMP(6), ?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS);
                statement.setLong(1, householdFeeId);
                statement.setBigDecimal(2, amount);
                statement.setBigDecimal(3, amount);
                statement.setLong(4, actorId);
                statement.setString(5, key);
                statement.setString(6, hash);
                return statement;
            }, keyHolder);
            if (keyHolder.getKey() == null) {
                throw new IllegalStateException("Payment insert did not return an ID.");
            }
            paymentId = keyHolder.getKey().longValue();
        } catch (DataIntegrityViolationException ex) {
            PaymentRecord raced = findByIdempotencyKey(actorId, key);
            if (raced != null) {
                return replay(raced, hash);
            }
            throw conflict("Không thể ghi nhận giao dịch; hãy tải lại và thử lại.");
        }

        PaymentRecord saved = findById(paymentId);
        return view(saved, balance(householdFeeId));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ContributionView recordContribution(ContributionRequest request, UUID key, String username) {
        return recordContributionAt(request, key, username, java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")));
    }

    /** A reviewed claim uses its submission date to check the campaign window. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ContributionView recordContributionAt(ContributionRequest request, UUID key, String username, java.time.LocalDate contributionDate) {
        long feeId = parsePaymentId(request.feeId());
        long householdId = parsePaymentId(request.householdId());
        BigDecimal amount = request.amount();
        if (amount == null || amount.signum() <= 0 || amount.scale() > 2
                || amount.precision() - amount.scale() > 17) throw invalid("Số tiền đóng góp không hợp lệ.");
        if (key == null) throw invalid("Cần mã chống gửi lặp.");
        long actor = activeActorId(username);
        String hash = requestHash(actor, feeId, amount) + ":" + householdId;
        try {
            hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(hash.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
        var existing = findByIdempotencyKey(actor, key.toString());
        if (existing != null) return contributionReplay(existing, hash);
        // Serialize against publication and other receipts, then recheck the key after waiting.
        var fees = jdbc.query("SELECT f.published, t.mandatory, cp.starts_on, cp.ends_on FROM fees f JOIN fee_types t ON t.id=f.fee_type_id JOIN collection_periods cp ON cp.id=f.collection_period_id WHERE f.id=? FOR UPDATE",
                (rs, n) -> new Object[]{rs.getBoolean(1), rs.getBoolean(2), rs.getObject(3,java.time.LocalDate.class), rs.getObject(4,java.time.LocalDate.class)}, feeId);
        if (fees.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đợt đóng góp.");
        if (!(Boolean)fees.getFirst()[0] || (Boolean)fees.getFirst()[1]) throw invalid("Chỉ ghi nhận đóng góp cho khoản tự nguyện đã phát hành.");
        existing = findByIdempotencyKey(actor, key.toString());
        if (existing != null) return contributionReplay(existing, hash);
        var start = (java.time.LocalDate)fees.getFirst()[2];
        var end = (java.time.LocalDate)fees.getFirst()[3];
        var today = contributionDate;
        if (start == null || end == null || today.isBefore(start) || today.isAfter(end))
            throw invalid("Đợt đóng góp chưa bắt đầu hoặc đã kết thúc; không thể ghi nhận mới.");
        var households = jdbc.query("SELECT status FROM households WHERE id=? FOR UPDATE", (rs,n)->rs.getString(1), householdId);
        if (households.isEmpty() || !"ACTIVE".equals(households.getFirst())) throw invalid("Chọn hộ đang hoạt động.");
        existing = findByIdempotencyKey(actor, key.toString());
        if (existing != null) return contributionReplay(existing, hash);
        try {
            jdbc.update("INSERT INTO payments(voluntary_fee_id,voluntary_household_id,amount,original_amount,recorded_at,recorded_by,idempotency_key,request_hash) VALUES (?,?,?,?,UTC_TIMESTAMP(6),?,?,?)",
                    feeId, householdId, amount, amount, actor, key.toString(), hash);
        } catch (DataIntegrityViolationException ex) {
            var raced = findByIdempotencyKey(actor, key.toString());
            if (raced != null) return contributionReplay(raced, hash);
            throw ex;
        }
        return contributionReplay(findByIdempotencyKey(actor, key.toString()), hash);
    }

    private ContributionView contributionReplay(PaymentRecord existing, String hash) {
        if (!existing.requestHash().equals(hash)) throw conflict("Idempotency-Key đã được dùng cho yêu cầu khác.");
        return jdbc.queryForObject("SELECT id,voluntary_fee_id,voluntary_household_id,amount,status FROM payments WHERE id=?",
                (rs,n)->new ContributionView(rs.getString(1),rs.getString(2),rs.getString(3),rs.getBigDecimal(4).toPlainString(),rs.getString(5)), existing.id());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PaymentAdjustmentView adjust(String idValue, PaymentAdjustmentRequest request, String username) {
        long paymentId = parsePaymentId(idValue);
        BigDecimal amount = request.amount();
        if (amount == null || amount.signum() <= 0 || amount.scale() > 2
                || amount.precision() - amount.scale() > 17) {
            throw invalid("Số tiền điều chỉnh phải lớn hơn 0 và có tối đa hai chữ số thập phân.");
        }
        String reason = normalizeReason(request.reason());
        long actorId = activeActorId(username);
        AdjustmentTarget target = lockAdjustmentTarget(paymentId);
        if ("CANCELLED".equals(target.status())) {
            throw conflict("Giao dịch đã được hủy; không thể điều chỉnh.");
        }

        BigDecimal others = jdbc.queryForObject(
                "SELECT COALESCE(SUM(amount), CAST(0 AS DECIMAL(19,2))) "
                        + "FROM payments WHERE household_fee_id = ? AND id <> ? AND status <> 'CANCELLED'",
                BigDecimal.class, target.householdFeeId(), paymentId);
        if (others == null) others = BigDecimal.ZERO;
        if (target.mandatory() && others.add(amount).compareTo(target.amountDue()) > 0) {
            throw conflict("Số tiền điều chỉnh làm tổng thanh toán vượt quá số tiền phải thu.");
        }
        if (target.amount().compareTo(amount) == 0) {
            throw conflict("Số tiền điều chỉnh phải khác số tiền hiện tại.");
        }

        BigDecimal beforeAmount = target.amount();
        String beforeStatus = target.status();
        jdbc.update(
                "UPDATE payments SET amount = ?, status = 'ADJUSTED', adjusted_at = UTC_TIMESTAMP(6), adjusted_by = ? "
                        + "WHERE id = ? AND status <> 'CANCELLED'",
                amount, actorId, paymentId);
        insertAdjustment(paymentId, "ADJUST", reason, actorId,
                beforeAmount, amount, beforeStatus, "ADJUSTED",
                state(beforeAmount, target.originalAmount(), beforeStatus),
                state(amount, target.originalAmount(), "ADJUSTED"));
        return adjustmentView(paymentId, target.householdFeeId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PaymentAdjustmentView cancel(String idValue, PaymentCancellationRequest request, String username) {
        long paymentId = parsePaymentId(idValue);
        String reason = normalizeReason(request.reason());
        long actorId = activeActorId(username);
        AdjustmentTarget target = lockAdjustmentTarget(paymentId);
        if ("CANCELLED".equals(target.status())) {
            throw conflict("Giao dịch đã được hủy trước đó.");
        }

        BigDecimal beforeAmount = target.amount();
        String beforeStatus = target.status();
        jdbc.update(
                "UPDATE payments SET amount = 0, status = 'CANCELLED', adjusted_at = UTC_TIMESTAMP(6), adjusted_by = ? "
                        + "WHERE id = ? AND status <> 'CANCELLED'",
                actorId, paymentId);
        insertAdjustment(paymentId, "CANCEL", reason, actorId,
                beforeAmount, BigDecimal.ZERO, beforeStatus, "CANCELLED",
                state(beforeAmount, target.originalAmount(), beforeStatus),
                state(BigDecimal.ZERO, target.originalAmount(), "CANCELLED"));
        return adjustmentView(paymentId, target.householdFeeId());
    }

    private long parsePaymentId(String value) {
        try {
            long id = Long.parseLong(value);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException | NullPointerException ex) {
            throw invalid("Mã giao dịch thanh toán không hợp lệ.");
        }
    }

    private String normalizeReason(String reason) {
        if (reason == null || reason.trim().isEmpty() || reason.trim().length() > 500) {
            throw invalid("Lý do điều chỉnh hoặc hủy là bắt buộc và không quá 500 ký tự.");
        }
        return reason.trim();
    }

    private AdjustmentTarget lockAdjustmentTarget(long paymentId) {
        List<AdjustmentTarget> rows = jdbc.query(
                """
                        SELECT p.id, p.household_fee_id, hf.amount, ft.mandatory,
                               p.amount, p.status, p.original_amount
                        FROM payments p
                        LEFT JOIN household_fees hf ON hf.id = p.household_fee_id
                        JOIN fees f ON f.id = COALESCE(hf.fee_id, p.voluntary_fee_id)
                        JOIN fee_types ft ON ft.id = f.fee_type_id
                        WHERE p.id = ? FOR UPDATE
                        """,
                (rs, row) -> new AdjustmentTarget(
                        rs.getLong(2), rs.getBigDecimal(3), rs.getBoolean(4),
                        rs.getBigDecimal(5), rs.getString(6), rs.getBigDecimal(7)),
                paymentId);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy giao dịch thanh toán.");
        }
        return rows.getFirst();
    }

    private void insertAdjustment(long paymentId, String action, String reason, long actorId,
                                  BigDecimal beforeAmount, BigDecimal afterAmount,
                                  String beforeStatus, String afterStatus,
                                  String beforeState, String afterState) {
        jdbc.update(
                """
                INSERT INTO payment_adjustments
                    (payment_id, action, reason, performed_by, performed_at,
                     before_amount, after_amount, before_status, after_status, before_state, after_state)
                VALUES (?, ?, ?, ?, UTC_TIMESTAMP(6), ?, ?, ?, ?, ?, ?)
                """,
                paymentId, action, reason, actorId,
                beforeAmount, afterAmount, beforeStatus, afterStatus, beforeState, afterState);
    }

    private String state(BigDecimal amount, BigDecimal originalAmount, String status) {
        try {
            return objectMapper.writeValueAsString(java.util.Map.of(
                    "amount", amount.toPlainString(),
                    "originalAmount", originalAmount.toPlainString(),
                    "status", status));
        } catch (JacksonException ex) {
            throw new IllegalStateException("Could not create payment audit state.", ex);
        }
    }

    private PaymentAdjustmentView adjustmentView(long paymentId, long householdFeeId) {
        List<PaymentState> rows = jdbc.query(
                "SELECT id, original_amount, amount, status FROM payments WHERE id = ?",
                (rs, row) -> new PaymentState(
                        rs.getLong(1), rs.getBigDecimal(2), rs.getBigDecimal(3), rs.getString(4)),
                paymentId);
        if (rows.isEmpty()) throw new IllegalStateException("Adjusted payment could not be reloaded.");
        PaymentState payment = rows.getFirst();
        if (householdFeeId == 0) {
            return new PaymentAdjustmentView(Long.toString(paymentId), null,
                    payment.originalAmount().toPlainString(), payment.amount().toPlainString(), payment.status(),
                    "0.00", payment.amount().toPlainString(), "0.00", "CONTRIBUTED");
        }
        Balance balance = balance(householdFeeId);
        BigDecimal remaining = balance.amountDue().subtract(balance.paidAmount());
        String status = balance.paidAmount().signum() == 0
                ? "UNPAID"
                : remaining.signum() == 0 ? "PAID" : "PARTIALLY_PAID";
        return new PaymentAdjustmentView(
                Long.toString(payment.id()),
                Long.toString(householdFeeId),
                payment.originalAmount().toPlainString(),
                payment.amount().toPlainString(),
                payment.status(),
                balance.amountDue().toPlainString(),
                balance.paidAmount().toPlainString(),
                remaining.toPlainString(),
                status);
    }

    private long parseHouseholdFeeId(String value) {
        try {
            long id = Long.parseLong(value);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException | NullPointerException ex) {
            throw invalid("Mã nghĩa vụ thanh toán không hợp lệ.");
        }
    }

    private long activeActorId(String username) {
        List<Long> ids = jdbc.query(
                "SELECT id FROM users WHERE username = ? AND status = 'ACTIVE'",
                (rs, row) -> rs.getLong(1), username);
        if (ids.size() != 1) {
            throw new AuthenticationCredentialsNotFoundException("Active account required");
        }
        return ids.getFirst();
    }

    private Obligation lockObligation(long householdFeeId) {
        List<Boolean> mandatory = jdbc.query(
                "SELECT hf.id, ft.mandatory "
                        + "FROM household_fees hf "
                        + "JOIN fees f ON f.id = hf.fee_id "
                        + "JOIN fee_types ft ON ft.id = f.fee_type_id "
                        + "WHERE hf.id = ? FOR UPDATE",
                (rs, row) -> rs.getBoolean(2),
                householdFeeId);
        if (mandatory.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy nghĩa vụ thanh toán.");
        }
        return new Obligation(mandatory.getFirst());
    }

    private Balance balance(long householdFeeId) {
        List<Balance> balances = jdbc.query(
                "SELECT hf.amount, COALESCE(SUM(p.amount), CAST(0 AS DECIMAL(19,2))) "
                        + "FROM household_fees hf "
                        + "LEFT JOIN payments p ON p.household_fee_id = hf.id AND p.status <> 'CANCELLED' "
                        + "WHERE hf.id = ? GROUP BY hf.id, hf.amount",
                (rs, row) -> new Balance(rs.getBigDecimal(1), rs.getBigDecimal(2)),
                householdFeeId);
        if (balances.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy nghĩa vụ thanh toán.");
        }
        return balances.getFirst();
    }

    private PaymentRecord findByIdempotencyKey(long actorId, String key) {
        List<PaymentRecord> rows = jdbc.query(
                "SELECT id, household_fee_id, amount, recorded_at, request_hash "
                        + "FROM payments WHERE recorded_by = ? AND idempotency_key = ?",
                (rs, row) -> PaymentRecord.from(rs.getLong(1), rs.getLong(2), rs.getBigDecimal(3),
                        rs.getObject(4, LocalDateTime.class).toString() + "Z", rs.getString(5)),
                actorId, key);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private PaymentRecord findById(long id) {
        List<PaymentRecord> rows = jdbc.query(
                "SELECT id, household_fee_id, amount, recorded_at, request_hash "
                        + "FROM payments WHERE id = ?",
                (rs, row) -> PaymentRecord.from(rs.getLong(1), rs.getLong(2), rs.getBigDecimal(3),
                        rs.getObject(4, LocalDateTime.class).toString() + "Z", rs.getString(5)),
                id);
        if (rows.isEmpty()) {
            throw new IllegalStateException("Inserted payment could not be reloaded.");
        }
        return rows.getFirst();
    }

    private PaymentView replay(PaymentRecord existing, String requestHash) {
        if (!MessageDigest.isEqual(
                existing.requestHash().getBytes(StandardCharsets.US_ASCII),
                requestHash.getBytes(StandardCharsets.US_ASCII))) {
            throw conflict("Idempotency-Key đã được dùng cho yêu cầu khác.");
        }
        return view(existing, balance(existing.householdFeeId()));
    }

    private PaymentView view(PaymentRecord payment, Balance balance) {
        BigDecimal remaining = balance.amountDue().subtract(balance.paidAmount());
        String status = balance.paidAmount().signum() == 0
                ? "UNPAID"
                : remaining.signum() == 0 ? "PAID" : "PARTIALLY_PAID";
        return new PaymentView(
                Long.toString(payment.id()),
                Long.toString(payment.householdFeeId()),
                payment.amount().toPlainString(),
                payment.recordedAt(),
                balance.amountDue().toPlainString(),
                balance.paidAmount().toPlainString(),
                remaining.toPlainString(),
                status);
    }

    private String requestHash(long actorId, long householdFeeId, BigDecimal amount) {
        String canonical = actorId + ":" + householdFeeId + ":" + amount.stripTrailingZeros().toPlainString();
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable.", ex);
        }
    }

    private ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private record Obligation(boolean mandatory) {}
    private record Balance(BigDecimal amountDue, BigDecimal paidAmount) {}
    private record AdjustmentTarget(
            long householdFeeId,
            BigDecimal amountDue,
            boolean mandatory,
            BigDecimal amount,
            String status,
            BigDecimal originalAmount) {}
    private record PaymentState(
            long id,
            BigDecimal originalAmount,
            BigDecimal amount,
            String status) {}
    private record PaymentRecord(
            long id, long householdFeeId, BigDecimal amount, String recordedAt, String requestHash) {
        private static PaymentRecord from(
                long id, long householdFeeId, BigDecimal amount, String recordedAt, String requestHash) {
            return new PaymentRecord(id, householdFeeId, amount, recordedAt, requestHash);
        }
    }
}
