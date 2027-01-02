package tz.ac.atc.lms.course;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tz.ac.atc.lms.admin.AdminSystemSettingsService;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Instructor;

/** Manages courses, modules, lessons, and publishing with instructor ownership enforcement. */
@Service
public class CourseService {
    public static final long MAX_PDF_SIZE = 5L * 1024 * 1024;

    private final CourseRepository courses;
    private final AdminSystemSettingsService systemSettings;

    public CourseService(CourseRepository courses, AdminSystemSettingsService systemSettings) {
        this.courses = courses;
        this.systemSettings = systemSettings;
    }

    /** Creates a new unpublished course owned by the given instructor. */
    @Transactional
    public Course createCourse(Instructor instructor, String title, String description) {
        return courses.save(new Course(title, description, instructor));
    }

    @Transactional(readOnly = true)
    public List<Course> assignedModules(Instructor instructor) {
        if (instructor == null)
            throw new AccessDeniedException("An instructor account is required");
        return courses
                .findAllByInstructorOrderByProgrammeAscNtaLevelAscSemesterAscTitleAsc(instructor)
                .stream()
                .filter(course -> !course.isArchived())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Course> allModules() {
        List<Course> assigned =
                courses.findAllByOrderByProgrammeAscNtaLevelAscSemesterAscTitleAsc();
        assigned.stream()
                .map(Course::getInstructor)
                .filter(java.util.Objects::nonNull)
                .forEach(Instructor::getName);
        return assigned;
    }

    @Transactional(readOnly = true)
    public Course adminCourse(Admin actor, long courseId) {
        requireAdmin(actor);
        return courses.findById(courseId).orElseThrow(CourseService::courseNotFound);
    }

    @Transactional(readOnly = true)
    public Page<Course> searchAdminModules(
            String search,
            String programme,
            Integer ntaLevel,
            Integer yearOfStudy,
            Integer semester,
            String assignment,
            Pageable pageable) {
        Page<Course> results =
                courses.searchAdminModules(
                        search, programme, ntaLevel, yearOfStudy, semester, assignment, pageable);
        results.getContent()
                .forEach(
                        course -> {
                            if (course.getInstructor() != null) course.getInstructor().getName();
                            course.getModules()
                                    .forEach(
                                            section ->
                                                    section.getLessons().forEach(Lesson::getTitle));
                        });
        return results;
    }

    @Transactional(readOnly = true)
    public List<String> availableProgrammes() {
        return courses.findDistinctProgrammes();
    }

    @Transactional(readOnly = true)
    public List<Integer> availableNtaLevels() {
        return courses.findDistinctNtaLevels();
    }

    @Transactional(readOnly = true)
    public List<Integer> availableSemesters() {
        return courses.findDistinctSemesters();
    }

    @Transactional
    public void assignModule(Admin actor, long courseId, Instructor instructor) {
        Course course = courses.findById(courseId).orElseThrow(CourseService::courseNotFound);
        course.assignTo(actor, instructor);
    }

    @Transactional
    public void unassignModule(Admin actor, long courseId) {
        Course course = courses.findById(courseId).orElseThrow(CourseService::courseNotFound);
        course.unassignFrom(actor);
    }

    @Transactional
    public Course createCurriculumModule(
            Admin actor,
            String title,
            String description,
            String programme,
            Integer ntaLevel,
            Integer semester,
            String academicYear,
            String moduleCode,
            Integer credits,
            Integer prospectusPage) {
        requireAdmin(actor);
        validateCurriculum(title, description, programme, ntaLevel, semester, academicYear);
        Course course =
                new Course(
                        title.strip(),
                        description.strip(),
                        null,
                        programme.strip(),
                        ntaLevel,
                        semester,
                        blankToNull(moduleCode),
                        credits,
                        prospectusPage);
        course.updateCurriculum(
                title.strip(),
                description.strip(),
                programme.strip(),
                ntaLevel,
                semester,
                blankToNull(academicYear),
                blankToNull(moduleCode),
                credits,
                prospectusPage);
        return courses.save(course);
    }

    @Transactional
    public void updateCurriculumModule(
            Admin actor,
            long courseId,
            String title,
            String description,
            String programme,
            Integer ntaLevel,
            Integer semester,
            String academicYear,
            String moduleCode,
            Integer credits,
            Integer prospectusPage) {
        requireAdmin(actor);
        Course course = courses.findById(courseId).orElseThrow(CourseService::courseNotFound);
        validateCurriculum(title, description, programme, ntaLevel, semester, academicYear);
        course.updateCurriculum(
                title.strip(),
                description.strip(),
                programme.strip(),
                ntaLevel,
                semester,
                blankToNull(academicYear),
                blankToNull(moduleCode),
                credits,
                prospectusPage);
    }

    @Transactional
    public void setCourseArchived(Admin actor, long courseId, boolean archived) {
        requireAdmin(actor);
        Course course = courses.findById(courseId).orElseThrow(CourseService::courseNotFound);
        if (archived) course.archive();
        else course.restore();
    }

    @Transactional(readOnly = true)
    public Course requireOwnedCourse(long courseId, Instructor actor) {
        Course course =
                requireOwnedCourse(
                        courses.findById(courseId).orElseThrow(CourseService::courseNotFound),
                        actor);
        course.getModules().forEach(section -> section.getLessons().size());
        return course;
    }

    /** Creates a curriculum course once for its programme, level, semester, and name. */
    @Transactional
    public boolean createCurriculumCourse(
            Instructor instructor,
            String programme,
            Integer ntaLevel,
            Integer semester,
            String name,
            String moduleCode,
            Integer credits,
            Integer prospectusPage) {
        if (courses.findByProgrammeAndNtaLevelAndSemesterAndTitle(
                        programme, ntaLevel, semester, name)
                .isPresent()) return false;
        courses.save(
                new Course(
                        name,
                        "ATC Prospectus 2025/26",
                        instructor,
                        programme,
                        ntaLevel,
                        semester,
                        moduleCode,
                        credits,
                        prospectusPage));
        return true;
    }

    @Transactional(readOnly = true)
    public Optional<Course> findCurriculumCourse(
            String programme, Integer ntaLevel, Integer semester, String name) {
        return courses.findByProgrammeAndNtaLevelAndSemesterAndTitle(
                programme, ntaLevel, semester, name);
    }

    @Transactional(readOnly = true)
    public Optional<String> curriculumCourseOwnerEmail(
            String programme, Integer ntaLevel, Integer semester, String name) {
        return findCurriculumCourse(programme, ntaLevel, semester, name)
                .map(course -> course.getInstructor().getEmail());
    }

    /** Appends a module to an existing course owned by the actor. */
    @Transactional
    public CourseModule addModule(Long courseId, Instructor actor, String moduleTitle) {
        Course course = requireOwnedCourse(courseId, actor);
        CourseModule module = course.addModule(moduleTitle);
        courses.flush();
        return module;
    }

    @Transactional
    public CourseModule renameModule(Long courseId, Long moduleId, Instructor actor, String title) {
        Course course = requireOwnedCourse(courseId, actor);
        CourseModule module = findModule(course, moduleId);
        module.rename(requireText(title, "Section title"));
        return module;
    }

    @Transactional
    public void deleteModule(Long courseId, Long moduleId, Instructor actor) {
        Course course = requireOwnedCourse(courseId, actor);
        CourseModule module = findModule(course, moduleId);
        course.removeModule(module);
        courses.flush();
    }

    /** Appends a reading lesson (with empty video URL) to a module in an owned course. */
    @Transactional
    public Lesson addReadingLesson(
            Long courseId, Long moduleId, Instructor actor, String lessonTitle, String content) {
        Course course = requireOwnedCourse(courseId, actor);
        CourseModule module = findModule(course, moduleId);
        Lesson lesson =
                module.addReadingLesson(
                        requireText(lessonTitle, "Lesson title"),
                        requireText(content, "Lesson text"));
        courses.flush();
        return lesson;
    }

    /** Appends a video lesson (with empty reading content) to a module in an owned course. */
    @Transactional
    public Lesson addVideoLesson(
            Long courseId, Long moduleId, Instructor actor, String lessonTitle, String videoUrl) {
        Course course = requireOwnedCourse(courseId, actor);
        CourseModule module = findModule(course, moduleId);
        Lesson lesson =
                module.addVideoLesson(
                        requireText(lessonTitle, "Lesson title"), requireYoutubeUrl(videoUrl));
        courses.flush();
        return lesson;
    }

    @Transactional
    public Lesson addPdfLesson(
            Long courseId, Long moduleId, Instructor actor, String title, MultipartFile file) {
        Course course = requireOwnedCourse(courseId, actor);
        CourseModule module = findModule(course, moduleId);
        PdfUpload upload = requirePdf(file, systemSettings.uploadLimitBytes());
        Lesson lesson =
                module.addPdfLesson(
                        requireText(title, "Lesson title"), upload.name(), upload.data());
        courses.flush();
        return lesson;
    }

    /** Adds an unpublished imported note to the instructor's course, once by content. */
    @Transactional
    public ImportedPdf importDraftPdfNote(
            Long courseId, Instructor actor, String title, String fileName, byte[] data) {
        Course course = requireOwnedCourse(courseId, actor);
        if (data == null
                || data.length == 0
                || data.length > systemSettings.uploadLimitBytes()
                || !isPdf(data))
            throw new IllegalArgumentException(
                    "Imported PDF is invalid or exceeds the configured upload limit");
        for (CourseModule existingModule : course.getModules()) {
            for (Lesson existingLesson : existingModule.getLessons()) {
                if (existingLesson.getType() == LessonType.PDF_NOTE
                        && java.util.Arrays.equals(existingLesson.getPdfData(), data)) {
                    return new ImportedPdf(existingLesson, false);
                }
            }
        }
        CourseModule notesModule =
                course.getModules().stream()
                        .filter(module -> module.getTitle().equals("Imported course notes"))
                        .findFirst()
                        .orElseGet(() -> course.addModule("Imported course notes"));
        Lesson lesson =
                notesModule.addPdfLesson(
                        requireText(title, "Lesson title"),
                        requireText(fileName, "PDF file name"),
                        data);
        courses.flush();
        return new ImportedPdf(lesson, true);
    }

    @Transactional
    public Lesson editLesson(
            Long courseId,
            Long moduleId,
            Long lessonId,
            Instructor actor,
            LessonType type,
            String title,
            String content,
            String videoUrl,
            MultipartFile file) {
        Course course = requireOwnedCourse(courseId, actor);
        CourseModule module = findModule(course, moduleId);
        Lesson lesson = findLesson(module, lessonId);
        String body = null;
        String video = null;
        String fileName = null;
        byte[] pdf = null;
        switch (type) {
            case READING -> body = requireText(content, "Lesson text");
            case VIDEO -> video = requireYoutubeUrl(videoUrl);
            case PDF_NOTE -> {
                if (file != null && !file.isEmpty()) {
                    PdfUpload upload = requirePdf(file, systemSettings.uploadLimitBytes());
                    fileName = upload.name();
                    pdf = upload.data();
                } else if (lesson.getType() != LessonType.PDF_NOTE || lesson.getPdfData() == null) {
                    throw new IllegalArgumentException("Select a PDF note");
                }
            }
        }
        lesson.edit(type, requireText(title, "Lesson title"), body, video, fileName, pdf);
        return lesson;
    }

    @Transactional
    public void deleteLesson(Long courseId, Long moduleId, Long lessonId, Instructor actor) {
        Course course = requireOwnedCourse(courseId, actor);
        CourseModule module = findModule(course, moduleId);
        module.removeLesson(findLesson(module, lessonId));
        courses.flush();
    }

    @Transactional
    public void setLessonPublished(
            Long courseId, Long moduleId, Long lessonId, Instructor actor, boolean published) {
        Course course = requireOwnedCourse(courseId, actor);
        Lesson lesson = findLesson(findModule(course, moduleId), lessonId);
        if (published) lesson.publish();
        else lesson.unpublish();
    }

    @Transactional
    public void setModulePublished(Long courseId, Instructor actor, boolean published) {
        Course course = requireOwnedCourse(courseId, actor);
        if (published) course.publish();
        else course.unpublish();
    }

    /** Publishes an existing course owned by the actor. */
    @Transactional
    public Course publishCourse(Long courseId, Instructor actor) {
        Course course = requireOwnedCourse(courseId, actor);
        course.publish();
        return courses.save(course);
    }

    @Transactional
    public Course unpublishCourse(Long courseId, Instructor actor) {
        Course course = requireOwnedCourse(courseId, actor);
        course.unpublish();
        return courses.save(course);
    }

    @Transactional(readOnly = true)
    public Optional<Course> findByTitle(String title) {
        return courses.findFirstByTitleOrderByIdAsc(title);
    }

    @Transactional(readOnly = true)
    public List<Course> findPublished() {
        return courses.findByPublishedTrue();
    }

    private Course requireOwnedCourse(Long courseId, Instructor actor) {
        Course course = courses.findById(courseId).orElseThrow(CourseService::courseNotFound);
        return requireOwnedCourse(course, actor);
    }

    private static Course requireOwnedCourse(Course course, Instructor actor) {
        if (course.isArchived()
                || actor == null
                || actor.getId() == null
                || !course.getInstructor().getId().equals(actor.getId())) {
            throw new AccessDeniedException("Only the course owner can modify this course");
        }
        return course;
    }

    private static CourseModule findModule(Course course, Long moduleId) {
        return course.getModules().stream()
                .filter(m -> m.getId().equals(moduleId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Module not found: " + moduleId));
    }

    private static Lesson findLesson(CourseModule module, Long lessonId) {
        return module.getLessons().stream()
                .filter(lesson -> lesson.getId().equals(lessonId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Lesson not found: " + lessonId));
    }

    private static IllegalArgumentException courseNotFound() {
        return new IllegalArgumentException("Course not found");
    }

    private static void requireAdmin(Admin actor) {
        if (actor == null || !actor.isEnabled())
            throw new AccessDeniedException("Administrator access is required");
    }

    private static void validateCurriculum(
            String title,
            String description,
            String programme,
            Integer ntaLevel,
            Integer semester,
            String academicYear) {
        requireText(title, "Module title");
        requireText(description, "Module description");
        requireText(programme, "Programme");
        if (title.strip().length() > 255 || programme.strip().length() > 255)
            throw new IllegalArgumentException("Module title or programme is too long");
        if (description.strip().length() > 2000)
            throw new IllegalArgumentException("Module description is too long");
        if (ntaLevel == null || ntaLevel < 1 || ntaLevel > 8)
            throw new IllegalArgumentException("Choose a valid NTA level");
        if (semester == null || semester < 1 || semester > 4)
            throw new IllegalArgumentException("Choose a semester from 1 to 4");
        if (academicYear != null && academicYear.length() > 20)
            throw new IllegalArgumentException("Academic year is too long");
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(field + " is required");
        String text = value.strip();
        if ((field.equals("Lesson text") && text.length() > 4000)
                || ((field.equals("Lesson title") || field.equals("Section title"))
                        && text.length() > 255))
            throw new IllegalArgumentException(field + " is too long");
        return text;
    }

    private static String requireYoutubeUrl(String value) {
        try {
            URI uri = URI.create(requireText(value, "YouTube URL"));
            String host = uri.getHost();
            if ("https".equalsIgnoreCase(uri.getScheme())
                    && host != null
                    && (host.equalsIgnoreCase("youtube.com")
                            || host.equalsIgnoreCase("www.youtube.com")
                            || host.equalsIgnoreCase("m.youtube.com")
                            || host.equalsIgnoreCase("youtu.be"))
                    && uri.getRawUserInfo() == null) return uri.toString();
        } catch (IllegalArgumentException ignored) {
            throw new IllegalArgumentException("Enter a valid YouTube URL");
        }
        throw new IllegalArgumentException("Enter a valid YouTube URL");
    }

    private static PdfUpload requirePdf(MultipartFile file, long maxBytes) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Select a PDF note");
        if (file.getSize() > maxBytes)
            throw new IllegalArgumentException("PDF notes exceed the configured upload limit");
        try {
            byte[] bytes = file.getBytes();
            if (bytes.length > maxBytes)
                throw new IllegalArgumentException("PDF notes exceed the configured upload limit");
            if (!isPdf(bytes))
                throw new IllegalArgumentException("Uploaded file is not a valid PDF");
            String original = file.getOriginalFilename();
            String fileName =
                    original == null
                            ? "notes.pdf"
                            : java.nio.file.Path.of(original).getFileName().toString();
            if (fileName.length() > 255) fileName = fileName.substring(fileName.length() - 255);
            return new PdfUpload(fileName, bytes);
        } catch (java.io.IOException ex) {
            throw new IllegalArgumentException("Could not read uploaded PDF", ex);
        }
    }

    private static boolean isPdf(byte[] file) {
        if (file.length < 10) return false;
        int headerLimit = Math.min(file.length - 5, 1024);
        boolean hasHeader = false;
        for (int i = 0; i <= headerLimit; i++) {
            if (file[i] == '%'
                    && file[i + 1] == 'P'
                    && file[i + 2] == 'D'
                    && file[i + 3] == 'F'
                    && file[i + 4] == '-') {
                hasHeader = true;
                break;
            }
        }
        byte[] eof = "%%EOF".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        int start = Math.max(0, file.length - 1024);
        for (int i = start; i <= file.length - eof.length; i++) {
            boolean match = true;
            for (int j = 0; j < eof.length; j++) match &= file[i + j] == eof[j];
            if (match) return hasHeader;
        }
        return false;
    }

    private record PdfUpload(String name, byte[] data) {}

    public record ImportedPdf(Lesson lesson, boolean created) {}
}
