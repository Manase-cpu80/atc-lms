package tz.ac.atc.lms.quiz;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, Long> {
    long countByQuizIdAndStudentId(long quizId, long studentId);

    long countByQuizIdAndSubmittedAtIsNotNull(long quizId);

    List<QuizAttempt> findAllByStudentIdOrderByStartedAtDesc(long studentId);

    List<QuizAttempt> findAllByQuizIdAndStudentIdOrderByAttemptNumberDesc(
            long quizId, long studentId);

    Page<QuizAttempt> findAllByQuizCourseInstructorIdAndSubmittedAtIsNotNullOrderBySubmittedAtDesc(
            long instructorId, Pageable pageable);

    Page<QuizAttempt> findAllBySubmittedAtIsNotNullOrderBySubmittedAtDesc(Pageable pageable);

    Page<QuizAttempt> findAllBySubmittedAtIsNotNullOrderByResultStatusAscSubmittedAtDesc(
            Pageable pageable);

    long countBySubmittedAtIsNotNull();
}
