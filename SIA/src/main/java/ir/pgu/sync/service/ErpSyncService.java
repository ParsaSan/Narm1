package ir.pgu.sync.service;

import ir.pgu.user.model.User;

public interface ErpSyncService {
    /**
     * همگام‌سازی دروس، واحدها و کارنامه از سامانه ERP
     * @param user کاربر جاری
     * @param password رمز عبور موقت در حافظه
     */
    void sync(User user, String password);
}