package tz.ac.atc.lms.user;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    @org.springframework.data.jpa.repository.Query(
            "select count(s) > 0 from Student s where s.registrationNumber = :number")
    boolean existsStudentNumber(
            @org.springframework.data.repository.query.Param("number") String number);

    @org.springframework.data.jpa.repository.Query(
            "select count(i) > 0 from Instructor i where i.staffNumber = :number")
    boolean existsInstructorNumber(
            @org.springframework.data.repository.query.Param("number") String number);

    java.util.List<Instructor> findAllByApprovedFalse();

    java.util.List<Instructor> findAllByApprovedTrueOrderByNameAsc();

    @org.springframework.data.jpa.repository.Query(
            "select i from Instructor i where i.id = :id and i.approved = true")
    java.util.Optional<Instructor> findApprovedInstructorById(
            @org.springframework.data.repository.query.Param("id") Long id);

    @Query("select count(s) from Student s")
    long countStudents();

    @Query("select count(i) from Instructor i where i.approved = true")
    long countApprovedLecturers();

    @Query("select count(i) from Instructor i where i.approved = false")
    long countPendingLecturers();

    @Query("select count(p) from PendingUser p")
    long countPendingUsers();

    @Query("select count(a) from Admin a where a.enabled = true or a.enabled is null")
    long countEnabledAdmins();

    @Query(
            "select count(s) > 0 from Student s where s.registrationNumber = :number and s.id <> :id")
    boolean existsStudentNumberForOtherUser(@Param("number") String number, @Param("id") Long id);

    @Query("select count(i) > 0 from Instructor i where i.staffNumber = :number and i.id <> :id")
    boolean existsInstructorNumberForOtherUser(
            @Param("number") String number, @Param("id") Long id);

    Page<Instructor> findAllByApprovedFalseOrderByIdDesc(Pageable pageable);

    Page<User> findAllByOrderByIdDesc(Pageable pageable);

    java.util.List<Student>
            findAllByProgrammeAndNtaLevelAndYearOfStudyAndAcademicStatusOrderByNameAsc(
                    String programme,
                    String ntaLevel,
                    Integer yearOfStudy,
                    StudentAcademicStatus status);

    @Query(
            "select s.programme as programme, count(s) as studentCount from Student s "
                    + "where s.programme is not null group by s.programme order by s.programme")
    java.util.List<ProgrammeCount> countStudentsPerProgramme();

    interface ProgrammeCount {
        String getProgramme();

        long getStudentCount();
    }
}
