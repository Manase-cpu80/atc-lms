package tz.ac.atc.lms.course;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tz.ac.atc.lms.user.Instructor;

public interface CourseRepository extends JpaRepository<Course, Long> {
    @org.springframework.data.jpa.repository.Query(
            "select c from Course c where (c.archived = false or c.archived is null) and c.programme in (select r.name from AcademicReference r where r.kind = tz.ac.atc.lms.admin.AcademicReferenceKind.PROGRAMME and r.parentName = :department and r.archived = false) order by c.programme, c.ntaLevel, c.semester, c.title")
    java.util.List<Course> findAllByProgrammeDepartment(
            @org.springframework.data.repository.query.Param("department") String department);

    Optional<Course> findFirstByTitleOrderByIdAsc(String title);

    Optional<Course> findByProgrammeAndNtaLevelAndSemesterAndTitle(
            String programme, Integer ntaLevel, Integer semester, String title);

    List<Course> findByPublishedTrue();

    List<Course> findAllByOrderByProgrammeAscNtaLevelAscSemesterAscTitleAsc();

    @Query(
            "select c from Course c where c.programme = :programme and c.ntaLevel = :ntaLevel "
                    + "and (c.archived = false or c.archived is null) order by c.semester, c.title")
    List<Course> findActiveCoursesForProgrammeAndLevel(
            @Param("programme") String programme, @Param("ntaLevel") Integer ntaLevel);

    List<Course> findAllByInstructorOrderByProgrammeAscNtaLevelAscSemesterAscTitleAsc(
            Instructor instructor);

    List<Course> findByProgrammeAndNtaLevelAndSemesterInOrderBySemesterAscTitleAsc(
            String programme, Integer ntaLevel, List<Integer> semesters);

    @Query(
            "select c from Course c where c.programme = :programme and c.ntaLevel = :ntaLevel "
                    + "and c.semester in :semesters and (c.archived = false or c.archived is null) "
                    + "order by c.semester, c.title")
    List<Course> findActiveCurriculumCourses(
            @Param("programme") String programme,
            @Param("ntaLevel") Integer ntaLevel,
            @Param("semesters") List<Integer> semesters);

    long countByInstructorIsNull();

    @Query(
            "select distinct c.programme from Course c where c.programme is not null order by c.programme")
    List<String> findDistinctProgrammes();

    @Query(
            "select distinct c.ntaLevel from Course c where c.ntaLevel is not null order by c.ntaLevel")
    List<Integer> findDistinctNtaLevels();

    @Query(
            "select distinct c.semester from Course c where c.semester is not null order by c.semester")
    List<Integer> findDistinctSemesters();

    @Query(
            "select count(c) from Course c where (c.archived = false or c.archived is null) and exists (select l.id from Lesson l "
                    + "where l.module.course = c and (l.published = true or l.published is null))")
    long countWithPublishedLessons();

    @Query(
            "select count(c) from Course c where (c.archived = false or c.archived is null) and not exists (select l.id from Lesson l "
                    + "where l.module.course = c and (l.published = true or l.published is null))")
    long countWithoutPublishedLessons();

    @Query(
            value =
                    "select c from Course c where "
                            + "(:search is null or lower(c.title) like lower(concat('%', :search, '%')) "
                            + "or lower(coalesce(c.programme, '')) like lower(concat('%', :search, '%')) "
                            + "or lower(coalesce(c.moduleCode, '')) like lower(concat('%', :search, '%'))) "
                            + "and (:programme is null or c.programme = :programme) "
                            + "and (:ntaLevel is null or c.ntaLevel = :ntaLevel) "
                            + "and (:yearOfStudy is null "
                            + "or (:yearOfStudy = 1 and (c.ntaLevel = 4 or (c.ntaLevel = 7 and c.semester in (1, 2)))) "
                            + "or (:yearOfStudy = 2 and (c.ntaLevel = 5 or (c.ntaLevel = 7 and c.semester in (3, 4)))) "
                            + "or (:yearOfStudy = 3 and c.ntaLevel in (6, 8))) "
                            + "and (:semester is null or c.semester = :semester) "
                            + "and (:assignment is null or (:assignment = 'ASSIGNED' and c.instructor is not null) "
                            + "or (:assignment = 'UNASSIGNED' and c.instructor is null))",
            countQuery =
                    "select count(c) from Course c where "
                            + "(:search is null or lower(c.title) like lower(concat('%', :search, '%')) "
                            + "or lower(coalesce(c.programme, '')) like lower(concat('%', :search, '%')) "
                            + "or lower(coalesce(c.moduleCode, '')) like lower(concat('%', :search, '%'))) "
                            + "and (:programme is null or c.programme = :programme) "
                            + "and (:ntaLevel is null or c.ntaLevel = :ntaLevel) "
                            + "and (:yearOfStudy is null "
                            + "or (:yearOfStudy = 1 and (c.ntaLevel = 4 or (c.ntaLevel = 7 and c.semester in (1, 2)))) "
                            + "or (:yearOfStudy = 2 and (c.ntaLevel = 5 or (c.ntaLevel = 7 and c.semester in (3, 4)))) "
                            + "or (:yearOfStudy = 3 and c.ntaLevel in (6, 8))) "
                            + "and (:semester is null or c.semester = :semester) "
                            + "and (:assignment is null or (:assignment = 'ASSIGNED' and c.instructor is not null) "
                            + "or (:assignment = 'UNASSIGNED' and c.instructor is null))")
    Page<Course> searchAdminModules(
            @Param("search") String search,
            @Param("programme") String programme,
            @Param("ntaLevel") Integer ntaLevel,
            @Param("yearOfStudy") Integer yearOfStudy,
            @Param("semester") Integer semester,
            @Param("assignment") String assignment,
            Pageable pageable);
}
