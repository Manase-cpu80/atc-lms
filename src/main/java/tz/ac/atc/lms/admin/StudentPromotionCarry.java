package tz.ac.atc.lms.admin;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import tz.ac.atc.lms.course.Course;

@Entity
@Table(
        name = "student_promotion_carries",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_promotion_carried_course",
                        columnNames = {"promotion_id", "course_id"}))
public class StudentPromotionCarry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "promotion_id", nullable = false)
    private StudentPromotionRecord promotion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    protected StudentPromotionCarry() {}

    public StudentPromotionCarry(StudentPromotionRecord promotion, Course course) {
        this.promotion = promotion;
        this.course = course;
    }

    public Course getCourse() {
        return course;
    }
}
