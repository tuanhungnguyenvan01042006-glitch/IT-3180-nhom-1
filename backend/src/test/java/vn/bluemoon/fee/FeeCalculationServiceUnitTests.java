package vn.bluemoon.fee;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FeeCalculationServiceUnitTests {
    private static final long FEE = 7L;
    private static final String PREVIEW_FEE = "SELECT t.mandatory,f.unit_price";
    private static final String HOUSEHOLDS = "SELECT h.id,h.code,o.area_snapshot";
    private static final String INSERT = "INSERT INTO household_fees";
    private static final String PUBLISH = "UPDATE fees SET published=TRUE";

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final FeeCalculationService service = new FeeCalculationService(jdbc);

    @ParameterizedTest
    @CsvSource({"40.00, 2500.00, 100000.00", "350.00, 16500.00, 5775000.00", "40.05, 2500.10, 100129.01"})
    void previewsMandatoryFeeWithExactPriceAndArea(String area, String price, String amount) throws Exception {
        stubMandatoryPreview(area, price);
        assertEquals(List.of(row(area, price, amount)), service.preview(FEE));
    }

    @Test
    void voluntaryPreviewHasNoObligations() throws Exception {
        stubFee(false, null);
        assertTrue(service.preview(FEE).isEmpty());
        verify(jdbc).query(startsWith(PREVIEW_FEE), any(RowMapper.class), eq(FEE));
        verifyNoMoreInteractions(jdbc);
    }

    @Test
    void publishesMandatoryFeeWithAreaAndPriceSnapshots() throws Exception {
        stubPublication(true);
        stubMandatoryPreview("40.05", "2500.10");
        service.publish(FEE, List.of(row("40.05", "2500.10", "100129.01")));
        var order = inOrder(jdbc);
        order.verify(jdbc).update(startsWith(INSERT), eq(FEE), eq(19L),
                eq(new BigDecimal("40.05")), eq(new BigDecimal("2500.10")), eq(new BigDecimal("100129.01")));
        order.verify(jdbc).update(startsWith(PUBLISH), eq(FEE));
    }

    @Test
    void rejectsStaleMandatoryPreviewWithoutPublishing() throws Exception {
        stubPublication(true);
        stubMandatoryPreview("40.05", "2500.10");
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> service.publish(FEE, List.of(row("40.05", "2500.00", "100125.00")))).getStatusCode());
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void publishesVoluntaryFeeWithoutCreatingHouseholdDebt() {
        stubPublication(false);
        service.publish(FEE, List.of());
        verify(jdbc).update(startsWith(PUBLISH), eq(FEE));
        verify(jdbc, never()).update(startsWith(INSERT), any(Object[].class));
    }

    @Test
    void rejectsObligationsInVoluntaryPublication() {
        stubPublication(false);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.publish(FEE, List.of(row("40.00", "2500.00", "100000.00")))).getStatusCode());
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2499.99", "16500.01", "2500.001"})
    void rejectsOutOfRangeOrOverPreciseServiceRate(String rate) {
        var input = new FeeService.TypeInput("SERVICE", "Service fee", true, "AREA", new BigDecimal(rate), true);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> new FeeService(jdbc).updateType(1, input)).getStatusCode());
        verifyNoInteractions(jdbc);
    }

    private void stubPublication(boolean mandatory) {
        when(jdbc.queryForObject(startsWith("SELECT COUNT(*) FROM fees"), eq(Integer.class), eq(FEE))).thenReturn(0);
        when(jdbc.query(startsWith("SELECT published"), any(RowMapper.class), eq(FEE))).thenReturn(List.of(false));
        when(jdbc.queryForObject(startsWith("SELECT t.mandatory FROM"), eq(Boolean.class), eq(FEE)))
                .thenReturn(mandatory);
    }

    @Test
    void rejectsLegacyDraftWithDeadlineBeforeCollectionMonth() {
        stubPublication(true);
        when(jdbc.queryForObject(startsWith("SELECT COUNT(*) FROM fees"), eq(Integer.class), eq(FEE))).thenReturn(1);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.publish(FEE, List.of(row("40.00", "2500.00", "100000.00")))).getStatusCode());
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void dueDateMustBeWithinOrAfterCollectionMonthButMayBeHistorical() {
        var month = java.time.LocalDate.of(2026, 3, 1);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> FeeService.validateDueDate(java.time.LocalDate.of(2026, 1, 31), month)).getStatusCode());
        assertDoesNotThrow(() -> FeeService.validateDueDate(month, month));
        assertDoesNotThrow(() -> FeeService.validateDueDate(month.plusMonths(1), month));
    }

    private void stubMandatoryPreview(String area, String price) throws Exception {
        ResultSet household = mock(ResultSet.class);
        when(household.getLong(1)).thenReturn(19L);
        when(household.getString(2)).thenReturn("HH-19");
        when(household.getBigDecimal(3)).thenReturn(new BigDecimal(area));
        stubFee(true, new BigDecimal(price));
        when(jdbc.query(startsWith(HOUSEHOLDS), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(call -> List.of(call.<RowMapper<?>>getArgument(1).mapRow(household, 0)));
    }

    private void stubFee(boolean mandatory, BigDecimal price) throws Exception {
        ResultSet fee = mock(ResultSet.class);
        when(fee.getBoolean(1)).thenReturn(mandatory);
        when(fee.getBigDecimal(2)).thenReturn(price);
        when(jdbc.query(startsWith(PREVIEW_FEE), any(RowMapper.class), eq(FEE)))
                .thenAnswer(call -> java.util.Collections.singletonList(call.<RowMapper<?>>getArgument(1).mapRow(fee, 0)));
    }

    private Map<String, String> row(String area, String price, String amount) {
        return Map.of("householdId", "19", "householdCode", "HH-19", "area", area,
                "unitPrice", price, "amount", amount);
    }
}
