package tz.ac.atc.lms.course;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import tz.ac.atc.lms.config.IctCurriculumCatalog;
import tz.ac.atc.lms.config.IctCurriculumCatalog.Module;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.UserService;

/** Imports explicitly listed, screened ICT course-note PDFs as unpublished lessons. */
@Service
public class CourseNotesImportService {
    private static final String PROGRAMME = "Bachelor of Computer Science";
    private static final String DEPARTMENT = "Information and Communication Technology";
    private static final String SECTION = "Imported course notes";
    private static final long MAX_TOTAL_BYTES = 200L * 1024 * 1024;
    private static final List<String> DEMO_NAMES =
            List.of(
                    "Dr. Neema Kileo",
                    "Mr. Baraka Mollel",
                    "Ms. Rehema Swai",
                    "Dr. Elias Mrema",
                    "Ms. Zawadi Laizer",
                    "Mr. Daudi Sanga",
                    "Dr. Amani Kweka",
                    "Ms. Upendo Massawe",
                    "Mr. Juma Rashidi",
                    "Dr. Grace Temba");

    private final IctCurriculumCatalog catalogue;
    private final CourseNotePdfInspector inspector;
    private final CourseService courses;
    private final UserService users;

    public CourseNotesImportService(
            IctCurriculumCatalog catalogue,
            CourseNotePdfInspector inspector,
            CourseService courses,
            UserService users) {
        this.catalogue = catalogue;
        this.inspector = inspector;
        this.courses = courses;
        this.users = users;
    }

    public Report importManifest(
            Path manifest, Path root71, Path root72, boolean dryRun, String demoPassword) {
        List<Row> rows = readManifest(manifest);
        if (rows.isEmpty()) return new Report(List.of(), 0, 0, 0);
        Map<String, Path> roots = Map.of("bcs-7-1", root71, "bcs-7-2", root72);
        List<Prepared> prepared = new ArrayList<>();
        List<Entry> entries = new ArrayList<>();
        Set<String> screenedHashes = new HashSet<>();
        long screenedBytes = 0;

        for (Row row : rows) {
            try {
                int semester = row.track().equals("bcs-7-1") ? row.semester() : 3;
                int level = 7;
                if (row.track().equals("bcs-7-1") && (semester < 1 || semester > 2))
                    throw new IllegalArgumentException("bcs-7-1 permits only semesters 1 and 2");
                if (row.track().equals("bcs-7-2") && row.semester() != 3)
                    throw new IllegalArgumentException("bcs-7-2 permits only semester 3");
                Module module = catalogue.requireModule(PROGRAMME, level, semester, row.module());
                Path sourceRoot = roots.get(row.track()).toAbsolutePath().normalize().toRealPath();
                Path file = sourceRoot.resolve(row.relativePath()).normalize().toRealPath();
                if (!file.startsWith(sourceRoot))
                    throw new IllegalArgumentException("file path escapes its source folder");
                CourseNotePdfInspector.Inspection inspection = inspector.inspect(file);
                if (inspection.decision() != CourseNotePdfInspector.Decision.APPROVED) {
                    entries.add(
                            new Entry(
                                    row.module(),
                                    file.getFileName().toString(),
                                    inspection.decision().name(),
                                    inspection.reason()));
                    continue;
                }
                byte[] data = Files.readAllBytes(file);
                String hash = sha256(data);
                if (!screenedHashes.add(hash)) {
                    entries.add(
                            new Entry(
                                    row.module(),
                                    file.getFileName().toString(),
                                    "DUPLICATE",
                                    "same PDF content already listed; kept the first occurrence"));
                    continue;
                }
                if (screenedBytes + data.length > MAX_TOTAL_BYTES) {
                    entries.add(
                            new Entry(
                                    row.module(),
                                    file.getFileName().toString(),
                                    "SKIPPED",
                                    "total import would exceed the 200 MiB limit"));
                    continue;
                }
                screenedBytes += data.length;
                prepared.add(new Prepared(row, module, file, data, hash));
            } catch (IOException | IllegalArgumentException exception) {
                entries.add(
                        new Entry(
                                row.module(),
                                fileName(row.relativePath()),
                                "SKIPPED",
                                safeReason(exception)));
            }
        }

        prepared.sort(
                Comparator.comparingInt((Prepared item) -> item.module().semester())
                        .thenComparing(item -> item.module().name())
                        .thenComparing(item -> item.file().getFileName().toString()));
        Map<Identity, Integer> lecturerIndexes = new LinkedHashMap<>();
        for (Prepared item : prepared) {
            Identity identity = Identity.from(item.module());
            lecturerIndexes.computeIfAbsent(identity, ignored -> lecturerIndexes.size());
        }

        int ready = 0;
        int imported = 0;
        for (Prepared item : prepared) {
            int index = lecturerIndexes.get(Identity.from(item.module()));
            DemoLecturer lecturer = demoLecturer(index);
            String existingOwner =
                    courses.curriculumCourseOwnerEmail(
                                    item.module().programme(),
                                    item.module().ntaLevel(),
                                    item.module().semester(),
                                    item.module().name())
                            .orElse(null);
            if (existingOwner != null && !existingOwner.equals(lecturer.email())) {
                entries.add(
                        new Entry(
                                item.module().name(),
                                item.file().getFileName().toString(),
                                "BLOCKED",
                                "module already has a different lecturer; assignment was left unchanged"));
                continue;
            }
            if (dryRun) {
                entries.add(
                        new Entry(
                                item.module().name(),
                                item.file().getFileName().toString(),
                                "READY",
                                "would create an unpublished PDF lesson"));
                ready++;
                continue;
            }
            if (demoPassword == null || demoPassword.isBlank())
                throw new IllegalStateException("Set DEMO_LECTURER_PASSWORD to import notes");
            Instructor instructor =
                    users.ensureDemoInstructor(
                            lecturer.name(),
                            lecturer.email(),
                            demoPassword,
                            lecturer.staffNumber(),
                            DEPARTMENT,
                            lecturer.title());
            if (existingOwner == null) {
                boolean created =
                        courses.createCurriculumCourse(
                                instructor,
                                item.module().programme(),
                                item.module().ntaLevel(),
                                item.module().semester(),
                                item.module().name(),
                                item.module().code(),
                                item.module().credits(),
                                item.module().prospectusPage());
                if (!created
                        && !courses.curriculumCourseOwnerEmail(
                                        item.module().programme(),
                                        item.module().ntaLevel(),
                                        item.module().semester(),
                                        item.module().name())
                                .orElse("")
                                .equals(lecturer.email())) {
                    entries.add(
                            new Entry(
                                    item.module().name(),
                                    item.file().getFileName().toString(),
                                    "BLOCKED",
                                    "module was concurrently assigned to another lecturer"));
                    continue;
                }
            }
            Course course =
                    courses.findCurriculumCourse(
                                    item.module().programme(),
                                    item.module().ntaLevel(),
                                    item.module().semester(),
                                    item.module().name())
                            .orElseThrow(() -> new IllegalStateException("Course was not created"));
            String fileName = item.file().getFileName().toString();
            String lessonTitle = fileName.replaceFirst("(?i)\\.pdf$", "");
            CourseService.ImportedPdf result =
                    courses.importDraftPdfNote(
                            course.getId(), instructor, lessonTitle, fileName, item.data());
            entries.add(
                    new Entry(
                            item.module().name(),
                            fileName,
                            result.created() ? "IMPORTED_DRAFT" : "ALREADY_PRESENT",
                            result.lesson().isPublished()
                                    ? "identical pre-existing lesson kept unchanged"
                                    : "lesson is unpublished"));
            if (result.created()) imported++;
        }
        return new Report(List.copyOf(entries), ready, imported, lecturerIndexes.size());
    }

