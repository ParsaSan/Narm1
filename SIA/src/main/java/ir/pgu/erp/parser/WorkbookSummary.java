package ir.pgu.erp.parser;

import java.math.BigDecimal;
import java.util.List;

public record WorkbookSummary(
        List<TermSummaryRow> terms,
        int totalSelectedUnits,
        int totalPassedUnits,
        BigDecimal cumulativeGpa) {}