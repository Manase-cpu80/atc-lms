package tz.ac.atc.lms.quiz;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Entity
@DiscriminatorValue("TRUE_FALSE")
public class TrueFalseQuestion extends Question {
    protected TrueFalseQuestion() {}

    TrueFalseQuestion(String prompt, int position, BigDecimal points) {
        super(prompt, position, points, null);
    }

    @Override
    public QuestionType type() {
        return QuestionType.TRUE_FALSE;
    }

    @Override
    public BigDecimal score(List<String> responses) {
        return fullCredit(responses);
    }

    @Override
    protected boolean correct(List<String> responses) {
        return responses.size() == 1
                && getOptions().stream()
                        .filter(QuestionOption::isCorrect)
                        .map(option -> option.getId().toString())
                        .collect(Collectors.toSet())
                        .equals(Set.copyOf(responses));
    }
}
