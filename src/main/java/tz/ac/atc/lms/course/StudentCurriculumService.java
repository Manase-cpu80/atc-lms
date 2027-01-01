package tz.ac.atc.lms.course;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.user.Student;

/** Reads a student's curriculum and enforces access against their saved programme and level. */
@Service
public class StudentCurriculumService {
    private static final Map<String, String> PROGRAMMES =
            Map.of(
                    "D|Computer Science", "Diploma in Computer Science",
                    "D|Information Technology", "Diploma in Information Technology",
                    "D|Cyber Security and Digital Forensics",
                            "Diploma in Cyber Security and Digital Forensics",
                    "D|Multimedia and Animation Technology",
                            "Diploma in Multimedia and Animation Technology",
                    "B|Computer Science", "Bachelor of Computer Science",
                    "B|Information Technology", "Bachelor of Information Technology");

    private final CourseRepository courses;
    private final IctCurriculumCatalogue catalogue;

    public StudentCurriculumService(CourseRepository courses, IctCurriculumCatalogue catalogue) {
        this.courses = courses;
        this.catalogue = catalogue;
    }

    @Transactional(readOnly = true)
    public Map<Integer, List<StudentModuleSummary>> modulesFor(Student student) {
        if (student == null || student.getProgramme() == null || student.getNtaLevel() == null)
            return Map.of();
        Curriculum curriculum;
        try {
            curriculum = curriculumFor(student);
        } catch (AccessDeniedException ex) {
            return Map.of();
        }
        Map<Integer, List<StudentModuleSummary>> grouped = new LinkedHashMap<>();
        Map<String, Course> seededModules = new java.util.HashMap<>();
        courses.findActiveCurriculumCourses(
                        curriculum.programme(), curriculum.ntaLevel(), curriculum.semesters())
                .forEach(
                        course ->
                                seededModules.put(
                                        course.getSemester() + "|" + course.getTitle(), course));
        for (IctCurriculumCatalogue.Module module :
                catalogue.modules(
                        curriculum.programme(), curriculum.ntaLevel(), curriculum.semesters())) {
            Course course = seededModules.get(module.semester() + "|" + module.name());
            int lessonCount =
                    course != null && course.isPublished()
                            ? course.getModules().stream()
                                    .mapToInt(
                                            item ->
                                                    (int)
                                                            item.getLessons().stream()
                                                                    .filter(Lesson::isPublished)
                                                                    .count())
                                    .sum()
                            : 0;
            grouped.computeIfAbsent(module.semester(), ignored -> new java.util.ArrayList<>())
                    .add(new StudentModuleSummary(module, course, lessonCount));
        }
        grouped.replaceAll((semester, modules) -> List.copyOf(modules));
        return java.util.Collections.unmodifiableMap(grouped);
    }

    @Transactional(readOnly = true)
    public Course requireStudentModule(Student student, long courseId) {
        Curriculum curriculum = curriculumFor(student);
        Course course =
                courses.findById(courseId)
                        .orElseThrow(() -> new IllegalArgumentException("Module not found"));
        if (course.isArchived()) throw new AccessDeniedException("This module has been archived");
        if (!java.util.Objects.equals(course.getProgramme(), curriculum.programme())
                || !java.util.Objects.equals(course.getNtaLevel(), curriculum.ntaLevel())
                || !curriculum.semesters().contains(course.getSemester())) {
            throw new AccessDeniedException("This module is outside your programme and NTA level");
        }
        if (!course.isPublished()) {
            throw new AccessDeniedException("This module is not published");
        }
        course.getModules().forEach(module -> module.getLessons().size());
        return course;
    }

    @Transactional(readOnly = true)
    public Lesson requireStudentLesson(Student student, long courseId, long lessonId) {
        Course course = requireStudentModule(student, courseId);
        return course.getModules().stream()
                .flatMap(module -> module.getLessons().stream())
                .filter(lesson -> lesson.getId().equals(lessonId))
                .filter(Lesson::isPublished)
                .findFirst()
                .orElseThrow(() -> new AccessDeniedException("This lesson is outside this module"));
    }

    private static Curriculum curriculumFor(Student student) {
        if (student == null) throw new AccessDeniedException("A student account is required");
        if (!"Information and Communication Technology".equals(student.getDepartment()))
            throw new AccessDeniedException("Student department is not in the ICT curriculum");
        String award;
        int ntaLevel;
        List<Integer> semesters;
        switch (student.getNtaLevel()) {
            case "4" -> {
                award = "D";
                ntaLevel = 4;
                semesters = List.of(1, 2);
            }
            case "5" -> {
                award = "D";
                ntaLevel = 5;
                semesters = List.of(1, 2);
            }
            case "6" -> {
                award = "D";
                ntaLevel = 6;
                semesters = List.of(1, 2);
            }
            case "7-1" -> {
                award = "B";
                ntaLevel = 7;
                semesters = List.of(1, 2);
            }
            case "7-2" -> {
                award = "B";
                ntaLevel = 7;
                semesters = List.of(3, 4);
            }
            case "8" -> {
                award = "B";
                ntaLevel = 8;
                semesters = List.of(1, 2);
            }
            default -> throw new AccessDeniedException("Student NTA level is not supported");
        }
        String programme = PROGRAMMES.get(award + "|" + student.getProgramme());
        if (programme == null)
            throw new AccessDeniedException("Student programme is not in the ICT curriculum");
        return new Curriculum(programme, ntaLevel, semesters);
    }

    private record Curriculum(String programme, int ntaLevel, List<Integer> semesters) {}

    public record StudentModuleSummary(
            IctCurriculumCatalogue.Module module, Course course, int publishedLessonCount) {
        public boolean hasPublishedLessons() {
            return publishedLessonCount > 0;
        }
    }
}
