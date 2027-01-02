package tz.ac.atc.lms.quiz;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

@Entity
@DiscriminatorValue("SHORT_ANSWER")
public class ShortAnswerQuestion extends Question {
    protected ShortAnswerQuestion() {}

    ShortAnswerQuestion(String prompt, int position, BigDecimal points, String expectedAnswer) {
        super(prompt, position, points, expectedAnswer);
    }

    @Override
    public QuestionType type() {
        return QuestionType.SHORT_ANSWER;
    }

    @Override
    public BigDecimal score(List<String> responses) {
        return fullCredit(responses);
    }

    @Override
    protected boolean correct(List<String> responses) {
        return responses.size() == 1
                && responses
                        .getFirst()
                        .strip()
                        .toLowerCase(Locale.ROOT)
                        .equals(getExpectedAnswer().strip().toLowerCase(Locale.ROOT));
    }
}
