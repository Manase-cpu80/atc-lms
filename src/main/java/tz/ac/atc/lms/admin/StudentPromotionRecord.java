package tz.ac.atc.lms.admin;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Student;

@Entity
@Table(
        name = "student_promotion_history",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_student_promotion_year",
                        columnNames = {"student_id", "academic_year"}))
public class StudentPromotionRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Column(name = "academic_year", nullable = false, length = 20)
    private String academicYear;

    @Column(name = "from_nta_level", length = 20)
    private String fromNtaLevel;

    @Column(name = "from_year_of_study")
    private Integer fromYearOfStudy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StudentPromotionDecision decision;

    @Column(name = "to_nta_level", length = 20)
    private String toNtaLevel;

    @Column(name = "to_year_of_study")
    private Integer toYearOfStudy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_id", nullable = false)
    private Admin createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected StudentPromotionRecord() {}

    public StudentPromotionRecord(
            Student student,
            String academicYear,
            StudentPromotionDecision decision,
            String toNtaLevel,
            Integer toYearOfStudy,
            Admin createdBy,
            Instant createdAt) {
        this.student = student;
        this.academicYear = academicYear;
        this.fromNtaLevel = student.getNtaLevel();
        this.fromYearOfStudy = student.getYearOfStudy();
        this.decision = decision;
        this.toNtaLevel = toNtaLevel;
        this.toYearOfStudy = toYearOfStudy;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Student getStudent() {
        return student;
    }

    public StudentPromotionDecision getDecision() {
        return decision;
    }

    public String getFromNtaLevel() {
        return fromNtaLevel;
    }

    public Integer getFromYearOfStudy() {
        return fromYearOfStudy;
    }

    public String getToNtaLevel() {
        return toNtaLevel;
    }

    public Integer getToYearOfStudy() {
        return toYearOfStudy;
    }

    public String getAcademicYear() {
        return academicYear;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
