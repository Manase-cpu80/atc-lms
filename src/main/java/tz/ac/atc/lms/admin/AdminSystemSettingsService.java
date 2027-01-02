package tz.ac.atc.lms.admin;

import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.course.LessonRepository;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserRepository;

@Service
public class AdminSystemSettingsService {
    public static final long MAX_UPLOAD_BYTES = 5L * 1024 * 1024;
    private final SystemSettingRepository settings;
    private final AcademicReferenceRepository references;
    private final UserRepository users;
    private final LessonRepository lessons;

    public AdminSystemSettingsService(
            SystemSettingRepository settings,
            AcademicReferenceRepository references,
            UserRepository users,
            LessonRepository lessons) {
        this.settings = settings;
        this.references = references;
        this.users = users;
        this.lessons = lessons;
    }

    @Transactional(readOnly = true)
    public SettingsView current() {
        return new SettingsView(
                value("college_name", "ATC Learning"),
                value("logo_path", "/images/atc-logo.png"),
                value("current_semester", ""),
                uploadLimitBytes(),
                lessons.pdfStorageBytes(),
                activeSemesters());
    }

    @Transactional(readOnly = true)
    public long uploadLimitBytes() {
        return Long.parseLong(value("upload_limit_bytes", Long.toString(MAX_UPLOAD_BYTES)));
    }

    @Transactional(readOnly = true)
    public Branding branding() {
        return new Branding(
                value("college_name", "ATC Learning"), value("logo_path", "/images/atc-logo.png"));
    }

    @Transactional
    public void update(
            long actorId, String collegeName, String logoPath, String semester, int uploadLimitMb) {
        requireAdmin(actorId);
        String cleanName = required(collegeName, "College name");
        if (cleanName.length() > 100)
            throw new IllegalArgumentException("College name is too long");
        String cleanLogo = required(logoPath, "Logo path");
        if (!cleanLogo.matches("/images/[A-Za-z0-9._-]+\\.(png|jpg|jpeg|svg)")
                || cleanLogo.contains(".."))
            throw new IllegalArgumentException("Choose a logo path under /images");
        if (!"/images/atc-logo.png".equals(cleanLogo))
            throw new IllegalArgumentException("Only the installed college logo is available");
        String cleanSemester = semester == null ? "" : semester.strip();
        if (!cleanSemester.isEmpty() && activeSemesters().stream().noneMatch(cleanSemester::equals))
            throw new IllegalArgumentException("Choose an active academic semester");
        if (uploadLimitMb < 1 || uploadLimitMb > 5)
            throw new IllegalArgumentException("Upload limit must be from 1 to 5 MB");
        save("college_name", cleanName);
        save("logo_path", cleanLogo);
        save("current_semester", cleanSemester);
        save("upload_limit_bytes", Long.toString(uploadLimitMb * 1024L * 1024L));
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
            List<String> activeSemesters) {}

    public record Branding(String collegeName, String logoPath) {}
}
