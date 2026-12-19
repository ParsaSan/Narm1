package ir.pgu.erp.parser;

import java.math.BigDecimal;

public record TermSummaryRow(
        String term,
        int selectedUnits,
        int passedUnits,
        int failedUnits,
        int effectiveUnits,
        BigDecimal termGpa,        // null برای ترم جاری
        BigDecimal annualGpa,
        BigDecimal cumulativeGpa) {

    /** ترم تابستانی: رقم آخر کد ترم = 3 */
    public boolean isSummer() {
        return term != null && term.length() == 5 && term.endsWith("3");
    }

    public boolean hasOfficialGpa() {
        return termGpa != null;
    }
}