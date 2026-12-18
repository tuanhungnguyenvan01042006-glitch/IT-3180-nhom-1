package vn.bluemoon.payment;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentServiceUnitTests {
    private static final UUID KEY = UUID.fromString("9ecb01d0-18b4-46f9-ab4d-c44563754969");
    private static final String USERNAME = "manager";
    private static final long ACTOR = 3;
    private static final long OBLIGATION = 8;
    private static final long PAYMENT = 11;

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final PaymentService service = new PaymentService(jdbc, JsonMapper.builder().build());

    @Test
    void recordsPartialPaymentAndReportsUpdatedBalance() throws Exception {
        stubNewPayment();
        stubBalances("0.00", "40.25");
        var connection = mock(Connection.class);
        var statement = mock(PreparedStatement.class);
        when(connection.prepareStatement(startsWith("INSERT INTO payments"), eq(Statement.RETURN_GENERATED_KEYS)))
                .thenReturn(statement);
        when(jdbc.update(any(PreparedStatementCreator.class), any(KeyHolder.class))).thenAnswer(call -> {
            assertSame(statement, call.<PreparedStatementCreator>getArgument(0).createPreparedStatement(connection));
            call.<KeyHolder>getArgument(1).getKeyList().add(Map.of("id", PAYMENT));
            return 1;
        });
        stubPaymentRow("FROM payments WHERE id", "40.25", PAYMENT);

        var result = service.record(request("40.25"), KEY, USERNAME);

        assertEquals(new PaymentView("11", "8", "40.25", "2026-12-16T09:15Z",
                "100.00", "40.25", "59.75", "PARTIALLY_PAID"), result);
        verify(statement).setLong(1, OBLIGATION);
        verify(statement).setBigDecimal(2, money("40.25"));
        verify(statement).setBigDecimal(3, money("40.25"));
        verify(statement).setLong(4, ACTOR);
        verify(statement).setString(5, KEY.toString());
    }

    @Test
    void rejectsOneCentAboveRemainingBalance() throws Exception {
        stubNewPayment();
        stubBalances("40.25", "40.25");
        assertConflict(() -> service.record(request("59.76"), KEY, USERNAME));
        verify(jdbc, never()).update(any(PreparedStatementCreator.class), any(KeyHolder.class));
    }

    @Test
    void replaysEquivalentDecimalWithSameKeyWithoutInsertingAgain() throws Exception {
        stubActor();
        stubPaymentRow("WHERE recorded_by", "40.50", ACTOR, KEY.toString());
        stubBalances("40.50", "40.50");
        var result = service.record(request("40.5"), KEY, USERNAME);
        assertEquals("11", result.id());
        assertEquals("40.50", result.paymentAmount());
        assertEquals("59.50", result.remainingAmount());
        verify(jdbc, never()).update(any(PreparedStatementCreator.class), any(KeyHolder.class));
    }

    @Test
    void rejectsChangedAmountForExistingKey() throws Exception {
        stubActor();
        stubPaymentRow("WHERE recorded_by", "40.25", ACTOR, KEY.toString());
        assertConflict(() -> service.record(request("40.26"), KEY, USERNAME));
        verify(jdbc, never()).update(any(PreparedStatementCreator.class), any(KeyHolder.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.00", "-0.01", "1.001", "100000000000000000.00"})
    void rejectsInvalidPaymentAmountBeforeLookingUpDebt(String amount) {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.record(request(amount), KEY, USERNAME)).getStatusCode());
        verifyNoInteractions(jdbc);
    }

    @Test
    void adjustmentAtExactBalancePreservesOriginalAmountAndRecordsAudit() throws Exception {
        stubAdjustmentTarget("40.25", "ACTIVE");
        when(jdbc.queryForObject(startsWith("SELECT COALESCE(SUM"), eq(BigDecimal.class), eq(OBLIGATION), eq(PAYMENT)))
                .thenReturn(money("25.00"));
        stubAdjustedPayment("75.00", "ADJUSTED");
        stubBalances("100.00", "100.00");

        var result = service.adjust("11", new PaymentAdjustmentRequest(money("75.00"), "  Correct amount  "), USERNAME);

        assertEquals(new PaymentAdjustmentView("11", "8", "40.25", "75.00", "ADJUSTED",
                "100.00", "100.00", "0.00", "PAID"), result);
        verify(jdbc).update(startsWith("UPDATE payments SET amount = ?"), eq(money("75.00")), eq(ACTOR), eq(PAYMENT));
        verifyAudit("ADJUST", "Correct amount", money("75.00"), "ADJUSTED");
    }

    @Test
    void rejectsAdjustmentThatWouldOverpayAcrossPayments() throws Exception {
        stubAdjustmentTarget("40.25", "ACTIVE");
        when(jdbc.queryForObject(startsWith("SELECT COALESCE(SUM"), eq(BigDecimal.class), eq(OBLIGATION), eq(PAYMENT)))
                .thenReturn(money("25.00"));
        assertConflict(() -> service.adjust("11", new PaymentAdjustmentRequest(money("75.01"), "Correction"), USERNAME));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void cancellationZerosPaymentAndRestoresDebtWithAudit() throws Exception {
        stubAdjustmentTarget("40.25", "ACTIVE");
        stubAdjustedPayment("0.00", "CANCELLED");
        stubBalances("0.00", "0.00");

        var result = service.cancel("11", new PaymentCancellationRequest("Duplicate entry"), USERNAME);

        assertEquals(new PaymentAdjustmentView("11", "8", "40.25", "0.00", "CANCELLED",
                "100.00", "0.00", "100.00", "UNPAID"), result);
        verify(jdbc).update(startsWith("UPDATE payments SET amount = 0"), eq(ACTOR), eq(PAYMENT));
        verifyAudit("CANCEL", "Duplicate entry", BigDecimal.ZERO, "CANCELLED");
    }

    @Test
    void rejectsCancellationOfAlreadyCancelledPayment() throws Exception {
        stubAdjustmentTarget("0.00", "CANCELLED");
        assertConflict(() -> service.cancel("11", new PaymentCancellationRequest("Duplicate entry"), USERNAME));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    private void stubActor() {
        when(jdbc.query(startsWith("SELECT id FROM users"), any(RowMapper.class), eq(USERNAME)))
                .thenReturn(List.of(ACTOR));
    }

    private void stubNewPayment() {
        stubActor();
        when(jdbc.query(startsWith("SELECT hf.id, ft.mandatory"), any(RowMapper.class), eq(OBLIGATION)))
                .thenReturn(List.of(true));
    }

    private void stubBalances(String before, String after) throws Exception {
        var row = mock(ResultSet.class);
        when(row.getBigDecimal(1)).thenReturn(money("100.00"));
        when(row.getBigDecimal(2)).thenReturn(money(before), money(after));
        when(jdbc.query(startsWith("SELECT hf.amount, COALESCE"), any(RowMapper.class), eq(OBLIGATION)))
                .thenAnswer(call -> List.of(call.<RowMapper<?>>getArgument(1).mapRow(row, 0)));
    }

    private void stubPaymentRow(String where, String amount, Object... parameters) throws Exception {
        var row = mock(ResultSet.class);
        when(row.getLong(1)).thenReturn(PAYMENT);
        when(row.getLong(2)).thenReturn(OBLIGATION);
        when(row.getBigDecimal(3)).thenReturn(money(amount));
        when(row.getObject(4, LocalDateTime.class)).thenReturn(LocalDateTime.parse("2026-12-16T09:15"));
        String canonicalAmount = amount.equals("40.50") ? "40.5" : "40.25";
        byte[] canonical = ("3:8:" + canonicalAmount).getBytes(StandardCharsets.US_ASCII);
        when(row.getString(5)).thenReturn(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical)));
        when(jdbc.query(contains(where), any(RowMapper.class), eq(parameters)))
                .thenAnswer(call -> List.of(call.<RowMapper<?>>getArgument(1).mapRow(row, 0)));
    }

    private void stubAdjustmentTarget(String amount, String status) throws Exception {
        stubActor();
        var row = mock(ResultSet.class);
        when(row.getLong(2)).thenReturn(OBLIGATION);
        when(row.getBigDecimal(3)).thenReturn(money("100.00"));
        when(row.getBoolean(4)).thenReturn(true);
        when(row.getBigDecimal(5)).thenReturn(money(amount));
        when(row.getString(6)).thenReturn(status);
        when(row.getBigDecimal(7)).thenReturn(money("40.25"));
        when(jdbc.query(startsWith("SELECT p.id, p.household_fee_id"), any(RowMapper.class), eq(PAYMENT)))
                .thenAnswer(call -> List.of(call.<RowMapper<?>>getArgument(1).mapRow(row, 0)));
    }

    private void stubAdjustedPayment(String amount, String status) throws Exception {
        var row = mock(ResultSet.class);
        when(row.getLong(1)).thenReturn(PAYMENT);
        when(row.getBigDecimal(2)).thenReturn(money("40.25"));
        when(row.getBigDecimal(3)).thenReturn(money(amount));
        when(row.getString(4)).thenReturn(status);
        when(jdbc.query(startsWith("SELECT id, original_amount"), any(RowMapper.class), eq(PAYMENT)))
                .thenAnswer(call -> List.of(call.<RowMapper<?>>getArgument(1).mapRow(row, 0)));
    }

    private void verifyAudit(String action, String reason, BigDecimal newAmount, String newStatus) {
        verify(jdbc).update(startsWith("INSERT INTO payment_adjustments"), eq(PAYMENT), eq(action), eq(reason),
                eq(ACTOR), eq(money("40.25")), eq(newAmount), eq("ACTIVE"), eq(newStatus),
                contains("\"originalAmount\":\"40.25\""), contains("\"status\":\"" + newStatus + "\""));
    }

    private static PaymentRequest request(String amount) {
        return new PaymentRequest("8", money(amount));
    }

    private static BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    private static void assertConflict(org.junit.jupiter.api.function.Executable action) {
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, action).getStatusCode());
    }
}
