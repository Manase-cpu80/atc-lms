package tz.ac.atc.lms.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.CourseModule;
import tz.ac.atc.lms.course.CourseRepository;
import tz.ac.atc.lms.course.CourseService;
import tz.ac.atc.lms.course.Lesson;
import tz.ac.atc.lms.course.LessonType;
import tz.ac.atc.lms.user.UserRepository;
import tz.ac.atc.lms.user.UserService;

@SpringBootTest
@ActiveProfiles("local")
@Transactional
class DemoCourseSeederTest {
    private static final String INSTRUCTOR_EMAIL = "biomed.lecturer@atc.ac.tz";

    @Autowired UserService userService;
    @Autowired CourseService courseService;
    @Autowired CourseRepository courseRepository;
    @Autowired UserRepository userRepository;

    @Test
    void doesNotSeedWhenDisabled() {
        var seeder =
                new DemoCourseSeeder(
                        userService,
                        courseService,
                        false,
                        INSTRUCTOR_EMAIL,
                        UUID.randomUUID().toString());

        seeder.run();

        assertEquals(0, courseRepository.count());
    }

    @Test
    void skipsWhenCredentialsAreMissing() {
        var missingBoth = new DemoCourseSeeder(userService, courseService, true, "", "");
        var missingPassword =
                new DemoCourseSeeder(userService, courseService, true, INSTRUCTOR_EMAIL, "   ");

        missingBoth.run();
        missingPassword.run();

        assertEquals(0, courseRepository.count());
        assertTrue(userRepository.findByEmail(INSTRUCTOR_EMAIL).isEmpty());
    }

    @Test
    void seedsPublishedBiomedicalCourseWithAllModulesAndLessons() {
        var seeder =
                new DemoCourseSeeder(
                        userService,
                        courseService,
                        true,
                        INSTRUCTOR_EMAIL,
                        UUID.randomUUID().toString());

        seeder.run();

        Course course =
                courseRepository
                        .findFirstByTitleOrderByIdAsc("Introduction to Biomedical Equipment")
                        .orElseThrow();
        assertTrue(course.isPublished());
        assertEquals(INSTRUCTOR_EMAIL, course.getInstructor().getEmail());
        assertEquals(
                "An introduction to patient monitoring equipment: how it works, what it measures"
                        + " and how to use it safely.",
                course.getDescription());
        assertEquals(3, course.getModules().size());

        CourseModule m1 = course.getModules().get(0);
        assertEquals("Safety and vital signs", m1.getTitle());
        assertReading(
                m1.getLessons().get(0),
                "Vital signs and electrical safety",
                "Vital signs show how the body's basic functions are doing. Typical resting"
                        + " values for a healthy adult are a heart rate of 60 to 100 beats per"
                        + " minute, oxygen saturation of 95 to 100 percent and blood pressure of"
                        + " about 120/80 mmHg or a little lower. Values vary between people, and a"
                        + " clinician interprets them. Medical equipment is connected to people who"
                        + " may be unable to react to a fault. Before use, check cables, plugs and"
                        + " casing for damage, keep liquids away, use an earthed supply where the"
                        + " device requires it and remove faulty equipment from service.");
        assertVideo(
                m1.getLessons().get(1),
                "How a blood pressure monitor works",
                "https://www.youtube.com/watch?v=KqdJE04B8pY");

        CourseModule m2 = course.getModules().get(1);
        assertEquals("Electrocardiography", m2.getTitle());
        assertReading(
                m2.getLessons().get(0),
                "Reading an ECG trace",
                "An electrocardiograph records the heart's electrical activity through electrodes"
                        + " on the skin. A standard 12-lead ECG uses 10 electrodes. The P wave"
                        + " shows the atria depolarising, the QRS complex shows the ventricles"
                        + " depolarising and the T wave shows the ventricles recovering. Poor skin"
                        + " contact, movement and mains interference can distort the trace.");
        assertVideo(
                m2.getLessons().get(1),
                "How an ECG works",
                "https://www.youtube.com/watch?v=z92yR9TBGro");

        CourseModule m3 = course.getModules().get(2);
        assertEquals("Pulse oximetry", m3.getTitle());
        assertReading(
                m3.getLessons().get(0),
                "Measuring oxygen saturation",
                "A pulse oximeter estimates the oxygen saturation of arterial blood without"
                        + " breaking the skin. It shines red and infrared light through a"
                        + " fingertip and compares how much of each is absorbed as the blood pulses."
                        + " Cold hands, movement, nail polish and bright light can affect"
                        + " readings.");
        assertVideo(
                m3.getLessons().get(1),
                "How a pulse oximeter works",
                "https://www.youtube.com/watch?v=19STnkA2qac");
    }

    @Test
    void runningTwiceDoesNotCreateDuplicates() {
        var seeder =
                new DemoCourseSeeder(
                        userService,
                        courseService,
                        true,
                        INSTRUCTOR_EMAIL,
                        UUID.randomUUID().toString());

        seeder.run();
        seeder.run();

        assertEquals(1, courseRepository.count());
        Course course =
                courseRepository
                        .findFirstByTitleOrderByIdAsc("Introduction to Biomedical Equipment")
                        .orElseThrow();
        assertEquals(3, course.getModules().size());
        int totalLessons = course.getModules().stream().mapToInt(m -> m.getLessons().size()).sum();
        assertEquals(6, totalLessons);
    }

    private static void assertReading(Lesson lesson, String title, String content) {
        assertEquals(LessonType.READING, lesson.getType());
        assertEquals(title, lesson.getTitle());
        assertEquals(content, lesson.getContent());
        assertNull(lesson.getVideoUrl());
    }

    private static void assertVideo(Lesson lesson, String title, String videoUrl) {
        assertEquals(LessonType.VIDEO, lesson.getType());
        assertEquals(title, lesson.getTitle());
        assertNull(lesson.getContent());
        assertEquals(videoUrl, lesson.getVideoUrl());
    }
}
