package tz.ac.atc.lms.admin;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentPromotionRepository extends JpaRepository<StudentPromotionRecord, Long> {
    List<StudentPromotionRecord> findAllByOrderByCreatedAtDesc();

    boolean existsByStudentIdAndAcademicYear(Long studentId, String academicYear);
}
