package ir.pgu.erp.client;

public interface ErpClient {
    /**
     * ورود با نام کاربری و رمز دانشگاه و دریافت سه تب کارنامه.
     * رمز فقط در حافظه می‌ماند.
     */
    ErpWorkbook fetchWorkbook(String username, String password);
}