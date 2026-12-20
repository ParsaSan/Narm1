// ir\pgu\course\repository\CourseAliasRepository.java
package ir.pgu.course.repository;

import ir.pgu.course.model.CourseAlias;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseAliasRepository extends JpaRepository<CourseAlias, Long> {}