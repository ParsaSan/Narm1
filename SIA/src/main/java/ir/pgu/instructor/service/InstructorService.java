package ir.pgu.instructor.service;

import ir.pgu.course.model.Course;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.instructor.dto.InstructorDetailResponse;
import ir.pgu.instructor.dto.InstructorSummaryResponse;
import ir.pgu.instructor.dto.ReviewResponse;
import ir.pgu.instructor.model.Instructor;
import ir.pgu.instructor.model.InstructorReview;
import ir.pgu.instructor.repository.InstructorRepository;
import ir.pgu.instructor.repository.InstructorReviewRepository;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class InstructorService {

    private final InstructorRepository instructorRepository;
    private final InstructorReviewRepository reviewRepository;
    private final CourseRepository courseRepository;
    private final InstructorReviewService reviewService;

    @Transactional(readOnly = true)
    public List<InstructorSummaryResponse> getAllInstructors() {
        List<Instructor> instructors = instructorRepository.findAllByOrderByNameAsc();

        Map<Long, double[]> statsMap = new HashMap<>();
        for (Object[] row : reviewRepository.findRatingStatsForAllInstructors()) {
            Long instructorId = ((Number) row[0]).longValue();
            double avg = row[1] == null ? 0.0 : ((Number) row[1]).doubleValue();
            double count = row[2] == null ? 0.0 : ((Number) row[2]).doubleValue();
            statsMap.put(instructorId, new double[]{avg, count});
        }

        Map<Long, Integer> courseCounts = new HashMap<>();
        for (Course c : courseRepository.findAll()) {
            if (c.getInstructorId() != null) {
                courseCounts.merge(c.getInstructorId(), 1, Integer::sum);
            }
        }

        return instructors.stream()
                .map(i -> {
                    double[] stats = statsMap.getOrDefault(i.getId(), new double[]{0.0, 0.0});
                    double avgRounded = Math.round(stats[0] * 100.0) / 100.0;
                    long count = (long) stats[1];
                    int coursesCount = courseCounts.getOrDefault(i.getId(), 0);

                    return new InstructorSummaryResponse(
                            i.getId(),
                            i.getName(),
                            i.getDepartment(),
                            avgRounded,
                            count,
                            coursesCount
                    );
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public InstructorDetailResponse getInstructorDetail(Long instructorId, User currentUser) {
        Instructor instructor = instructorRepository.findById(instructorId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "استاد موردنظر پیدا نشد."
                ));

        List<InstructorReview> reviews =
                reviewRepository.findByInstructorIdOrderByCreatedAtDesc(instructorId);

        Map<Integer, Long> distribution = buildEmptyDistribution();
        long sum = 0;
        for (InstructorReview r : reviews) {
            distribution.merge(r.getRating(), 1L, Long::sum);
            sum += r.getRating();
        }

        long total = reviews.size();
        double average = total == 0 ? 0.0 : Math.round(((double) sum / total) * 100.0) / 100.0;

        List<InstructorDetailResponse.InstructorCourseDto> courses =
                courseRepository.findByInstructorId(instructorId).stream()
                        .map(c -> new InstructorDetailResponse.InstructorCourseDto(
                                c.getId(), c.getCode(), c.getTitle()
                        ))
                        .toList();

        List<ReviewResponse> reviewDtos = reviews.stream()
                .map(r -> reviewService.toDto(r, currentUser))
                .toList();

        return new InstructorDetailResponse(
                instructor.getId(),
                instructor.getName(),
                instructor.getDepartment(),
                instructor.getBio(),
                average,
                total,
                distribution,
                courses,
                reviewDtos
        );
    }

    private Map<Integer, Long> buildEmptyDistribution() {
        Map<Integer, Long> map = new LinkedHashMap<>();
        for (int star = 5; star >= 1; star--) {
            map.put(star, 0L);
        }
        return map;
    }
}