package tz.ac.atc.lms.quiz;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Entity
@DiscriminatorValue("MULTIPLE_ANSWER")
public class MultipleAnswerQuestion extends Question {
    protected MultipleAnswerQuestion() {}

    MultipleAnswerQuestion(String prompt, int position, BigDecimal points) {
        super(prompt, position, points, null);
    }

    @Override
    public QuestionType type() {
        return QuestionType.MULTIPLE_ANSWER;
    }

    @Override
    public BigDecimal score(List<String> responses) {
        return fullCredit(responses);
    }

    @Override
    protected boolean correct(List<String> responses) {
        return !correctOptions().isEmpty() && selectedOptions(responses).equals(correctOptions());
    }

    private Set<String> selectedOptions(List<String> responses) {
        return responses.stream().collect(Collectors.toSet());
    }

    private Set<String> correctOptions() {
        return getOptions().stream()
                .filter(QuestionOption::isCorrect)
                .map(option -> option.getId().toString())
                .collect(Collectors.toSet());
    }
}
