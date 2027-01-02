package tz.ac.atc.lms.admin;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "system_branding_logos")
public class SystemBrandingLogo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "image_data", nullable = false, columnDefinition = "bytea")
    private byte[] imageData;

    @Column(name = "content_type", nullable = false, length = 32)
    private String contentType;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected SystemBrandingLogo() {}

    public SystemBrandingLogo(byte[] imageData, String contentType) {
        this.imageData = imageData.clone();
        this.contentType = contentType;
        this.active = true;
        this.createdAt = Instant.now();
    }

    public byte[] getImageData() {
        return imageData.clone();
    }

    public String getContentType() {
        return contentType;
    }

    public long getStoredBytes() {
        return imageData.length;
    }
}
