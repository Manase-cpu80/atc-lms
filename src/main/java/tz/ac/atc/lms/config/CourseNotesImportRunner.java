package tz.ac.atc.lms.config;

import java.nio.file.Path;
import java.util.Arrays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import tz.ac.atc.lms.course.CourseNotesImportService;

/** Explicit opt-in command-line entry point; ordinary application startup does nothing. */
@Component
@Order(100)
public class CourseNotesImportRunner implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(CourseNotesImportRunner.class);
    private final CourseNotesImportService importer;

    public CourseNotesImportRunner(CourseNotesImportService importer) {
        this.importer = importer;
    }

    @Override
    public void run(String... args) {
        if (Arrays.stream(args).noneMatch("--import-course-notes"::equals)) return;
        boolean execute = Arrays.stream(args).anyMatch("--execute-import"::equals);
        if (execute && Arrays.stream(args).anyMatch("--dry-run"::equals))
            throw new IllegalArgumentException("Choose either --dry-run or --execute-import");
        Path manifest = Path.of(requiredOption(args, "--manifest="));
        Path root71 = Path.of(requiredOption(args, "--root-7-1="));
        Path root72 = Path.of(requiredOption(args, "--root-7-2="));
        String password = execute ? System.getenv("DEMO_LECTURER_PASSWORD") : null;
        var report = importer.importManifest(manifest, root71, root72, !execute, password);
        report.entries()
                .forEach(
                        entry ->
                                log.info(
                                        "Course note {} | {} | {} | {}",
                                        entry.status(),
                                        entry.module(),
                                        entry.fileName(),
                                        entry.reason()));
        log.info(
                "Course note import complete: {} ready, {} imported, {} demo lecturers planned.",
                report.ready(),
                report.imported(),
                report.lecturerCount());
    }

    private static String requiredOption(String[] args, String prefix) {
        return Arrays.stream(args)
                .filter(arg -> arg.startsWith(prefix))
                .map(arg -> arg.substring(prefix.length()))
                .filter(value -> !value.isBlank())
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Missing CLI option " + prefix));
    }
}
