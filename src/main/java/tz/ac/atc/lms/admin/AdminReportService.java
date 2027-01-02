package tz.ac.atc.lms.admin;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.course.CourseRepository;
import tz.ac.atc.lms.course.LessonCompletionRepository;
import tz.ac.atc.lms.course.LessonRepository;
import tz.ac.atc.lms.quiz.QuizService;
import tz.ac.atc.lms.user.UserRepository;

@Service
public class AdminReportService {
    private final UserRepository users;
    private final CourseRepository courses;
    private final LessonRepository lessons;
    private final LessonCompletionRepository completions;
    private final QuizService quizzes;

    public AdminReportService(
            UserRepository users,
            CourseRepository courses,
            LessonRepository lessons,
            LessonCompletionRepository completions,
            QuizService quizzes) {
        this.users = users;
        this.courses = courses;
        this.lessons = lessons;
        this.completions = completions;
        this.quizzes = quizzes;
    }

    @Transactional(readOnly = true)
    public Reports reports() {
        List<ProgrammeEnrollment> programmes =
                users.countStudentsPerProgramme().stream()
                        .map(
                                item ->
                                        new ProgrammeEnrollment(
                                                item.getProgramme(), item.getStudentCount()))
                        .toList();
        return new Reports(
                programmes,
                courses.count(),
                lessons.countPublishedLessons(),
                completions.count(),
                quizzes.submittedCount(),
                quizzes.latestAdminResults(0, 25).getContent());
    }

    public record Reports(
            List<ProgrammeEnrollment> programmes,
            long modules,
            long publishedLessons,
            long completedLessons,
            long quizSubmissions,
            List<QuizService.ResultRow> recentQuizResults) {}

    public record ProgrammeEnrollment(String programme, long students) {}
}
