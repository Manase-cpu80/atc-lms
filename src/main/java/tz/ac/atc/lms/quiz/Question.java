package tz.ac.atc.lms.quiz;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "quiz_questions")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "question_type", length = 32)
public abstract class Question {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id", nullable = false)
    private Quiz quiz;

    @Column(nullable = false, length = 2000)
    private String prompt;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal points;

    @Column(name = "expected_answer", length = 2000)
    private String expectedAnswer;

    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<QuestionOption> options = new ArrayList<>();

    protected Question() {}

    protected Question(String prompt, int position, BigDecimal points, String expectedAnswer) {
        this.prompt = prompt;
        this.position = position;
        this.points = points;
        this.expectedAnswer = expectedAnswer;
    }

    void attachTo(Quiz quiz) {
        this.quiz = quiz;
    }

    QuestionOption addOption(String text, boolean correct) {
        QuestionOption option = new QuestionOption(text, options.size() + 1, correct, this);
        options.add(option);
        return option;
    }

    public abstract QuestionType type();

    public abstract BigDecimal score(List<String> responses);

    protected BigDecimal fullCredit(List<String> responses) {
        return correct(responses) ? points : BigDecimal.ZERO;
    }

    protected abstract boolean correct(List<String> responses);

    protected String getExpectedAnswer() {
        return expectedAnswer;
    }

    public Long getId() {
        return id;
    }

    public String getPrompt() {
        return prompt;
    }

    public int getPosition() {
        return position;
    }

    public BigDecimal getPoints() {
        return points;
    }

    public List<QuestionOption> getOptions() {
        return Collections.unmodifiableList(options);
    }
}
