package tz.ac.atc.lms.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.CourseModule;
import tz.ac.atc.lms.course.CourseService;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.UserService;

/**
 * Seeds the demonstration biomedical equipment course when SEED_DEMO_COURSE=true and
 * SEED_INSTRUCTOR_EMAIL / SEED_INSTRUCTOR_PASSWORD are provided.
 */
@Component
public class DemoCourseSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoCourseSeeder.class);

    static final String COURSE_TITLE = "Introduction to Biomedical Equipment";
    static final String COURSE_DESCRIPTION =
            "An introduction to patient monitoring equipment: how it works, what it measures"
                    + " and how to use it safely.";

    private final UserService userService;
    private final CourseService courseService;
    private final boolean enabled;
    private final String instructorEmail;
    private final String instructorPassword;

    public DemoCourseSeeder(
            UserService userService,
            CourseService courseService,
            @Value("${SEED_DEMO_COURSE:false}") boolean enabled,
            @Value("${SEED_INSTRUCTOR_EMAIL:}") String instructorEmail,
            @Value("${SEED_INSTRUCTOR_PASSWORD:}") String instructorPassword) {
        this.userService = userService;
        this.courseService = courseService;
        this.enabled = enabled;
        this.instructorEmail = instructorEmail.strip();
        this.instructorPassword = instructorPassword;
    }

    @Override
    public void run(String... args) {
        if (!enabled) {
            return;
        }
        if (instructorEmail.isEmpty() || instructorPassword.isBlank()) {
            log.warn(
                    "Skipping demo course seeding: SEED_INSTRUCTOR_EMAIL and"
                            + " SEED_INSTRUCTOR_PASSWORD must both be set.");
            return;
        }
        if (courseService.findByTitle(COURSE_TITLE).isPresent()) {
            log.info("Demo course '{}' already exists; skipping seeding.", COURSE_TITLE);
            return;
        }

        Instructor instructor =
                userService.ensureInstructor(
                        "Biomedical Lecturer", instructorEmail, instructorPassword);

        Course course = courseService.createCourse(instructor, COURSE_TITLE, COURSE_DESCRIPTION);

        addModuleWithLessons(
                course,
                instructor,
                "Safety and vital signs",
                "Vital signs and electrical safety",
                "Vital signs show how the body's basic functions are doing. Typical resting"
                        + " values for a healthy adult are a heart rate of 60 to 100 beats per"
                        + " minute, oxygen saturation of 95 to 100 percent and blood pressure of"
                        + " about 120/80 mmHg or a little lower. Values vary between people, and a"
                        + " clinician interprets them. Medical equipment is connected to people who"
                        + " may be unable to react to a fault. Before use, check cables, plugs and"
                        + " casing for damage, keep liquids away, use an earthed supply where the"
                        + " device requires it and remove faulty equipment from service.",
                "How a blood pressure monitor works",
                "https://www.youtube.com/watch?v=KqdJE04B8pY");

        addModuleWithLessons(
                course,
                instructor,
                "Electrocardiography",
                "Reading an ECG trace",
                "An electrocardiograph records the heart's electrical activity through electrodes"
                        + " on the skin. A standard 12-lead ECG uses 10 electrodes. The P wave"
                        + " shows the atria depolarising, the QRS complex shows the ventricles"
                        + " depolarising and the T wave shows the ventricles recovering. Poor skin"
                        + " contact, movement and mains interference can distort the trace.",
                "How an ECG works",
                "https://www.youtube.com/watch?v=z92yR9TBGro");

        addModuleWithLessons(
                course,
                instructor,
                "Pulse oximetry",
                "Measuring oxygen saturation",
                "A pulse oximeter estimates the oxygen saturation of arterial blood without"
                        + " breaking the skin. It shines red and infrared light through a"
                        + " fingertip and compares how much of each is absorbed as the blood pulses."
                        + " Cold hands, movement, nail polish and bright light can affect"
                        + " readings.",
                "How a pulse oximeter works",
                "https://www.youtube.com/watch?v=19STnkA2qac");

        courseService.publishCourse(course.getId(), instructor);
        log.info("Seeded and published demo course '{}'.", COURSE_TITLE);
    }

    private void addModuleWithLessons(
            Course course,
            Instructor instructor,
            String moduleTitle,
            String readingTitle,
            String readingContent,
            String videoTitle,
            String videoUrl) {
        CourseModule module = courseService.addModule(course.getId(), instructor, moduleTitle);
        var reading =
                courseService.addReadingLesson(
                        course.getId(), module.getId(), instructor, readingTitle, readingContent);
        var video =
                courseService.addVideoLesson(
                        course.getId(), module.getId(), instructor, videoTitle, videoUrl);
        courseService.setLessonPublished(
                course.getId(), module.getId(), reading.getId(), instructor, true);
        courseService.setLessonPublished(
                course.getId(), module.getId(), video.getId(), instructor, true);
    }
}
