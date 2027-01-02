package tz.ac.atc.lms.admin;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminMfaRecoveryCodeRepository extends JpaRepository<AdminMfaRecoveryCode, Long> {
    List<AdminMfaRecoveryCode> findAllByAdminIdAndUsedAtIsNull(long adminId);

    void deleteAllByAdminId(long adminId);
}
