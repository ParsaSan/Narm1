package ir.pgu.instructor.controller;

import ir.pgu.course.repository.CourseRepository;
import ir.pgu.instructor.model.Instructor;
import ir.pgu.instructor.repository.InstructorRepository;
import ir.pgu.profile.repository.EnrolledCourseRepository;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static ir.pgu.erp.parser.TextNormalizer.normalize;

@RestController
@RequiredArgsConstructor
public class CourseTeachersController {
    private final CourseRepository courses;
    private final InstructorRepository instructorRepository;
    private final EnrolledCourseRepository enrolledCourseRepository;

    public record Teacher(Long instructorId, String instructorName, boolean myInstructor) {}

    @GetMapping("/api/courses/{courseId}/reviews/instructors")
    @Transactional(readOnly = true)
    public List<Teacher> teachers(@PathVariable Long courseId, @AuthenticationPrincipal User user) {
        if (user == null || user.getId() == null)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        var course = courses.findById(courseId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND));
        var entry = enrolledCourseRepository.findByStudentUserIdAndCourseId(user.getId(), courseId);
        String mine = entry.map(e -> normalize(e.getInstructorName())).orElse("");
        var names = enrolledCourseRepository.instructorNamesForCourse(course.getId()).stream()
                .map(ir.pgu.erp.parser.TextNormalizer::normalize).filter(n -> !n.isBlank()).distinct().toList();
        var directory = new HashMap<String, List<Instructor>>();
        for (var teacher : instructorRepository.findAll()) {
            directory.computeIfAbsent(normalize(teacher.getName()), k -> new ArrayList<>()).add(teacher);
        }
        var members = new LinkedHashMap<Long, Instructor>();
        for (String name : names) {
            var matches = directory.getOrDefault(name, List.of());
            if (matches.size() == 1) members.put(matches.get(0).getId(), matches.get(0));
        }
        if (names.isEmpty() && members.isEmpty()) {
            if (course.getInstructorId() != null) {
                instructorRepository.findById(course.getInstructorId()).ifPresent(i -> members.put(i.getId(), i));
            } else {
                var old = directory.getOrDefault(normalize(course.getInstructor()), List.of());
                if (old.size() == 1) members.put(old.get(0).getId(), old.get(0));
            }
        }
        var matches = directory.getOrDefault(mine, List.of());
        Long personalId = !mine.isEmpty() && matches.size() == 1 && names.contains(mine)
                ? matches.get(0).getId() : null;
        return members.values().stream()
                .map(i -> new Teacher(i.getId(), i.getName(), Objects.equals(i.getId(), personalId)))
                .sorted(Comparator.comparing(Teacher::myInstructor).reversed()
                        .thenComparing(Teacher::instructorName)).toList();
    }
}
