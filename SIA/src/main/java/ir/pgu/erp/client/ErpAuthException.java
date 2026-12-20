package ir.pgu.erp.client;

/** نام کاربری یا رمز اشتباه است. */
public class ErpAuthException extends ErpException {
    public ErpAuthException(String message) { super(message); }
}