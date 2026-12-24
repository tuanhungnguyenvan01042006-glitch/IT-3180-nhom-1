package vn.bluemoon.payment;

import jakarta.validation.Valid;
import java.security.Principal;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import vn.bluemoon.reporting.ExcelReportController;

/** Parking-only facade: shared financial transactions keep their IDs, locks and audit. */
@RestController
@RequestMapping("/api/parking/finance")
@ConditionalOnProperty(name="bluemoon.apartments.api-enabled",havingValue="true")
public class ParkingFinanceController {
    private final PaymentController payments;
    private final ExcelReportController excel;
    private final JdbcTemplate db;
    public ParkingFinanceController(PaymentController payments,ExcelReportController excel,JdbcTemplate db) {this.payments=payments;this.excel=excel;this.db=db;}
    private MultiValueMap<String,String> scoped(MultiValueMap<String,String> query,boolean history) {
        var result=new LinkedMultiValueMap<String,String>(query);
        for(String key:List.of("feeCategory","source")) {
            var values=result.get(key);
            if(values!=null && (values.size()!=1 || !values.getFirst().equals(key.equals("feeCategory")?"PARKING":"MANDATORY")))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Chỉ được truy cập phí gửi xe.");
        }
        result.set("feeCategory","PARKING");if(history) result.set("source","MANDATORY");return result;
    }
    private void parkingId(String id,boolean payment) {
        String sql=payment?
            "SELECT COUNT(*) FROM payments p JOIN household_fees hf ON hf.id=p.household_fee_id JOIN fees f ON f.id=hf.fee_id JOIN fee_types ft ON ft.id=f.fee_type_id WHERE p.id=? AND ft.code='PARKING_V2'":
            "SELECT COUNT(*) FROM household_fees hf JOIN fees f ON f.id=hf.fee_id JOIN fee_types ft ON ft.id=f.fee_type_id WHERE hf.id=? AND ft.code='PARKING_V2'";
        if(id==null || !id.matches("[1-9][0-9]{0,18}") || db.queryForObject(sql,Integer.class,id)!=1)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy giao dịch hoặc công nợ gửi xe.");
    }
    @GetMapping("/receivables") public ReceivablePage receivables(@RequestParam MultiValueMap<String,String> query) {return payments.receivables(scoped(query,false));}
    @GetMapping("/receivables/options") public ReceivableFilterOptions options(@RequestParam MultiValueMap<String,String> query) {return payments.receivableFilterOptions(scoped(query,false));}
    @GetMapping("/history") public PaymentHistoryPage history(@RequestParam MultiValueMap<String,String> query) {return payments.history(scoped(query,true));}
    @GetMapping("/history/options") public PaymentHistoryOptions historyOptions(@RequestParam MultiValueMap<String,String> query) {return payments.historyOptions(scoped(query,true));}
    @GetMapping("/history/{id}") public PaymentHistoryView detail(@PathVariable String id) {parkingId(id,true);return payments.historyDetail(id);}
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public PaymentView record(@RequestHeader("Idempotency-Key") UUID key,@Valid @RequestBody PaymentRequest input,Principal principal) {parkingId(input.householdFeeId(),false);return payments.record(key,input,principal);}
    @PatchMapping("/history/{id}") public PaymentAdjustmentView adjust(@PathVariable String id,@Valid @RequestBody PaymentAdjustmentRequest input,Principal principal) {parkingId(id,true);return payments.adjust(id,input,principal);}
    @PostMapping("/history/{id}/cancel") public PaymentAdjustmentView cancel(@PathVariable String id,@Valid @RequestBody PaymentCancellationRequest input,Principal principal) {parkingId(id,true);return payments.cancel(id,input,principal);}

    @GetMapping("/statistics")
    public List<Map<String,Object>> statistics() {
        return db.query("""
            SELECT f.id,f.name,cp.period_month,h.id,h.code,hf.amount,COALESCE(p.paid,0)
            FROM household_fees hf JOIN fees f ON f.id=hf.fee_id JOIN fee_types ft ON ft.id=f.fee_type_id
            JOIN collection_periods cp ON cp.id=f.collection_period_id JOIN households h ON h.id=hf.household_id
            LEFT JOIN (SELECT household_fee_id,SUM(amount) paid FROM payments WHERE status<>'CANCELLED' GROUP BY household_fee_id) p ON p.household_fee_id=hf.id
            WHERE ft.code='PARKING_V2' AND f.published=TRUE ORDER BY cp.period_month DESC,f.id,h.code
            """,(rs,n)->Map.of("feeId",rs.getString(1),"feeName",rs.getString(2),"month",rs.getString(3).substring(0,7),"householdId",rs.getString(4),"householdCode",rs.getString(5),"amountDue",rs.getBigDecimal(6).toPlainString(),"amountPaid",rs.getBigDecimal(7).toPlainString()));
    }
    @GetMapping("/debts.xlsx")
    public ResponseEntity<byte[]> export(@RequestParam MultiValueMap<String,String> query) {
        if(!query.keySet().stream().allMatch(k->Set.of("collectionPeriodId","householdId","status").contains(k))) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Bộ lọc không hợp lệ.");
        var filter=new LinkedMultiValueMap<String,String>(query);
        Long type=db.queryForObject("SELECT id FROM fee_types WHERE code='PARKING_V2'",Long.class);
        filter.set("feeTypeId",type.toString());filter.set("mandatory","true");
        return excel.debts(null,filter.getFirst("householdId"),null,type.toString(),filter.getFirst("collectionPeriodId"),filter.getFirst("status"),"true",filter);
    }
}
