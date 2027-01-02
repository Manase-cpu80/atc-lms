package tz.ac.atc.lms;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("local")
class FlywayMigrationTest {
    @Autowired Flyway flyway;
    @Autowired JdbcTemplate jdbc;

    @Test
    void applicationSchemaIsMigratedAndValidatedByFlyway() {
        assertEquals("14", flyway.info().current().getVersion().getVersion());
        assertTrue(
                jdbc.queryForObject("select count(*) from academic_references", Long.class) >= 0);
        assertTrue(jdbc.queryForObject("select count(*) from admin_audit_events", Long.class) >= 0);
        assertTrue(jdbc.queryForObject("select count(*) from announcements", Long.class) >= 0);
        assertTrue(jdbc.queryForObject("select count(*) from quizzes", Long.class) >= 0);
        assertTrue(jdbc.queryForObject("select count(*) from quiz_questions", Long.class) >= 0);
        assertTrue(jdbc.queryForObject("select count(*) from quiz_attempts", Long.class) >= 0);
        assertTrue(
                jdbc.queryForObject("select count(*) from quiz_result_status_history", Long.class)
                        >= 0);
        assertTrue(
                jdbc.queryForObject("select count(*) from failed_sign_in_events", Long.class) >= 0);
        assertEquals(4L, jdbc.queryForObject("select count(*) from system_settings", Long.class));
        assertEquals(
                0L, jdbc.queryForObject("select count(*) from system_branding_logos", Long.class));
    }

    @Test
    void preFlywayDatabaseIsRepairedByLaterMigrationsAndKeepsExistingRows() {
        JdbcDataSource source = new JdbcDataSource();
        String url =
                "jdbc:h2:mem:baseline-" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
        source.setURL(url);
        source.setUser("sa");
        JdbcTemplate existing = new JdbcTemplate(source);
        createPreFlywaySchema(existing);

        Flyway migration =
                Flyway.configure()
                        .dataSource(source)
                        .baselineOnMigrate(true)
                        .baselineVersion("1")
                        .target(MigrationVersion.fromVersion("8"))
                        .load();
        migration.migrate();

        assertThrows(RuntimeException.class, () -> validateHibernateSchema(source));

        Flyway repairedMigration =
                Flyway.configure()
                        .dataSource(source)
                        .baselineOnMigrate(true)
                        .baselineVersion("1")
                        .load();
        repairedMigration.migrate();

        assertEquals("14", repairedMigration.info().current().getVersion().getVersion());
        assertDoesNotThrow(() -> validateHibernateSchema(source));
        assertEquals(2L, existing.queryForObject("select count(*) from users", Long.class));
        assertEquals(
                "Legacy Student",
                existing.queryForObject("select name from users where id = 2", String.class));
        assertEquals(
                "Legacy module",
                existing.queryForObject("select title from courses where id = 10", String.class));
        assertEquals(
                "Legacy section",
                existing.queryForObject("select title from modules", String.class));
        assertEquals(
                "Legacy lesson",
                existing.queryForObject("select title from lessons", String.class));
        assertEquals(
                1L, existing.queryForObject("select count(*) from lesson_completions", Long.class));
        assertEquals(
                Boolean.TRUE,
                existing.queryForObject("select enabled from users where id = 2", Boolean.class));
        assertEquals(
                1L,
                existing.queryForObject(
                        "select count(*) from information_schema.columns where table_name = 'USERS' and column_name = 'ENABLED'",
                        Long.class));
        assertEquals(
                1L,
                existing.queryForObject(
                        "select count(*) from information_schema.columns where table_name = 'LESSONS' and column_name = 'PUBLISHED_AT'",
                        Long.class));
        assertEquals(
                1L,
                existing.queryForObject(
                        "select count(*) from information_schema.table_constraints where table_name = 'COURSES' and constraint_name = 'UQ_COURSE_CURRICULUM_IDENTITY'",
                        Long.class));
        assertEquals(
                0L,
                existing.queryForObject("select count(*) from password_reset_tokens", Long.class));
        assertEquals(
                1L,
                existing.queryForObject(
                        "select count(*) from information_schema.table_constraints where table_name = 'PASSWORD_RESET_TOKENS' and constraint_name = 'FK_RESET_TOKEN_USER'",
                        Long.class));
        assertEquals(
                1L,
                existing.queryForObject(
                        "select count(*) from information_schema.table_constraints where table_name = 'PASSWORD_RESET_TOKENS' and constraint_name = 'UQ_PASSWORD_RESET_TOKEN_HASH'",
                        Long.class));
    }

