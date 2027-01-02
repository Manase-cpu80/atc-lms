package tz.ac.atc.lms.user;

import jakarta.persistence.*;
import java.util.List;

@Entity
@Table(name = "users")
@DiscriminatorColumn(name = "role")
public abstract class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    private Boolean enabled = true;

    protected User() {}

    protected User(String name, String email, String passwordHash) {
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    public abstract String role();

    public abstract List<String> menu();

    public String dashboardPath() {
        return "/" + role().toLowerCase(java.util.Locale.ROOT);
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean isEnabled() {
        return enabled == null || enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public void updateName(String name) {
        this.name = name;
    }

    public void replacePasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }
}
