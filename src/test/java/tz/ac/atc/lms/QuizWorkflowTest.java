package tz.ac.atc.lms;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.admin.AdminReportService;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.CourseRepository;
import tz.ac.atc.lms.quiz.QuestionType;
import tz.ac.atc.lms.quiz.Quiz;
import tz.ac.atc.lms.quiz.QuizRepository;
import tz.ac.atc.lms.quiz.QuizService;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Import(QuizWorkflowTest.QuizTestClockConfiguration.class)
@Transactional
class QuizWorkflowTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired CourseRepository courses;
    @Autowired QuizRepository quizRepository;
    @Autowired QuizService quizzes;
    @Autowired AdminReportService reports;
    @Autowired MutableClock clock;

    private Instructor lecturer;
    private Instructor otherLecturer;
    private Student student;
    private Student otherStudent;
    private Student outsideStudent;
    private Admin admin;
    private Course course;

    @BeforeEach
    void setUp() {
        clock.set(Instant.parse("2027-01-01T12:00:00Z"));
        lecturer = users.save(instructor("lecturer", true));
        otherLecturer = users.save(instructor("other-lecturer", true));
        student = users.save(student("student", "Information Technology", "4"));
        otherStudent = users.save(student("other-student", "Information Technology", "4"));
        outsideStudent = users.save(student("outside-student", "Computer Science", "5"));
        admin = users.save(new Admin("Quiz Admin", email("admin"), "hash"));
        course =
                courses.saveAndFlush(
                        new Course(
                                "Quiz module",
                                "Module for quiz tests",
                                lecturer,
                                "Diploma in Information Technology",
                                4,
                                1,
                                null,
                                null,
                                null));
        course.publish();
        courses.saveAndFlush(course);
    }

    @Test
    void allQuestionTypesAreMarkedOnTheServerAndStudentViewHasNoMarkingKeys() throws Exception {
        Quiz quiz = createQuiz(course, "Mixed assessment", 1);
        var multipleChoice =
                quizzes.addQuestion(
                        lecturer,
                        quiz.getId(),
                        QuestionType.MULTIPLE_CHOICE,
                        "Choose the right option",
                        new BigDecimal("1.50"),
                        List.of("Other", "Chosen option"),
                        List.of(1),
                        null);
        var multipleAnswer =
                quizzes.addQuestion(
                        lecturer,
                        quiz.getId(),
                        QuestionType.MULTIPLE_ANSWER,
                        "Choose both correct options",
                        new BigDecimal("2.00"),
                        List.of("One", "Two", "Wrong"),
                        List.of(0, 1),
                        null);
        var trueFalse =
                quizzes.addQuestion(
                        lecturer,
                        quiz.getId(),
                        QuestionType.TRUE_FALSE,
                        "The statement is true",
                        BigDecimal.ONE,
                        List.of(),
                        List.of(),
                        "true");
        quizzes.addQuestion(
                lecturer,
                quiz.getId(),
                QuestionType.SHORT_ANSWER,
                "Name the hidden keyword",
                new BigDecimal("2.50"),
                List.of(),
                List.of(),
                "Nyerere-Secret-Key");
        quizzes.publish(lecturer, quiz.getId());

        var attempt = quizzes.startAttempt(student, quiz.getId());
        var view = quizzes.attemptView(student, attempt.getId());
        assertFalse(view.toString().contains("Nyerere-Secret-Key"));
        assertFalse(view.toString().contains("correct=true"));
        mvc.perform(
                        get("/student/quiz-attempts/" + attempt.getId())
                                .with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Nyerere-Secret-Key"))))
                .andExpect(content().string(not(containsString("correct=true"))));

        Map<Long, List<String>> answers =
                Map.of(
                        multipleChoice.getId(),
                        List.of(view.questions().get(0).options().get(1).id().toString()),
                        multipleAnswer.getId(),
                        List.of(
                                view.questions().get(1).options().get(0).id().toString(),
                                view.questions().get(1).options().get(1).id().toString()),
                        trueFalse.getId(),
                        List.of(view.questions().get(2).options().getFirst().id().toString()),
                        quiz.getQuestions().get(3).getId(),
                        List.of("  nyerere-secret-key  "));

        var submitted = quizzes.submit(student, attempt.getId(), answers);
        assertEquals(new BigDecimal("7.00"), submitted.getScore());
        assertTrue(submitted.isSubmitted());
        assertEquals(0, quizzes.studentResults(student).size(), "unpublished marks stay private");
        assertEquals(1, reports.reports().quizSubmissions());
        assertEquals(
                "Quiz Student", reports.reports().recentQuizResults().getFirst().studentName());

        mvc.perform(
                        get("/student/quiz-attempts/" + attempt.getId())
                                .with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/admin/reports").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Mixed assessment")))
                .andExpect(content().string(containsString("Quiz Student")));
        mvc.perform(get("/instructor/results").with(user(lecturer.getEmail()).roles("INSTRUCTOR")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Mixed assessment")))
                .andExpect(content().string(containsString("Quiz Student")));
        mvc.perform(get("/student/grades").with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Mixed assessment"))));
    }

    @Test
    void curriculumAndAttemptOwnershipAreEnforcedAndAttemptsAreLimited() {
        Quiz quiz = createQuiz(course, "Limited quiz", 1);
        quizzes.addQuestion(
                lecturer,
                quiz.getId(),
                QuestionType.SHORT_ANSWER,
                "Answer",
                BigDecimal.ONE,
                List.of(),
                List.of(),
                "yes");
        quizzes.publish(lecturer, quiz.getId());

        assertThrows(
                AccessDeniedException.class,
                () -> quizzes.startAttempt(outsideStudent, quiz.getId()));
        var attempt = quizzes.startAttempt(student, quiz.getId());
        assertThrows(
                AccessDeniedException.class,
                () -> quizzes.attemptView(otherStudent, attempt.getId()));
        assertThrows(
                AccessDeniedException.class, () -> quizzes.publish(otherLecturer, quiz.getId()));
        quizzes.submit(student, attempt.getId(), Map.of());
        assertThrows(
                IllegalStateException.class, () -> quizzes.startAttempt(student, quiz.getId()));
        assertThrows(
                IllegalStateException.class,
                () -> quizzes.submit(student, attempt.getId(), Map.of()));
    }

    @Test
    void futureQuizAndInvalidQuestionCannotBeStartedOrPublished() {
        Instant now = clock.instant();
        Quiz future =
                quizzes.createQuiz(
                        lecturer,
                        course.getId(),
                        "Future quiz",
                        now.plusSeconds(600),
                        now.plusSeconds(3600),
                        20,
                        1);
        quizzes.addQuestion(
                lecturer,
                future.getId(),
                QuestionType.TRUE_FALSE,
                "True?",
                BigDecimal.ONE,
                List.of(),
                List.of(),
                "true");
        quizzes.publish(lecturer, future.getId());
        assertFalse(
                quizzes.studentQuizzes(student).stream()
                        .anyMatch(item -> item.id().equals(future.getId())));
        assertThrows(
                IllegalStateException.class, () -> quizzes.startAttempt(student, future.getId()));

        Quiz expired =
                quizzes.createQuiz(
                        lecturer,
                        course.getId(),
                        "Expired quiz",
                        now.minusSeconds(600),
                        now.minusSeconds(60),
                        20,
                        1);
        quizzes.addQuestion(
                lecturer,
                expired.getId(),
                QuestionType.TRUE_FALSE,
                "True?",
                BigDecimal.ONE,
                List.of(),
                List.of(),
                "true");
        quizzes.publish(lecturer, expired.getId());
        assertThrows(
                IllegalStateException.class, () -> quizzes.startAttempt(student, expired.getId()));

        Quiz empty = createQuiz(course, "Empty draft", 1);
        assertThrows(IllegalStateException.class, () -> quizzes.publish(lecturer, empty.getId()));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        quizzes.addQuestion(
                                lecturer,
                                empty.getId(),
                                QuestionType.MULTIPLE_CHOICE,
                                "Pick one",
                                BigDecimal.ONE,
                                List.of("Only one"),
                                List.of(0),
                                null));
    }

    @Test
    void serverRejectsSubmissionAfterTheDurationExpires() {
        Quiz quiz = createQuiz(course, "Timed quiz", 2);
        quizzes.addQuestion(
                lecturer,
                quiz.getId(),
                QuestionType.SHORT_ANSWER,
                "Answer",
                BigDecimal.ONE,
                List.of(),
                List.of(),
                "yes");
        quizzes.publish(lecturer, quiz.getId());
        var attempt = quizzes.startAttempt(student, quiz.getId());
        clock.advance(Duration.ofMinutes(30));
        assertThrows(
                IllegalStateException.class, () -> quizzes.attemptView(student, attempt.getId()));
        assertThrows(
                IllegalStateException.class,
                () -> quizzes.submit(student, attempt.getId(), Map.of()));
        assertEquals(2, quizzes.startAttempt(student, quiz.getId()).getAttemptNumber());
    }

    @TestConfiguration
    static class QuizTestClockConfiguration {
        @Bean
        @Primary
        MutableClock mutableQuizClock() {
            return new MutableClock();
        }
    }

    static class MutableClock extends Clock {
        private final AtomicReference<Instant> instant =
                new AtomicReference<>(Instant.parse("2027-01-01T12:00:00Z"));

        void set(Instant value) {
            instant.set(value);
        }

        void advance(Duration duration) {
            instant.updateAndGet(value -> value.plus(duration));
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant.get();
        }
    }

    @Test
    void roleBoundariesAndCsrfProtectQuizActions() throws Exception {
        Quiz quiz = createQuiz(course, "Secured quiz", 1);
        quizzes.addQuestion(
                lecturer,
                quiz.getId(),
                QuestionType.TRUE_FALSE,
                "True?",
                BigDecimal.ONE,
                List.of(),
                List.of(),
                "true");

        mvc.perform(get("/instructor/quizzes").with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/student/quizzes").with(user(lecturer.getEmail()).roles("INSTRUCTOR")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/reports").with(user(lecturer.getEmail()).roles("INSTRUCTOR")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/instructor/quizzes/" + quiz.getId() + "/publish")
                                .with(user(otherLecturer.getEmail()).roles("INSTRUCTOR"))
                                .with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/instructor/quizzes/" + quiz.getId() + "/publish")
                                .with(user(lecturer.getEmail()).roles("INSTRUCTOR")))
                .andExpect(status().isForbidden());
        assertFalse(quizRepository.findById(quiz.getId()).orElseThrow().isPublished());
    }

    @Test
    void adminsApproveThenPublishMarksAndEveryChangeIsRecorded() throws Exception {
        Quiz quiz = createQuiz(course, "Reviewable quiz", 1);
        quizzes.addQuestion(
                lecturer,
                quiz.getId(),
                QuestionType.TRUE_FALSE,
                "True?",
                BigDecimal.ONE,
                List.of(),
                List.of(),
                "true");
        quizzes.publish(lecturer, quiz.getId());
        var attempt = quizzes.startAttempt(student, quiz.getId());
        var question = quiz.getQuestions().getFirst();
        var option = question.getOptions().getFirst();
        var submitted =
                quizzes.submit(
                        student,
                        attempt.getId(),
                        Map.of(question.getId(), List.of(option.getId().toString())));

        mvc.perform(get("/admin/results").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Reviewable quiz")))
                .andExpect(content().string(containsString("PENDING")));
        mvc.perform(
                        post("/admin/results/" + submitted.getId() + "/approve")
                                .with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/results/" + submitted.getId() + "/approve")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertEquals(0, quizzes.studentResults(student).size());
        mvc.perform(
                        post("/admin/results/" + submitted.getId() + "/publish")
                                .with(user(admin.getEmail()).roles("ADMIN"))
                                .with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertEquals(1, quizzes.studentResults(student).size());
        mvc.perform(
                        get("/admin/results/" + submitted.getId() + "/history")
                                .with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("APPROVED")))
                .andExpect(content().string(containsString("PUBLISHED")));
        mvc.perform(get("/admin/results").with(user(student.getEmail()).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/admin/results/" + submitted.getId() + "/publish")
                                .with(user(lecturer.getEmail()).roles("INSTRUCTOR"))
                                .with(csrf()))
                .andExpect(status().isForbidden());
    }

    private Quiz createQuiz(Course module, String title, int attemptLimit) {
        Instant now = clock.instant();
        return quizzes.createQuiz(
                lecturer,
                module.getId(),
                title,
                now.minusSeconds(60),
                now.plusSeconds(3600),
                30,
                attemptLimit);
    }

    private Instructor instructor(String prefix, boolean approved) {
        return new Instructor(
                "Quiz " + prefix,
                email(prefix),
                "hash",
                "STA-" + UUID.randomUUID(),
                "Information and Communication Technology",
                "Lecturer",
                "0712345678",
                approved);
    }

    private Student student(String prefix, String programme, String ntaLevel) {
        return new Student(
                "Quiz Student",
                email(prefix),
                "hash",
                "REG-" + UUID.randomUUID(),
                "Information and Communication Technology",
                programme,
                ntaLevel,
                1,
                "0712345678");
    }

    private static String email(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@atc.ac.tz";
    }
}
