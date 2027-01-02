package tz.ac.atc.lms.user;

import jakarta.persistence.*;
import java.util.List;

@Entity
@DiscriminatorValue("ADMIN")
public class Admin extends User {
    @Column(name = "admin_mfa_secret", length = 512)
    private String mfaSecret;

    protected Admin() {}

    public Admin(String name, String email, String passwordHash) {
        super(name, email, passwordHash);
    }

    public String getMfaSecret() {
        return mfaSecret;
    }

    public void setMfaSecret(String mfaSecret) {
        this.mfaSecret = mfaSecret;
    }

    @Override
    public String role() {
        return "ADMIN";
    }

    @Override
    public List<String> menu() {
        return List.of("Users", "Assign modules");
    }
}
