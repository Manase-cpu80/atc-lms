package tz.ac.atc.lms.admin;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.CourseRepository;
import tz.ac.atc.lms.course.Lesson;
import tz.ac.atc.lms.course.LessonRepository;
import tz.ac.atc.lms.user.UserRepository;

@Service
public class AdminDashboardService {
    private static final DateTimeFormatter EAT_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm")
                    .withZone(ZoneId.of("Africa/Dar_es_Salaam"));
    private final UserRepository users;
    private final CourseRepository courses;
    private final LessonRepository lessons;

    public AdminDashboardService(
            UserRepository users, CourseRepository courses, LessonRepository lessons) {
        this.users = users;
        this.courses = courses;
        this.lessons = lessons;
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard() {
        List<PendingLecturer> pending =
                users.findAllByApprovedFalseOrderByIdDesc(PageRequest.of(0, 5)).stream()
                        .map(
                                instructor ->
                                        new PendingLecturer(
                                                instructor.getId(),
                                                instructor.getName(),
                                                instructor.getEmail(),
                                                instructor.getDepartment(),
                                                instructor.getTitle()))
                        .toList();
        List<RecentRegistration> registrations =
                users.findAllByOrderByIdDesc(PageRequest.of(0, 5)).stream()
                        .map(
                                user ->
                                        new RecentRegistration(
                                                user.getId(),
                                                user.getName(),
                                                user.getEmail(),
                                                user.role()))
                        .toList();
        List<RecentLesson> recentLessons =
                lessons
                        .findByPublishedTrueAndPublishedAtIsNotNullOrderByPublishedAtDescIdDesc(
                                PageRequest.of(0, 5))
                        .stream()
                        .map(AdminDashboardService::recentLesson)
                        .toList();
        List<ProgrammeCount> programmes =
                users.countStudentsPerProgramme().stream()
                        .map(row -> new ProgrammeCount(row.getProgramme(), row.getStudentCount()))
                        .toList();
        return new Dashboard(
                users.countStudents(),
                users.countApprovedLecturers(),
                users.countPendingLecturers(),
                courses.count(),
                lessons.countPublishedLessons(),
                courses.countByInstructorIsNull(),
                courses.countWithPublishedLessons(),
                courses.countWithoutPublishedLessons(),
                pending,
                registrations,
                recentLessons,
                programmes);
    }

    private static RecentLesson recentLesson(Lesson lesson) {
        Course course = lesson.getModule().getCourse();
        return new RecentLesson(
                lesson.getId(),
                lesson.getTitle(),
                course.getId(),
                course.getTitle(),
                course.getInstructor() == null ? "Unassigned" : course.getInstructor().getName(),
                lesson.getPublishedAt(),
                EAT_FORMAT.format(lesson.getPublishedAt()));
    }

    public record Dashboard(
            long students,
            long approvedLecturers,
            long pendingLecturers,
            long modules,
            long publishedLessons,
            long unassignedModules,
            long modulesWithPublishedLessons,
            long modulesWithoutPublishedLessons,
            List<PendingLecturer> pending,
            List<RecentRegistration> registrations,
            List<RecentLesson> recentLessons,
            List<ProgrammeCount> programmes) {}

    public record PendingLecturer(
            Long id, String name, String email, String department, String title) {}

    public record RecentRegistration(Long id, String name, String email, String role) {}

    public record RecentLesson(
            Long id,
            String title,
            Long courseId,
            String courseTitle,
            String lecturer,
            Instant publishedAt,
            String publishedAtLabel) {}

    public record ProgrammeCount(String programme, long students) {}
}
