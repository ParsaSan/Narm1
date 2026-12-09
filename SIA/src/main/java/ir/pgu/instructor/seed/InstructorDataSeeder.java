package ir.pgu.instructor.seed;

import ir.pgu.course.model.Course;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.instructor.model.Instructor;
import ir.pgu.instructor.repository.InstructorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@Order(4)
@RequiredArgsConstructor
public class InstructorDataSeeder implements CommandLineRunner {

    private final CourseRepository courseRepository;
    private final InstructorRepository instructorRepository;

    @Override
    @Transactional
    public void run(String... args) {
        List<Course> courses = courseRepository.findAll();
        if (courses.isEmpty()) {
            return;
        }

        Map<String, Instructor> cache = new HashMap<>();
        for (Instructor existing : instructorRepository.findAll()) {
            cache.put(normalizeName(existing.getName()), existing);
        }

        int linkedCount = 0;
        for (Course course : courses) {
            String rawName = course.getInstructor();
            if (rawName == null || rawName.isBlank()) {
                continue;
            }

            String cleanName = rawName.trim();
            String key = normalizeName(cleanName);

            Instructor instructor = cache.computeIfAbsent(key, k -> {
                Instructor created = new Instructor();
                created.setName(cleanName);
                created.setDepartment("مهندسی کامپیوتر");
                return instructorRepository.save(created);
            });

            if (!instructor.getId().equals(course.getInstructorId())) {
                course.setInstructorId(instructor.getId());
                courseRepository.save(course);
                linkedCount++;
            }
        }

        log.info(">>> اساتید ({} استاد) آماده و {} درس به instructorId متصل شدند.",
                cache.size(), linkedCount);
    }

    private String normalizeName(String name) {
        return name.trim().replaceAll("\\s+", " ");
    }
}