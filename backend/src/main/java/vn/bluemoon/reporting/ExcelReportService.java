package vn.bluemoon.reporting;

import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ExcelReportService {
    private final DebtExcelReportGenerator debtReports;
    private final ContributionExcelReportGenerator contributionReports;
    private final ResidentExcelReportGenerator residentReports;

    public ExcelReportService(DebtExcelReportGenerator debtReports,
                              ContributionExcelReportGenerator contributionReports,
                              ResidentExcelReportGenerator residentReports) {
        this.debtReports = debtReports;
        this.contributionReports = contributionReports;
        this.residentReports = residentReports;
    }

    public byte[] debtReport(String search, Long householdId, Long feeId, Long feeTypeId,
                             Long collectionPeriodId, String status, Boolean mandatory) {
        return debtReports.generate(search, householdId, feeId, feeTypeId, collectionPeriodId, status, mandatory);
    }

    public byte[] contributionReport(Long feeTypeId, Long periodId, Boolean mandatory) {
        return contributionReport(feeTypeId, periodId, mandatory, null);
    }

    public byte[] contributionReport(Long feeTypeId, Long periodId, Boolean mandatory, Long householdId) {
        return contributionReports.generate(feeTypeId, periodId, mandatory, householdId);
    }

    public byte[] residentReport(Long householdId, String status, String search, LocalDate fromDate, LocalDate toDate) {
        return residentReports.generate(householdId, status, search, fromDate, toDate);
    }
}
