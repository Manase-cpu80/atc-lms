package tz.ac.atc.lms.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Relaxes the existing assignment column so an administrator can clear a lecturer assignment. */
@Component
@Order(1)
public class CourseAssignmentSchemaUpdater implements ApplicationRunner {
    private final JdbcTemplate jdbc;

    public CourseAssignmentSchemaUpdater(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        jdbc.execute("alter table courses alter column instructor_id drop not null");
    }
}
