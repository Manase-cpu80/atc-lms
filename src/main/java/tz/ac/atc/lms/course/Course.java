package tz.ac.atc.lms.course;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Instructor;

@Entity
@Table(
        name = "courses",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_course_curriculum_identity",
                        columnNames = {"programme", "nta_level", "semester", "title"}))
public class Course {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(nullable = false)
    private boolean published;

    private Boolean archived = false;

    private String programme;
    private Integer ntaLevel;
    private Integer semester;

    @Column(name = "academic_year", length = 20)
    private String academicYear;

    private String moduleCode;
    private Integer credits;
    private Integer prospectusPage;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instructor_id")
    private Instructor instructor;

    @OneToMany(mappedBy = "course", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<CourseModule> modules = new ArrayList<>();

    protected Course() {}

    public Course(String title, String description, Instructor instructor) {
        this.title = title;
        this.description = description;
        this.instructor = instructor;
        this.published = false;
    }

    public Course(
            String title,
            String description,
            Instructor instructor,
            String programme,
            Integer ntaLevel,
            Integer semester,
            String moduleCode,
            Integer credits,
            Integer prospectusPage) {
        this(title, description, instructor);
        this.programme = programme;
        this.ntaLevel = ntaLevel;
        this.semester = semester;
        this.moduleCode = moduleCode;
        this.credits = credits;
        this.prospectusPage = prospectusPage;
    }

    public CourseModule addModule(String moduleTitle) {
        CourseModule module = new CourseModule(moduleTitle, modules.size() + 1, this);
        modules.add(module);
        return module;
    }

    public void removeModule(CourseModule module) {
        modules.remove(module);
    }

    public void publish() {
        this.published = true;
    }

    public void updateDescription(String description) {
        this.description = description;
    }

    public void unpublish() {
        this.published = false;
    }

    public void updateCurriculum(
            String title,
            String description,
            String programme,
            Integer ntaLevel,
            Integer semester,
            String academicYear,
            String moduleCode,
            Integer credits,
            Integer prospectusPage) {
        this.title = title;
        this.description = description;
        this.programme = programme;
        this.ntaLevel = ntaLevel;
        this.semester = semester;
        this.academicYear = academicYear;
        this.moduleCode = moduleCode;
        this.credits = credits;
        this.prospectusPage = prospectusPage;
    }

    public void archive() {
        archived = true;
    }

    public void restore() {
        archived = false;
    }

    public void assignTo(Admin actor, Instructor instructor) {
        if (actor == null)
            throw new org.springframework.security.access.AccessDeniedException(
                    "Administrator access is required");
        if (instructor == null || !instructor.isApproved())
            throw new IllegalArgumentException("Assign modules only to approved lecturers");
        this.instructor = instructor;
    }

    public void unassignFrom(Admin actor) {
        if (actor == null)
            throw new org.springframework.security.access.AccessDeniedException(
                    "Administrator access is required");
        this.instructor = null;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public boolean isPublished() {
        return published;
    }

    public Instructor getInstructor() {
        return instructor;
    }

    public String getProgramme() {
        return programme;
    }

    public Integer getNtaLevel() {
        return ntaLevel;
    }

    public Integer getSemester() {
        return semester;
    }

    public String getAcademicYear() {
        return academicYear;
    }

    public boolean isArchived() {
        return Boolean.TRUE.equals(archived);
    }

    public boolean hasContent() {
        return modules.stream().anyMatch(module -> !module.getLessons().isEmpty());
    }

    public String getModuleCode() {
        return moduleCode;
    }

    public Integer getCredits() {
        return credits;
    }

    public Integer getProspectusPage() {
        return prospectusPage;
    }

    public List<CourseModule> getModules() {
        return Collections.unmodifiableList(modules);
    }
}
