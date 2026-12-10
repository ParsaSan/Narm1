package ir.pgu.forum.repository;

import ir.pgu.forum.model.ForumThread;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ForumThreadRepository extends JpaRepository<ForumThread, Long> {

    @EntityGraph(attributePaths = {"author", "course"})
    Page<ForumThread> findByCourseIdOrderByCreatedAtDesc(Long courseId, Pageable pageable);

    @EntityGraph(attributePaths = {"author", "course"})
    Optional<ForumThread> findWithDetailsById(Long id);
}