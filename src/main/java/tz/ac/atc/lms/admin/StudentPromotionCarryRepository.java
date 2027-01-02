package tz.ac.atc.lms.admin;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentPromotionCarryRepository
        extends JpaRepository<StudentPromotionCarry, Long> {
    java.util.List<StudentPromotionCarry> findAllByPromotionIdOrderByCourseTitleAsc(
            Long promotionId);
}
