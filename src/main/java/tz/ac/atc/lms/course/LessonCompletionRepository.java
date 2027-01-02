package tz.ac.atc.lms.course;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LessonCompletionRepository extends JpaRepository<LessonCompletion, Long> {
    long count();

    Optional<LessonCompletion> findByStudentIdAndLessonId(Long studentId, Long lessonId);

    List<LessonCompletion> findAllByStudentId(Long studentId);
}
