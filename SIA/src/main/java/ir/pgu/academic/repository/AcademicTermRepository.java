// ir\pgu\academic\repository\AcademicTermRepository.java
package ir.pgu.academic.repository;

import ir.pgu.academic.model.AcademicTerm;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AcademicTermRepository extends JpaRepository<AcademicTerm, Long> {
    List<AcademicTerm> findByUserIdOrderByTermCodeAsc(Long userId);
}