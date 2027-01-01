package tz.ac.atc.lms.admin;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {
    List<Announcement> findAllByOrderByCreatedAtDesc();

    @Query(
            "select a from Announcement a join a.course c where c.instructor.id = :instructorId order by a.createdAt desc")
    List<Announcement> findForInstructor(@Param("instructorId") long instructorId);

    List<Announcement> findAllByCourseIsNullOrderByCreatedAtDesc();
}
