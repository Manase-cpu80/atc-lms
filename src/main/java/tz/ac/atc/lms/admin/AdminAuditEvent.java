package tz.ac.atc.lms.admin;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(
        name = "admin_audit_events",
        indexes = @Index(name = "idx_admin_audit_created_at", columnList = "occurred_at"))
public class AdminAuditEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String actorEmail;

    @Column(nullable = false, length = 500)
    private String action;

    @Column(nullable = false)
    private Instant occurredAt;

    protected AdminAuditEvent() {}

    public AdminAuditEvent(String actorEmail, String action, Instant occurredAt) {
        this.actorEmail = actorEmail;
        this.action = action;
        this.occurredAt = occurredAt;
    }

    public Long getId() {
        return id;
    }

    public String getActorEmail() {
        return actorEmail;
    }

    public String getAction() {
        return action;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
