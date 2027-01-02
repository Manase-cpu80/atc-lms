package tz.ac.atc.lms.quiz;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import tz.ac.atc.lms.user.User;

@Entity
@Table(name = "quiz_result_status_history")
public class QuizResultStatusHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attempt_id", nullable = false)
    private QuizAttempt attempt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_id", nullable = false)
    private User actor;

    @Enumerated(EnumType.STRING)
    private QuizResultStatus fromStatus;

    @Enumerated(EnumType.STRING)
    private QuizResultStatus toStatus;

    private Instant changedAt;

    protected QuizResultStatusHistory() {}

    public QuizResultStatusHistory(
            QuizAttempt attempt,
            User actor,
            QuizResultStatus fromStatus,
            QuizResultStatus toStatus,
            Instant changedAt) {
        this.attempt = attempt;
        this.actor = actor;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.changedAt = changedAt;
    }

    public QuizResultStatus getFromStatus() {
        return fromStatus;
    }

    public QuizResultStatus getToStatus() {
        return toStatus;
    }

    public Instant getChangedAt() {
        return changedAt;
    }

    public User getActor() {
        return actor;
    }
}
