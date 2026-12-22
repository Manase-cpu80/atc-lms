package tz.ac.atc.lms.user;

import jakarta.persistence.*;
import java.util.List;

@Entity
@DiscriminatorValue("INSTRUCTOR")
public class Instructor extends User {
    protected Instructor() {}

    public Instructor(String name, String email, String passwordHash) {
        super(name, email, passwordHash);
    }

    @Override
    public String role() {
        return "INSTRUCTOR";
    }

    @Override
    public List<String> menu() {
        return List.of("My courses", "Question bank", "Results");
    }
}
