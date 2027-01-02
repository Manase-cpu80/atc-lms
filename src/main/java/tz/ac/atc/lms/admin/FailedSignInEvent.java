package tz.ac.atc.lms.admin;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "failed_sign_in_events")
public class FailedSignInEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String attemptedEmail;
    private String remoteAddress;
    private Instant occurredAt;

    protected FailedSignInEvent() {}

    public FailedSignInEvent(String attemptedEmail, String remoteAddress, Instant occurredAt) {
        this.attemptedEmail = attemptedEmail;
        this.remoteAddress = remoteAddress;
        this.occurredAt = occurredAt;
    }

    public String getAttemptedEmail() {
        return attemptedEmail;
    }

    public String getRemoteAddress() {
        return remoteAddress;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
