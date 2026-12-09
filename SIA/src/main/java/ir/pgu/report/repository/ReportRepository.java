package ir.pgu.report.repository;

import ir.pgu.report.model.Report;
import ir.pgu.report.model.ReportStatus;
import ir.pgu.report.model.ReportTargetType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReportRepository extends JpaRepository<Report, Long> {

    @EntityGraph(attributePaths = {"reporter", "resolvedBy"})
    List<Report> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"reporter", "resolvedBy"})
    List<Report> findByStatusOrderByCreatedAtDesc(ReportStatus status);

    boolean existsByReporterIdAndTargetTypeAndTargetIdAndStatus(
            Long reporterId,
            ReportTargetType targetType,
            Long targetId,
            ReportStatus status
    );

    List<Report> findByTargetTypeAndTargetIdAndStatus(
            ReportTargetType targetType,
            Long targetId,
            ReportStatus status
    );
}