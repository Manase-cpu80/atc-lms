package tz.ac.atc.lms.course;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseRepository extends JpaRepository<Course, Long> {
    Optional<Course> findByTitle(String title);

    boolean existsByTitle(String title);

    List<Course> findByPublishedTrue();
}
