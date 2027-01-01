package tz.ac.atc.lms.config;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.CourseRepository;
import tz.ac.atc.lms.course.CourseService;
import tz.ac.atc.lms.user.UserService;

@SpringBootTest
@ActiveProfiles("local")
@Transactional
class IctCourseSeederTest {
    @Autowired UserService userService;
    @Autowired CourseService courseService;
    @Autowired CourseRepository courseRepository;
    @Autowired JdbcTemplate jdbcTemplate;

    @Test
    void seedsUnpublishedCoursesByFullIdentityAndIsIdempotent() {
        jdbcTemplate.execute(
                "ALTER TABLE courses ADD CONSTRAINT legacy_course_title_unique UNIQUE (title)");
        java.sql.Connection connection =
                org.springframework.jdbc.datasource.DataSourceUtils.getConnection(
                        jdbcTemplate.getDataSource());
        org.flywaydb.core.api.migration.Context context =
                org.mockito.Mockito.mock(org.flywaydb.core.api.migration.Context.class);
        org.mockito.Mockito.when(context.getConnection()).thenReturn(connection);
        try {
            new db.migration.V4__Remove_legacy_course_title_constraint().migrate(context);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }

        String email = "ict-seed-" + UUID.randomUUID() + "@atc.ac.tz";
        IctCourseSeeder seeder =
                new IctCourseSeeder(
                        userService, courseService, true, email, UUID.randomUUID().toString());

        seeder.run();
        long firstCount = courseRepository.count();
        assertTrue(firstCount > 0);

        Course diplomaItModule =
                courseRepository
                        .findByProgrammeAndNtaLevelAndSemesterAndTitle(
                                "Diploma in Information Technology",
                                4,
                                1,
                                "ComputerFundamentals and Applications")
                        .orElseThrow();
        assertFalse(diplomaItModule.isPublished());
        assertEquals("ITT 04101", diplomaItModule.getModuleCode());
        assertEquals(12, diplomaItModule.getCredits());
        assertEquals(315, diplomaItModule.getProspectusPage());

        Course diplomaCsModule =
                courseRepository
                        .findByProgrammeAndNtaLevelAndSemesterAndTitle(
                                "Diploma in Computer Science",
                                4,
                                1,
                                "ComputerFundamentals and Applications")
                        .orElseThrow();
        assertFalse(diplomaCsModule.isPublished());
        assertNull(diplomaCsModule.getModuleCode());

        Course bachelorCsModule =
                courseRepository
                        .findByProgrammeAndNtaLevelAndSemesterAndTitle(
                                "Bachelor of Computer Science", 7, 1, "Applied Mathematics")
                        .orElseThrow();
        Course bachelorItModule =
                courseRepository
                        .findByProgrammeAndNtaLevelAndSemesterAndTitle(
                                "Bachelor of Information Technology", 7, 1, "Algebra and Matrices")
                        .orElseThrow();
        assertEquals("GSU 07112", bachelorCsModule.getModuleCode());
        assertEquals("GSU 07112", bachelorItModule.getModuleCode());

        seeder.run();

        assertEquals(firstCount, courseRepository.count());
        assertTrue(courseRepository.findAll().stream().noneMatch(Course::isPublished));
    }

    @Test
    void doesNotSeedWhenDisabled() {
        IctCourseSeeder seeder = new IctCourseSeeder(userService, courseService, false, "", "");

        seeder.run();

        assertEquals(0, courseRepository.count());
    }
}
