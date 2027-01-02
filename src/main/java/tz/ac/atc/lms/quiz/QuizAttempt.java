package tz.ac.atc.lms.quiz;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import tz.ac.atc.lms.user.Student;

@Entity
@Table(
        name = "quiz_attempts",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_quiz_student_attempt",
                        columnNames = {"quiz_id", "student_id", "attempt_number"}))
public class QuizAttempt {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id", nullable = false)
    private Quiz quiz;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(precision = 10, scale = 2)
    private BigDecimal score;

    @Column(name = "maximum_score", nullable = false, precision = 10, scale = 2)
    private BigDecimal maximumScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "result_status", nullable = false, length = 20)
    private QuizResultStatus resultStatus = QuizResultStatus.PENDING;

    @OneToMany(mappedBy = "attempt", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<QuizAnswer> answers = new ArrayList<>();

    protected QuizAttempt() {}

    public QuizAttempt(
            Quiz quiz,
            Student student,
            int attemptNumber,
            Instant startedAt,
            BigDecimal maximumScore) {
        this.quiz = quiz;
        this.student = student;
        this.attemptNumber = attemptNumber;
        this.startedAt = startedAt;
        this.maximumScore = maximumScore;
    }

    void submit(Instant at, BigDecimal score) {
        if (submittedAt != null) throw new IllegalStateException("Attempt was already submitted");
        submittedAt = at;
        this.score = score;
    }

    void addAnswer(Question question, String response) {
        answers.add(new QuizAnswer(this, question, response));
    }

    public Long getId() {
        return id;
    }

    public Quiz getQuiz() {
        return quiz;
    }

    public Student getStudent() {
        return student;
    }

    public int getAttemptNumber() {
        return attemptNumber;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public BigDecimal getScore() {
        return score;
    }

    public BigDecimal getMaximumScore() {
        return maximumScore;
    }

    public QuizResultStatus getResultStatus() {
        return resultStatus;
    }

    public void changeResultStatus(QuizResultStatus status) {
        resultStatus = status;
    }

    public boolean isSubmitted() {
        return submittedAt != null;
    }

    public List<QuizAnswer> getAnswers() {
        return Collections.unmodifiableList(answers);
    }
}
