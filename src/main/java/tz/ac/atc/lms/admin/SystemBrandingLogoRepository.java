package tz.ac.atc.lms.admin;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SystemBrandingLogoRepository extends JpaRepository<SystemBrandingLogo, Long> {
    Optional<SystemBrandingLogo> findFirstByActiveTrueOrderByCreatedAtDescIdDesc();

    @Modifying
    @Query("update SystemBrandingLogo logo set logo.active = false where logo.active = true")
    int deactivateCurrentLogos();

    @Query(
            value = "select coalesce(sum(octet_length(image_data)), 0) from system_branding_logos",
            nativeQuery = true)
    long totalStoredBytes();
}
