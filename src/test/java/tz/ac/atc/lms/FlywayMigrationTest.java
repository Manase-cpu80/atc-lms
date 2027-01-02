package tz.ac.atc.lms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("local")
class FlywayMigrationTest {
    @Autowired Flyway flyway;
    @Autowired JdbcTemplate jdbc;

    @Test
    void applicationSchemaIsMigratedAndValidatedByFlyway() {
        assertEquals("8", flyway.info().current().getVersion().getVersion());
        assertTrue(
                jdbc.queryForObject("select count(*) from academic_references", Long.class) >= 0);
        assertTrue(jdbc.queryForObject("select count(*) from admin_audit_events", Long.class) >= 0);
        assertTrue(jdbc.queryForObject("select count(*) from announcements", Long.class) >= 0);
        assertTrue(jdbc.queryForObject("select count(*) from quizzes", Long.class) >= 0);
        assertTrue(jdbc.queryForObject("select count(*) from quiz_questions", Long.class) >= 0);
        assertTrue(jdbc.queryForObject("select count(*) from quiz_attempts", Long.class) >= 0);
    }

    @Test
    void baseliningAnExistingDatabaseKeepsRowsAndAddsLaterSchemaTables() {
        JdbcDataSource source = new JdbcDataSource();
        source.setURL(
                "jdbc:h2:mem:baseline-" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        source.setUser("sa");
        JdbcTemplate existing = new JdbcTemplate(source);
        existing.execute("create table users (id bigint primary key)");
        existing.execute(
                "create table courses (id bigint primary key, instructor_id bigint not null, title varchar(255))");
        existing.update("insert into users (id) values (7)");
        existing.update(
                "insert into courses (id, instructor_id, title) values (11, 7, 'Existing course')");

        Flyway migration =
                Flyway.configure()
                        .dataSource(source)
                        .baselineOnMigrate(true)
                        .baselineVersion("1")
                        .load();
        migration.migrate();

        assertEquals(1L, existing.queryForObject("select count(*) from users", Long.class));
        assertEquals(7L, existing.queryForObject("select id from users", Long.class));
        assertEquals(1L, existing.queryForObject("select count(*) from courses", Long.class));
        assertEquals(
                "Existing course",
                existing.queryForObject("select title from courses where id = 11", String.class));
        assertTrue(
                existing.queryForObject(
                                "select count(*) from information_schema.columns where table_name = 'COURSES' and column_name = 'ACADEMIC_YEAR'",
                                Long.class)
                        == 1);
        assertTrue(
                existing.queryForObject(
                                "select count(*) from information_schema.columns where table_name = 'COURSES' and column_name = 'ARCHIVED'",
                                Long.class)
                        == 1);
        assertTrue(existing.queryForObject("select count(*) from announcements", Long.class) == 0);
        assertTrue(
                existing.queryForObject("select count(*) from academic_references", Long.class)
                        >= 0);
        assertEquals(
                "YES",
                existing.queryForObject(
                        "select is_nullable from information_schema.columns where table_name = 'COURSES' and column_name = 'INSTRUCTOR_ID'",
                        String.class));
        assertEquals("8", migration.info().current().getVersion().getVersion());
    }
}
