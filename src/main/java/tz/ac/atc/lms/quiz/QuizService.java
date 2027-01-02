package tz.ac.atc.lms.quiz;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.CourseService;
import tz.ac.atc.lms.course.StudentCurriculumService;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.Student;

@Service
public class QuizService {
    private static final DateTimeFormatter EAST_AFRICA_TIME =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm")
                    .withZone(ZoneId.of("Africa/Dar_es_Salaam"));
    private final QuizRepository quizzes;
    private final QuestionRepository questions;
    private final QuizAttemptRepository attempts;
    private final CourseService courses;
    private final StudentCurriculumService curriculum;
    private final Clock clock;

    public QuizService(
            QuizRepository quizzes,
            QuestionRepository questions,
            QuizAttemptRepository attempts,
            CourseService courses,
            StudentCurriculumService curriculum,
            Clock quizClock) {
        this.quizzes = quizzes;
        this.questions = questions;
        this.attempts = attempts;
        this.courses = courses;
        this.curriculum = curriculum;
        this.clock = quizClock;
    }

    @Transactional
    public Quiz createQuiz(
            Instructor instructor,
            long courseId,
            String title,
            Instant opensAt,
            Instant dueAt,
            int durationMinutes,
            int attemptLimit) {
        requireApproved(instructor);
        Course course = courses.requireOwnedCourse(courseId, instructor);
        String cleanTitle = required(title, "Quiz title is required");
        if (cleanTitle.length() > 150) throw new IllegalArgumentException("Quiz title is too long");
        if (opensAt == null || dueAt == null || !dueAt.isAfter(opensAt))
            throw new IllegalArgumentException("The due time must be after the opening time");
        if (durationMinutes < 1 || durationMinutes > 1440)
            throw new IllegalArgumentException("Quiz duration must be between 1 and 1440 minutes");
        if (attemptLimit < 1 || attemptLimit > 20)
            throw new IllegalArgumentException("Attempt limit must be between 1 and 20");
        return quizzes.save(
                new Quiz(
                        course,
                        cleanTitle,
                        opensAt,
                        dueAt,
                        durationMinutes,
                        attemptLimit,
                        Instant.now(clock)));
    }

    @Transactional
    public Question addQuestion(
            Instructor instructor,
            long quizId,
            QuestionType type,
            String prompt,
            BigDecimal points,
            List<String> optionTexts,
            List<Integer> correctPositions,
            String expectedAnswer) {
        Quiz quiz = ownedQuiz(quizId, instructor);
        if (quiz.isPublished())
            throw new IllegalStateException("Published quizzes cannot be edited");
        String cleanPrompt = required(prompt, "Question prompt is required");
        if (cleanPrompt.length() > 2000) throw new IllegalArgumentException("Question is too long");
        if (type == null || points == null || points.signum() <= 0 || points.scale() > 2)
            throw new IllegalArgumentException(
                    "Question points must be a positive number with at most 2 decimals");

        List<String> options = cleanOptions(optionTexts);
        int optionCount = options.size();
        Set<Integer> correct = correctPositions == null ? Set.of() : Set.copyOf(correctPositions);
        Question question =
                newQuestion(
                        type, cleanPrompt, quiz.getQuestions().size() + 1, points, expectedAnswer);
        switch (type) {
            case MULTIPLE_CHOICE -> {
                requireOptionBounds(options, 2, 10);
                if (correct.size() != 1
                        || correct.stream().anyMatch(i -> i < 0 || i >= optionCount))
                    throw new IllegalArgumentException("Choose exactly one correct option");
            }
            case MULTIPLE_ANSWER -> {
                requireOptionBounds(options, 2, 10);
                if (correct.isEmpty() || correct.stream().anyMatch(i -> i < 0 || i >= optionCount))
                    throw new IllegalArgumentException("Choose at least one correct option");
            }
            case TRUE_FALSE -> {
                required(expectedAnswer, "Choose the correct true or false answer");
                if (!expectedAnswer.equalsIgnoreCase("true")
                        && !expectedAnswer.equalsIgnoreCase("false"))
                    throw new IllegalArgumentException("Choose true or false as the answer");
                options = List.of("True", "False");
                correct = Set.of(expectedAnswer.equalsIgnoreCase("true") ? 0 : 1);
            }
            case SHORT_ANSWER -> {
                required(expectedAnswer, "A short-answer marking key is required");
                if (expectedAnswer.length() > 2000)
                    throw new IllegalArgumentException("Short-answer marking key is too long");
                if (!options.isEmpty())
                    throw new IllegalArgumentException("Short-answer questions do not use options");
            }
        }
        for (int i = 0; i < options.size(); i++)
            question.addOption(options.get(i), correct.contains(i));
        quiz.addQuestion(question);
        return questions.saveAndFlush(question);
    }

