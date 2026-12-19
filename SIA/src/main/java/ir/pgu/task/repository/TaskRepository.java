package ir.pgu.task.repository;

import ir.pgu.task.model.Task;
import ir.pgu.task.model.TaskSource;
import ir.pgu.user.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {

    // برای بررسی تکراری نبودن و عملیات Upsert رویدادهای LMS
    Optional<Task> findByUserAndSourceAndExternalId(User user, TaskSource source, String externalId);

    List<Task> findByUser(User user);
}