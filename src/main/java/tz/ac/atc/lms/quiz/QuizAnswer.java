package tz.ac.atc.lms.quiz;

import jakarta.persistence.*;

@Entity
@Table(
        name = "quiz_answers",
        uniqueConstraints = @UniqueConstraint(columnNames = {"attempt_id", "question_id"}))
public class QuizAnswer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attempt_id", nullable = false)
    private QuizAttempt attempt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "response_text", nullable = false, length = 2000)
    private String responseText;

    protected QuizAnswer() {}

    QuizAnswer(QuizAttempt attempt, Question question, String responseText) {
        this.attempt = attempt;
        this.question = question;
        this.responseText = responseText;
    }

    public Question getQuestion() {
        return question;
    }
}
