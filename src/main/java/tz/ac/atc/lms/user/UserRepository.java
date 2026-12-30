package tz.ac.atc.lms.user;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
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
}
