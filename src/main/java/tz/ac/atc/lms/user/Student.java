package tz.ac.atc.lms.user;

import jakarta.persistence.*;
import java.util.List;

@Entity
@DiscriminatorValue("STUDENT")
public class Student extends User {
    protected Student() {}

    public Student(String name, String email, String passwordHash) {
        super(name, email, passwordHash);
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