    @Test
    @Timeout(value = 90, unit = java.util.concurrent.TimeUnit.SECONDS)
    void preFlywayPostgresDatabaseIsRepairedByV9AndKeepsExistingRows() throws Exception {
        try (EmbeddedPostgres postgres =
                EmbeddedPostgres.builder().setPGStartupWait(Duration.ofSeconds(30)).start()) {
            DataSource source =
                    new DriverManagerDataSource(
                            postgres.getJdbcUrl("postgres", "postgres"), "postgres", "");
            JdbcTemplate existing = new JdbcTemplate(source);
            createPreFlywaySchema(existing);

            Flyway.configure()
                    .dataSource(source)
                    .baselineOnMigrate(true)
                    .baselineVersion("1")
                    .load()
                    .migrate();

            assertDoesNotThrow(() -> validateHibernateSchema(source));
            assertEquals(2L, existing.queryForObject("select count(*) from users", Long.class));
            assertEquals(
                    "Legacy Student",
                    existing.queryForObject("select name from users where id = 2", String.class));
            assertEquals(
                    "Legacy module",
                    existing.queryForObject(
                            "select title from courses where id = 10", String.class));
            assertEquals(
                    1L,
                    existing.queryForObject("select count(*) from lesson_completions", Long.class));
            assertEquals(
                    0L,
                    existing.queryForObject(
                            "select count(*) from password_reset_tokens", Long.class));
        }
    }

    private static void createPreFlywaySchema(JdbcTemplate database) {
        database.execute(
                "create table users ("
                        + "id bigint generated by default as identity primary key, "
                        + "role varchar(31) not null, name varchar(255) not null, "
                        + "email varchar(255) not null unique, password_hash varchar(255) not null, "
                        + "registration_number varchar(255) unique, staff_number varchar(255) unique, "
                        + "department varchar(255), programme varchar(255), nta_level varchar(255), "
                        + "year_of_study integer, phone varchar(255), title varchar(255), "
                        + "approved boolean, demo_account boolean)");
        database.execute(
                "create table courses ("
                        + "id bigint generated by default as identity primary key, "
                        + "title varchar(255) not null, description varchar(2000) not null, "
                        + "published boolean not null, programme varchar(255), nta_level integer, "
                        + "semester integer, module_code varchar(255), credits integer, "
                        + "prospectus_page integer, instructor_id bigint not null, "
                        + "constraint fk_courses_instructor foreign key (instructor_id) references users(id))");
        database.execute(
                "create table modules ("
                        + "id bigint generated by default as identity primary key, "
                        + "title varchar(255) not null, position integer not null, course_id bigint not null, "
                        + "constraint fk_modules_course foreign key (course_id) references courses(id))");
        database.execute(
                "create table lessons ("
                        + "id bigint generated by default as identity primary key, "
                        + "title varchar(255) not null, type varchar(255) not null, "
                        + "content varchar(4000), video_url varchar(500), pdf_file_name varchar(255), "
                        + "pdf_data bytea, published boolean, position integer not null, module_id bigint not null, "
                        + "constraint fk_lessons_module foreign key (module_id) references modules(id))");
        database.execute(
                "create table lesson_completions ("
                        + "id bigint generated by default as identity primary key, student_id bigint not null, "
                        + "lesson_id bigint not null, completed_at timestamp with time zone, "
                        + "constraint fk_completion_student foreign key (student_id) references users(id), "
                        + "constraint fk_completion_lesson foreign key (lesson_id) references lessons(id), "
                        + "constraint uq_student_lesson_completion unique (student_id, lesson_id))");
        database.update(
                "insert into users (id, role, name, email, password_hash, staff_number, department, title, phone, approved, demo_account) "
                        + "values (1, 'INSTRUCTOR', 'Legacy Lecturer', 'lecturer@example.com', 'hash', 'OLD-1', 'ICT', 'Lecturer', '0700000001', true, false)");
        database.update(
                "insert into users (id, role, name, email, password_hash, registration_number, department, programme, nta_level, year_of_study, phone) "
                        + "values (2, 'STUDENT', 'Legacy Student', 'student@example.com', 'hash', 'OLD-2', 'ICT', 'Computer Science', '7-1', 1, '0700000002')");
        database.update(
                "insert into courses (id, title, description, published, programme, nta_level, semester, module_code, credits, prospectus_page, instructor_id) "
                        + "values (10, 'Legacy module', 'Existing course content', false, 'Computer Science', 7, 1, 'CS101', 10, 4, 1)");
        database.update(
                "insert into modules (id, title, position, course_id) values (11, 'Legacy section', 1, 10)");
        database.update(
                "insert into lessons (id, title, type, content, published, position, module_id) "
                        + "values (12, 'Legacy lesson', 'READING', 'Existing lesson body', true, 1, 11)");
        database.update(
                "insert into lesson_completions (id, student_id, lesson_id, completed_at) "
                        + "values (13, 2, 12, current_timestamp)");
    }

    private static void validateHibernateSchema(DataSource source) {
        LocalContainerEntityManagerFactoryBean factory =
                new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(source);
        factory.setPackagesToScan("tz.ac.atc.lms");
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factory.setJpaPropertyMap(
                Map.of(
                        "hibernate.hbm2ddl.auto",
                        "validate",
                        "hibernate.physical_naming_strategy",
                        "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy"));
        try {
            factory.afterPropertiesSet();
        } finally {
            factory.destroy();
        }
    }
}
