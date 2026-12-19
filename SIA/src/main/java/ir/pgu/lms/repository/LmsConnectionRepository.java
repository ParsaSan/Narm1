package ir.pgu.lms.repository;

import ir.pgu.lms.model.LmsConnection;
import ir.pgu.user.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface LmsConnectionRepository extends JpaRepository<LmsConnection, Long> {
    Optional<LmsConnection> findByUser(User user);
    Optional<LmsConnection> findByUserId(Long userId);
}