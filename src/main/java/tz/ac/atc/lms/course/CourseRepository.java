package tz.ac.atc.lms.course;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import tz.ac.atc.lms.user.Instructor;

public interface CourseRepository extends JpaRepository<Course, Long> {
    Optional<Course> findFirstByTitleOrderByIdAsc(String title);

    Optional<Course> findByProgrammeAndNtaLevelAndSemesterAndTitle(
            String programme, Integer ntaLevel, Integer semester, String title);

    List<Course> findByPublishedTrue();

    List<Course> findAllByOrderByProgrammeAscNtaLevelAscSemesterAscTitleAsc();

    List<Course> findAllByInstructorOrderByProgrammeAscNtaLevelAscSemesterAscTitleAsc(
            Instructor instructor);

    List<Course> findByProgrammeAndNtaLevelAndSemesterInOrderBySemesterAscTitleAsc(
            String programme, Integer ntaLevel, List<Integer> semesters);
}
