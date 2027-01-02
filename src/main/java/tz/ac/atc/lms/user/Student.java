package tz.ac.atc.lms.user;

import jakarta.persistence.*;
import java.util.List;

@Entity
@DiscriminatorValue("STUDENT")
public class Student extends User {
    @Column(unique = true)
    private String registrationNumber;

    private String department;
    private String programme;
    private String ntaLevel;
    private Integer yearOfStudy;
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(name = "academic_status", length = 20)
    private StudentAcademicStatus academicStatus = StudentAcademicStatus.ACTIVE;

    protected Student() {}

    public Student(String name, String email, String passwordHash) {
        super(name, email, passwordHash);
    }

    public Student(
            String name,
            String email,
            String passwordHash,
            String registrationNumber,
            String department,
            String programme,
            String ntaLevel,
            Integer yearOfStudy,
            String phone) {
        super(name, email, passwordHash);
        this.registrationNumber = registrationNumber;
        this.department = department;
        this.programme = programme;
        this.ntaLevel = ntaLevel;
        this.yearOfStudy = yearOfStudy;
        this.phone = phone;
    }

    public String getNtaLevel() {
        return ntaLevel;
    }

    public String getProgramme() {
        return programme;
    }

    public String getDepartment() {
        return department;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public String getPhone() {
        return phone;
    }

    public void updateAdminProfile(String registrationNumber, String phone) {
        this.registrationNumber = registrationNumber;
        this.phone = phone;
    }

    public Integer getYearOfStudy() {
        return yearOfStudy;
    }

    public StudentAcademicStatus getAcademicStatus() {
        return academicStatus == null ? StudentAcademicStatus.ACTIVE : academicStatus;
    }

    public void promoteTo(String ntaLevel, int yearOfStudy) {
        this.ntaLevel = ntaLevel;
        this.yearOfStudy = yearOfStudy;
        this.academicStatus = StudentAcademicStatus.ACTIVE;
    }

    public void graduate() {
        this.academicStatus = StudentAcademicStatus.GRADUATED;
    }

    @Override
    public String role() {
        return "STUDENT";
    }

    @Override
    public List<String> menu() {
        return List.of("My courses");
    }
}
