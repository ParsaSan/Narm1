package ir.pgu.forum.repository;

import ir.pgu.forum.model.ForumPost;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ForumPostRepository extends JpaRepository<ForumPost, Long> {

    @EntityGraph(attributePaths = {"author", "parentPost", "parentPost.author"})
    Page<ForumPost> findByThreadIdOrderByCreatedAtAsc(Long threadId, Pageable pageable);

    @EntityGraph(attributePaths = {"author", "thread", "thread.course"})
    Optional<ForumPost> findWithDetailsById(Long id);

    long countByThreadId(Long threadId);

    @Query("""
            SELECT p.thread.id, COUNT(p)
            FROM ForumPost p
            WHERE p.thread.id IN :threadIds
            GROUP BY p.thread.id
            """)
    List<Object[]> countByThreadIds(@Param("threadIds") Collection<Long> threadIds);

    @Modifying
    @Query("UPDATE ForumPost p SET p.parentPost = null WHERE p.parentPost.id = :postId")
    void clearParentPostReferences(@Param("postId") Long postId);

    @Modifying
    @Query("UPDATE ForumPost p SET p.parentPost = null WHERE p.thread.id = :threadId")
    void clearParentReferencesByThreadId(@Param("threadId") Long threadId);

    @Modifying
    @Query("DELETE FROM ForumPost p WHERE p.thread.id = :threadId")
    void deleteAllByThreadId(@Param("threadId") Long threadId);
}