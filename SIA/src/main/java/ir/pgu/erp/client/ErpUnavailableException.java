package ir.pgu.erp.client;

/** ERP در دسترس نیست یا پاسخ غیرمنتظره داد (احتمالاً تغییر قالب). */
public class ErpUnavailableException extends ErpException {
    public ErpUnavailableException(String message) { super(message); }
    public ErpUnavailableException(String message, Throwable cause) { super(message, cause); }
}