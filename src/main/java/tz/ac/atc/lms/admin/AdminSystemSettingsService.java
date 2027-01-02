package tz.ac.atc.lms.admin;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.List;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tz.ac.atc.lms.course.LessonRepository;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserRepository;

@Service
public class AdminSystemSettingsService {
    public static final long MAX_UPLOAD_BYTES = 5L * 1024 * 1024;
    public static final long MAX_LOGO_BYTES = 1024L * 1024;
    private final SystemSettingRepository settings;
    private final AcademicReferenceRepository references;
    private final UserRepository users;
    private final LessonRepository lessons;
    private final SystemBrandingLogoRepository logos;

    public AdminSystemSettingsService(
            SystemSettingRepository settings,
            AcademicReferenceRepository references,
            UserRepository users,
            LessonRepository lessons,
            SystemBrandingLogoRepository logos) {
        this.settings = settings;
        this.references = references;
        this.users = users;
        this.lessons = lessons;
        this.logos = logos;
    }

    @Transactional(readOnly = true)
    public SettingsView current() {
        return new SettingsView(
                value("college_name", "ATC Learning"),
                value("logo_path", "/images/atc-logo.png"),
                value("current_semester", ""),
                uploadLimitBytes(),
                lessons.pdfStorageBytes() + logos.totalStoredBytes(),
                logos.findFirstByActiveTrueOrderByCreatedAtDescIdDesc().isPresent(),
                activeSemesters());
    }

    @Transactional(readOnly = true)
    public long uploadLimitBytes() {
        return Long.parseLong(value("upload_limit_bytes", Long.toString(MAX_UPLOAD_BYTES)));
    }

    @Transactional(readOnly = true)
    public Branding branding() {
        return new Branding(
                value("college_name", "ATC Learning"),
                logos.findFirstByActiveTrueOrderByCreatedAtDescIdDesc().isPresent()
                        ? "/branding/logo"
                        : value("logo_path", "/images/atc-logo.png"));
    }

    @Transactional(readOnly = true)
    public LogoAsset activeLogo() {
        return logos.findFirstByActiveTrueOrderByCreatedAtDescIdDesc()
                .map(logo -> new LogoAsset(logo.getImageData(), logo.getContentType()))
                .orElse(null);
    }

    @Transactional
    public void update(
            long actorId,
            String collegeName,
            String semester,
            int uploadLimitMb,
            MultipartFile logoFile,
            boolean resetLogo) {
        requireAdmin(actorId);
        String cleanName = required(collegeName, "College name");
        if (cleanName.length() > 100)
            throw new IllegalArgumentException("College name is too long");
        LogoUpload cleanLogo =
                logoFile == null || logoFile.isEmpty() ? null : inspectLogo(logoFile);
        if (cleanLogo != null && resetLogo)
            throw new IllegalArgumentException(
                    "Upload a logo or reset to the installed logo, not both");
        String cleanSemester = semester == null ? "" : semester.strip();
        if (!cleanSemester.isEmpty() && activeSemesters().stream().noneMatch(cleanSemester::equals))
            throw new IllegalArgumentException("Choose an active academic semester");
        if (uploadLimitMb < 1 || uploadLimitMb > 5)
            throw new IllegalArgumentException("Upload limit must be from 1 to 5 MB");
        save("college_name", cleanName);
        save("logo_path", "/images/atc-logo.png");
        save("current_semester", cleanSemester);
        save("upload_limit_bytes", Long.toString(uploadLimitMb * 1024L * 1024L));
        if (cleanLogo != null) {
            logos.deactivateCurrentLogos();
            logos.save(new SystemBrandingLogo(cleanLogo.data(), cleanLogo.contentType()));
        } else if (resetLogo) {
            logos.deactivateCurrentLogos();
        }
    }

    private List<String> activeSemesters() {
        return references
                .findAllByKindAndArchivedFalseOrderByNameAsc(AcademicReferenceKind.SEMESTER)
                .stream()
                .map(reference -> reference.getParentName() + " · Semester " + reference.getAward())
                .toList();
    }

    private String value(String key, String fallback) {
        return settings.findById(key).map(SystemSetting::getValue).orElse(fallback);
    }

    private void save(String key, String value) {
        settings.findById(key)
                .ifPresentOrElse(
                        setting -> setting.update(value),
                        () -> settings.save(new SystemSetting(key, value)));
    }

    private void requireAdmin(long actorId) {
        User actor = users.findById(actorId).orElseThrow();
        if (!(actor instanceof Admin admin) || !admin.isEnabled())
            throw new AccessDeniedException("Administrator access is required");
    }

    private static LogoUpload inspectLogo(MultipartFile file) {
        if (file.getSize() > MAX_LOGO_BYTES)
            throw new IllegalArgumentException("Logo must be 1 MB or smaller");
        try {
            byte[] data = file.getBytes();
            if (data.length == 0 || data.length > MAX_LOGO_BYTES)
                throw new IllegalArgumentException("Logo must be 1 MB or smaller");
            try (ImageInputStream input =
                    ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
                if (input == null)
                    throw new IllegalArgumentException("Upload a valid PNG or JPEG image");
                Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
                if (!readers.hasNext())
                    throw new IllegalArgumentException("Upload a valid PNG or JPEG image");
                ImageReader reader = readers.next();
                try {
                    reader.setInput(input, true, true);
                    String format = reader.getFormatName();
                    if (!"png".equalsIgnoreCase(format)
                            && !"jpeg".equalsIgnoreCase(format)
                            && !"jpg".equalsIgnoreCase(format))
                        throw new IllegalArgumentException("Upload a PNG or JPEG image");
                    int width = reader.getWidth(0);
                    int height = reader.getHeight(0);
                    if (width < 1 || height < 1 || width > 2048 || height > 2048)
                        throw new IllegalArgumentException(
                                "Logo dimensions must not exceed 2048 by 2048 pixels");
                    return new LogoUpload(
                            data, "png".equalsIgnoreCase(format) ? "image/png" : "image/jpeg");
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException exception) {
            throw new IllegalArgumentException("Could not read the logo image", exception);
        }
    }

    private record LogoUpload(byte[] data, String contentType) {}

    private static String required(String value, String label) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(label + " is required");
        return value.strip();
    }

    public record SettingsView(
            String collegeName,
            String logoPath,
            String currentSemester,
            long uploadLimitBytes,
            long storageBytes,
            boolean customLogo,
            List<String> activeSemesters) {}

    public record Branding(String collegeName, String logoPath) {}

    public record LogoAsset(byte[] data, String contentType) {}
}
