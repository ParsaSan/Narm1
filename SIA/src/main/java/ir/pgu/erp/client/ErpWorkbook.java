package ir.pgu.erp.client;

/** HTML خام چهار تب. شامل نمره و اطلاعات شخصی است؛ هرگز لاگ یا ذخیره نشود. */
public record ErpWorkbook(String lectureHtml, String vahedHtml, String stdTermHtml) {
    @Override
    public String toString() { return "ErpWorkbook[redacted]"; }
}