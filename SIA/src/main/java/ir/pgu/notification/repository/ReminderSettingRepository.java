package ir.pgu.notification.repository;

import ir.pgu.notification.model.ReminderSetting;
import ir.pgu.user.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReminderSettingRepository
        extends JpaRepository<ReminderSetting, Long> {

    Optional<ReminderSetting> findByUser(User user);
}