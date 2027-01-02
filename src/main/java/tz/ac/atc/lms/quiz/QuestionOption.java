package tz.ac.atc.lms.quiz;

import jakarta.persistence.*;

@Entity
@Table(
        name = "question_options",
        uniqueConstraints = @UniqueConstraint(columnNames = {"question_id", "position"}))
public class QuestionOption {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "option_text", nullable = false, length = 500)
    private String text;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private boolean correct;

    protected QuestionOption() {}

    QuestionOption(String text, int position, boolean correct, Question question) {
        this.text = text;
        this.position = position;
        this.correct = correct;
        this.question = question;
    }

    boolean isCorrect() {
        return correct;
    }

    public Long getId() {
        return id;
    }

    public String getText() {
        return text;
    }

    public int getPosition() {
        return position;
    }
}