    private static List<Row> readManifest(Path manifest) {
        try {
            List<String> lines = Files.readAllLines(manifest, StandardCharsets.UTF_8);
            if (lines.isEmpty()
                    || !lines.getFirst()
                            .replace("\uFEFF", "")
                            .equals("track\tsemester\tmodule\trelativePath"))
                throw new IllegalArgumentException("Manifest must use the documented TSV header");
            List<Row> rows = new ArrayList<>();
            for (int index = 1; index < lines.size(); index++) {
                if (lines.get(index).isBlank()) continue;
                String[] fields = lines.get(index).split("\\t", 4);
                if (fields.length != 4)
                    throw new IllegalArgumentException("Invalid manifest row " + (index + 1));
                String track = fields[0].strip();
                if (!track.equals("bcs-7-1") && !track.equals("bcs-7-2"))
                    throw new IllegalArgumentException(
                            "Invalid manifest track on row " + (index + 1));
                rows.add(
                        new Row(
                                track,
                                Integer.parseInt(fields[1].strip()),
                                fields[2].strip(),
                                fields[3].strip()));
            }
            return List.copyOf(rows);
        } catch (IOException exception) {
            throw new IllegalArgumentException("Could not read the import manifest", exception);
        }
    }

    private static DemoLecturer demoLecturer(int index) {
        String name = DEMO_NAMES.get(index % DEMO_NAMES.size());
        String[] pieces = name.split("\\.", 2);
        String title = pieces[0] + ".";
        String personal = pieces[1].strip().toLowerCase(Locale.ROOT).replace(' ', '.');
        String slug = Normalizer.normalize(personal, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        int number = (index % DEMO_NAMES.size()) + 1;
        return new DemoLecturer(
                name,
                "demo." + slug + "@example.com",
                "DEMO-LECTURER-%02d".formatted(number),
                title);
    }

    private static String sha256(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static String fileName(String value) {
        try {
            return Path.of(value).getFileName().toString();
        } catch (RuntimeException exception) {
            return "(invalid path)";
        }
    }

    private static String safeReason(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? "could not be validated" : message;
    }

    private record Row(String track, int semester, String module, String relativePath) {}

    private record Prepared(Row row, Module module, Path file, byte[] data, String sha256) {}

    private record Identity(String programme, int level, int semester, String module) {
        static Identity from(Module module) {
            return new Identity(
                    module.programme(), module.ntaLevel(), module.semester(), module.name());
        }
    }

    private record DemoLecturer(String name, String email, String staffNumber, String title) {}

    public record Entry(String module, String fileName, String status, String reason) {}

    public record Report(List<Entry> entries, int ready, int imported, int lecturerCount) {}
}
