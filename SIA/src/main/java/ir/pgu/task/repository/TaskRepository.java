package ir.pgu.task.repository;

import ir.pgu.task.model.Task;
import ir.pgu.task.model.TaskSource;
import ir.pgu.task.model.TaskStatus;
import ir.pgu.task.model.TaskType;
import ir.pgu.user.model.User;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {

    Optional<Task> findByUserAndSourceAndExternalId(
            User user,
            TaskSource source,
            String externalId
    );

    List<Task> findByUser(User user);

    List<Task> findByUserAndSourceAndStatusNot(User user, TaskSource source, TaskStatus status);

    @Query("""
            SELECT t FROM Task t
            WHERE t.user = :user
            AND (:status IS NULL OR t.status = :status)
            AND (:type IS NULL OR t.type = :type)
            AND (:source IS NULL OR t.source = :source)
            AND (:courseId IS NULL OR t.course.id = :courseId)
            ORDER BY t.dueDate ASC
            """)
    List<Task> findTasksByFilters(
            @Param("user") User user,
            @Param("status") TaskStatus status,
            @Param("type") TaskType type,
            @Param("source") TaskSource source,
            @Param("courseId") Long courseId
    );

    List<Task> findByUserAndDueDateGreaterThanEqualAndStatusNotOrderByDueDateAsc(
            User user,
            LocalDateTime dateTime,
            TaskStatus status
    );

    @EntityGraph(attributePaths = "user")
    List<Task> findByDueDateAfterAndStatusNot(
            LocalDateTime now,
            TaskStatus status
    );


}