    @Transactional
    public void publish(Instructor instructor, long quizId) {
        Quiz quiz = ownedQuiz(quizId, instructor);
        if (quiz.getQuestions().isEmpty())
            throw new IllegalStateException("Add at least one question before publishing");
        quiz.publish();
    }

    @Transactional(readOnly = true)
    public List<QuizSummary> lecturerQuizzes(Instructor instructor) {
        requireApproved(instructor);
        return quizzes.findAllByCourseInstructorIdOrderByCreatedAtDesc(instructor.getId()).stream()
                .map(
                        quiz ->
                                new QuizSummary(
                                        quiz.getId(),
                                        quiz.getTitle(),
                                        quiz.getCourse().getTitle(),
                                        quiz.isPublished(),
                                        quiz.getQuestions().size(),
                                        attempts.countByQuizIdAndSubmittedAtIsNotNull(quiz.getId()),
                                        EAST_AFRICA_TIME.format(quiz.getOpensAt()),
                                        EAST_AFRICA_TIME.format(quiz.getDueAt()),
                                        quiz.getQuestions().stream()
                                                .map(
                                                        question ->
                                                                new QuestionOutline(
                                                                        question.getPosition(),
                                                                        question.type(),
                                                                        question.getPrompt(),
                                                                        question.getPoints()))
                                                .toList()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StudentQuizCard> studentQuizzes(Student student) {
        requireStudent(student);
        List<Long> courseIds =
                curriculum.modulesFor(student).values().stream()
                        .flatMap(List::stream)
                        .map(StudentCurriculumService.StudentModuleSummary::course)
                        .filter(java.util.Objects::nonNull)
                        .filter(Course::isPublished)
                        .map(Course::getId)
                        .toList();
        if (courseIds.isEmpty()) return List.of();
        Instant now = Instant.now(clock);
        return quizzes.findAllByPublishedTrueAndCourseIdInOrderByDueAtAsc(courseIds).stream()
                .filter(quiz -> !now.isBefore(quiz.getOpensAt()) && now.isBefore(quiz.getDueAt()))
                .map(
                        quiz ->
                                new StudentQuizCard(
                                        quiz.getId(),
                                        quiz.getTitle(),
                                        quiz.getCourse().getTitle(),
                                        EAST_AFRICA_TIME.format(quiz.getDueAt()),
                                        quiz.getDurationMinutes(),
                                        quiz.getAttemptLimit()))
                .toList();
    }

    @Transactional
    public QuizAttempt startAttempt(Student student, long quizId) {
        requireStudent(student);
        Quiz quiz = quizzes.findPublishedForUpdate(quizId).orElseThrow(QuizService::notFound);
        curriculum.requireStudentModule(student, quiz.getCourse().getId());
        Instant now = Instant.now(clock);
        if (now.isBefore(quiz.getOpensAt()) || !now.isBefore(quiz.getDueAt()))
            throw new IllegalStateException("This quiz is not open");
        List<QuizAttempt> thisQuiz =
                attempts.findAllByQuizIdAndStudentIdOrderByAttemptNumberDesc(
                        quizId, student.getId());
        if (!thisQuiz.isEmpty()) {
            QuizAttempt latest = thisQuiz.getFirst();
            if (!latest.isSubmitted() && now.isBefore(deadline(latest))) return latest;
        }
        long used = thisQuiz.size();
        if (used >= quiz.getAttemptLimit())
            throw new IllegalStateException("No quiz attempts remain");
        BigDecimal maximum =
                quiz.getQuestions().stream()
                        .map(Question::getPoints)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
        return attempts.save(
                new QuizAttempt(quiz, student, Math.toIntExact(used + 1), now, maximum));
    }

    @Transactional(readOnly = true)
    public AttemptView attemptView(Student student, long attemptId) {
        QuizAttempt attempt = studentAttempt(student, attemptId);
        if (attempt.isSubmitted())
            throw new IllegalStateException("This attempt has been submitted");
        if (!Instant.now(clock).isBefore(deadline(attempt)))
            throw new IllegalStateException("The quiz time limit has expired");
        List<QuestionView> prompts =
                attempt.getQuiz().getQuestions().stream()
                        .map(
                                question ->
                                        new QuestionView(
                                                question.getId(),
                                                question.type(),
                                                question.getPrompt(),
                                                question.getPoints(),
                                                question.getOptions().stream()
                                                        .map(
                                                                option ->
                                                                        new OptionView(
                                                                                option.getId(),
                                                                                option.getText()))
                                                        .toList()))
                        .toList();
        return new AttemptView(
                attempt.getId(),
                attempt.getQuiz().getTitle(),
                prompts,
                deadline(attempt).toEpochMilli());
    }

    @Transactional
    public QuizAttempt submit(Student student, long attemptId, Map<Long, List<String>> submitted) {
        QuizAttempt attempt = studentAttempt(student, attemptId);
        if (attempt.isSubmitted())
            throw new IllegalStateException("This attempt has already been submitted");
        Instant now = Instant.now(clock);
        if (!now.isBefore(deadline(attempt)))
            throw new IllegalStateException("The quiz time limit has expired");
        BigDecimal score = BigDecimal.ZERO;
        Map<Long, List<String>> responses = submitted == null ? Map.of() : submitted;
        for (Question question : attempt.getQuiz().getQuestions()) {
            List<String> values = responses.getOrDefault(question.getId(), List.of());
            if (values == null) values = List.of();
            if (values.stream().anyMatch(value -> value == null || value.length() > 2000))
                throw new IllegalArgumentException("A response is too long");
            if (question.type() != QuestionType.SHORT_ANSWER) {
                Set<String> allowed =
                        question.getOptions().stream()
                                .map(option -> option.getId().toString())
                                .collect(Collectors.toSet());
                if (values.stream().anyMatch(value -> !allowed.contains(value)))
                    throw new IllegalArgumentException(
                            "A selected answer does not belong to this question");
            }
            if (values.size() > 1 && question.type() != QuestionType.MULTIPLE_ANSWER)
                throw new IllegalArgumentException("This question accepts one answer");
            if (!values.isEmpty()) attempt.addAnswer(question, String.join(",", values));
            score = score.add(question.score(values));
        }
        if (responses.keySet().stream()
                .anyMatch(
                        id ->
                                attempt.getQuiz().getQuestions().stream()
                                        .noneMatch(q -> q.getId().equals(id))))
            throw new IllegalArgumentException("A response does not belong to this quiz");
        attempt.submit(now, score);
        return attempt;
    }

    @Transactional(readOnly = true)
    public List<ResultRow> studentResults(Student student) {
        requireStudent(student);
        return attempts.findAllByStudentIdOrderByStartedAtDesc(student.getId()).stream()
                .filter(QuizAttempt::isSubmitted)
                .filter(attempt -> attempt.getResultStatus() == QuizResultStatus.PUBLISHED)
                .map(QuizService::resultRow)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<ResultRow> lecturerResults(Instructor instructor, int page, int size) {
        requireApproved(instructor);
        return attempts.findAllByQuizCourseInstructorIdAndSubmittedAtIsNotNullOrderBySubmittedAtDesc(
                        instructor.getId(), PageRequest.of(Math.max(page, 0), Math.min(size, 100)))
                .map(QuizService::resultRow);
    }

    @Transactional(readOnly = true)
    public Page<ResultRow> latestAdminResults(int page, int size) {
        return attempts.findAllBySubmittedAtIsNotNullOrderBySubmittedAtDesc(
                        PageRequest.of(Math.max(page, 0), Math.min(size, 100)))
                .map(QuizService::resultRow);
    }

    @Transactional(readOnly = true)
    public long submittedCount() {
        return attempts.countBySubmittedAtIsNotNull();
    }

    private Quiz ownedQuiz(long quizId, Instructor instructor) {
        requireApproved(instructor);
        Quiz quiz = quizzes.findById(quizId).orElseThrow(QuizService::notFound);
        courses.requireOwnedCourse(quiz.getCourse().getId(), instructor);
        return quiz;
    }

    private QuizAttempt studentAttempt(Student student, long attemptId) {
        requireStudent(student);
        QuizAttempt attempt = attempts.findById(attemptId).orElseThrow(QuizService::notFound);
        if (!attempt.getStudent().getId().equals(student.getId()))
            throw new AccessDeniedException("This quiz attempt belongs to another student");
        curriculum.requireStudentModule(student, attempt.getQuiz().getCourse().getId());
        return attempt;
    }

    private static Question newQuestion(
            QuestionType type,
            String prompt,
            int position,
            BigDecimal points,
            String expectedAnswer) {
        return switch (type) {
            case MULTIPLE_CHOICE -> new MultipleChoiceQuestion(prompt, position, points);
            case MULTIPLE_ANSWER -> new MultipleAnswerQuestion(prompt, position, points);
            case TRUE_FALSE -> new TrueFalseQuestion(prompt, position, points);
            case SHORT_ANSWER -> new ShortAnswerQuestion(prompt, position, points, expectedAnswer);
        };
    }

    private static List<String> cleanOptions(List<String> source) {
        if (source == null) return List.of();
        List<String> options =
                source.stream().map(value -> value == null ? "" : value.strip()).toList();
        if (options.stream().anyMatch(String::isBlank)
                || options.stream().anyMatch(value -> value.length() > 500))
            throw new IllegalArgumentException("Complete each option with at most 500 characters");
        if (options.stream().distinct().count() != options.size())
            throw new IllegalArgumentException("Question options must be unique");
        return options;
    }

    private static void requireOptionBounds(List<String> options, int min, int max) {
        if (options.size() < min || options.size() > max)
            throw new IllegalArgumentException("Add between " + min + " and " + max + " options");
    }

    private static String required(String value, String message) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(message);
        return value.strip();
    }

    private static void requireApproved(Instructor instructor) {
        if (instructor == null || !instructor.isApproved() || !instructor.isEnabled())
            throw new AccessDeniedException("An approved lecturer account is required");
    }

    private static void requireStudent(Student student) {
        if (student == null || !student.isEnabled())
            throw new AccessDeniedException("A student account is required");
    }

    private static Instant deadline(QuizAttempt attempt) {
        Instant durationEnd =
                attempt.getStartedAt()
                        .plus(Duration.ofMinutes(attempt.getQuiz().getDurationMinutes()));
        return durationEnd.isBefore(attempt.getQuiz().getDueAt())
                ? durationEnd
                : attempt.getQuiz().getDueAt();
    }

    private static ResultRow resultRow(QuizAttempt attempt) {
        return new ResultRow(
                attempt.getStudent().getName(),
                attempt.getQuiz().getTitle(),
                attempt.getQuiz().getCourse().getTitle(),
                attempt.getAttemptNumber(),
                attempt.getScore(),
                attempt.getMaximumScore(),
                attempt.getResultStatus(),
                EAST_AFRICA_TIME.format(attempt.getSubmittedAt()));
    }

    private static IllegalArgumentException notFound() {
        return new IllegalArgumentException("Quiz not found");
    }

    public record QuizSummary(
            Long id,
            String title,
            String courseTitle,
            boolean published,
            int questionCount,
            long submissions,
            String opensAt,
            String dueAt,
            List<QuestionOutline> questions) {}

    public record QuestionOutline(
            int position, QuestionType type, String prompt, BigDecimal points) {}

    public record StudentQuizCard(
            Long id,
            String title,
            String courseTitle,
            String dueAt,
            int durationMinutes,
            int attemptLimit) {}

    public record ResultRow(
            String studentName,
            String quizTitle,
            String moduleTitle,
            int attemptNumber,
            BigDecimal score,
            BigDecimal maximumScore,
            QuizResultStatus status,
            String submittedAt) {}

    public record OptionView(Long id, String text) {}

    public record QuestionView(
            Long id,
            QuestionType type,
            String prompt,
            BigDecimal points,
            List<OptionView> options) {}

    public record AttemptView(
            Long attemptId,
            String quizTitle,
            List<QuestionView> questions,
            long deadlineEpochMillis) {}
}
