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
    private Integer ntaLevel;
    private Integer yearOfStudy;
    private String phone;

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
            Integer ntaLevel,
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

    @Override
    public String role() {
        return "STUDENT";
    }

    @Override
    public List<String> menu() {
        return List.of("My courses", "Quizzes", "Grades");
    }
}
