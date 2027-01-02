package tz.ac.atc.lms.quiz;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuizRepository extends JpaRepository<Quiz, Long> {
    List<Quiz> findAllByCourseInstructorIdOrderByCreatedAtDesc(long instructorId);

    List<Quiz> findAllByPublishedTrueAndCourseIdInOrderByDueAtAsc(List<Long> courseIds);

    Optional<Quiz> findByIdAndPublishedTrue(long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from Quiz q where q.id = :id and q.published = true")
    Optional<Quiz> findPublishedForUpdate(@Param("id") long id);
}
