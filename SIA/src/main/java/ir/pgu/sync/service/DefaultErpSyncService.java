package ir.pgu.sync.service;

import ir.pgu.user.model.User;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@ConditionalOnMissingBean(name = "realErpSyncService")
public class DefaultErpSyncService implements ErpSyncService {

    @Override
    public void sync(User user, String password) {
        log.info("ERP Sync executed (Mock/Placeholder) for student: {}", user.getStudentNumber());
    }
}