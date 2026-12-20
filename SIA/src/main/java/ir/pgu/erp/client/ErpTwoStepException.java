package ir.pgu.erp.client;

/** حساب ورود دومرحله‌ای دارد و پشتیبانی نمی‌شود. */
public class ErpTwoStepException extends ErpException {
    public ErpTwoStepException() { super("حساب ERP ورود دومرحله‌ای دارد و پشتیبانی نمی‌شود."); }
}