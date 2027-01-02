package tz.ac.atc.lms.admin;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import tz.ac.atc.lms.user.Admin;

@Entity
@Table(name = "admin_mfa_recovery_codes")
public class AdminMfaRecoveryCode {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "admin_id", nullable = false)
    private Admin admin;

    private String codeHash;
    private Instant usedAt;

    protected AdminMfaRecoveryCode() {}

    public AdminMfaRecoveryCode(Admin admin, String codeHash) {
        this.admin = admin;
        this.codeHash = codeHash;
    }

    public String getCodeHash() {
        return codeHash;
    }

    public boolean isUsed() {
        return usedAt != null;
    }

    public void use(Instant at) {
        usedAt = at;
    }
}
