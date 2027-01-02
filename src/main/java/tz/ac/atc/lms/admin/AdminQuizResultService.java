package tz.ac.atc.lms.admin;

import java.time.Clock;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.quiz.QuizAttempt;
import tz.ac.atc.lms.quiz.QuizAttemptRepository;
import tz.ac.atc.lms.quiz.QuizResultStatus;
import tz.ac.atc.lms.quiz.QuizResultStatusHistory;
import tz.ac.atc.lms.quiz.QuizResultStatusHistoryRepository;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserRepository;

@Service
public class AdminQuizResultService {
    private static final DateTimeFormatter EAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm")
                    .withZone(ZoneId.of("Africa/Dar_es_Salaam"));
    private final QuizAttemptRepository attempts;
    private final QuizResultStatusHistoryRepository history;
    private final UserRepository users;
    private final Clock clock;

    public AdminQuizResultService(
            QuizAttemptRepository attempts,
            QuizResultStatusHistoryRepository history,
            UserRepository users,
            Clock clock) {
        this.attempts = attempts;
        this.history = history;
        this.users = users;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<ResultItem> page(long actorId, int page) {
        requireAdmin(actorId);
        return attempts.findAllBySubmittedAtIsNotNullOrderByResultStatusAscSubmittedAtDesc(
                        PageRequest.of(Math.max(0, page), 25))
                .map(this::item);
    }

    @Transactional
    public void approve(long actorId, long attemptId) {
        transition(actorId, attemptId, QuizResultStatus.PENDING, QuizResultStatus.APPROVED);
    }

    @Transactional
    public void publish(long actorId, long attemptId) {
        transition(actorId, attemptId, QuizResultStatus.APPROVED, QuizResultStatus.PUBLISHED);
    }

    @Transactional(readOnly = true)
    public List<HistoryItem> history(long actorId, long attemptId) {
        requireAdmin(actorId);
        if (!attempts.existsById(attemptId)) throw new IllegalArgumentException("Result not found");
        return history.findAllByAttemptIdOrderByChangedAtDesc(attemptId).stream()
                .map(
                        event ->
                                new HistoryItem(
                                        event.getFromStatus(),
                                        event.getToStatus(),
                                        event.getActor().getName(),
                                        EAT.format(event.getChangedAt())))
                .toList();
    }

    private void transition(
            long actorId, long attemptId, QuizResultStatus expected, QuizResultStatus next) {
        Admin actor = requireAdmin(actorId);
        QuizAttempt attempt = attempts.findById(attemptId).orElseThrow();
        if (!attempt.isSubmitted())
            throw new IllegalStateException("Only submitted results can be reviewed");
        if (attempt.getResultStatus() != expected)
            throw new IllegalStateException("The result is not ready for this action");
        attempt.changeResultStatus(next);
        history.save(new QuizResultStatusHistory(attempt, actor, expected, next, clock.instant()));
    }

    private ResultItem item(QuizAttempt attempt) {
        return new ResultItem(
                attempt.getId(),
                attempt.getStudent().getName(),
                attempt.getQuiz().getTitle(),
                attempt.getQuiz().getCourse().getTitle(),
                attempt.getAttemptNumber(),
                attempt.getScore(),
                attempt.getMaximumScore(),
                attempt.getResultStatus(),
                EAT.format(attempt.getSubmittedAt()));
    }

    private Admin requireAdmin(long actorId) {
        User actor = users.findById(actorId).orElseThrow();
        if (!(actor instanceof Admin admin) || !admin.isEnabled())
            throw new AccessDeniedException("Administrator access is required");
        return admin;
    }

    public record ResultItem(
            long id,
            String studentName,
            String quizTitle,
            String moduleTitle,
            int attemptNumber,
            java.math.BigDecimal score,
            java.math.BigDecimal maximumScore,
            QuizResultStatus status,
            String submittedAt) {}

    public record HistoryItem(
            QuizResultStatus fromStatus,
            QuizResultStatus toStatus,
            String actorName,
            String changedAt) {}
}
