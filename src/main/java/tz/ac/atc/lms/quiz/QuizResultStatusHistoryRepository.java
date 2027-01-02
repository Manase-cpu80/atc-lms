package tz.ac.atc.lms.quiz;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuizResultStatusHistoryRepository
        extends JpaRepository<QuizResultStatusHistory, Long> {
    List<QuizResultStatusHistory> findAllByAttemptIdOrderByChangedAtDesc(long attemptId);
}
