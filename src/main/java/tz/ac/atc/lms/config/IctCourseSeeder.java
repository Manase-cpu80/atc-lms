package tz.ac.atc.lms.config;

import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.YamlMapFactoryBean;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tz.ac.atc.lms.course.CourseService;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.UserService;

@Component
public class IctCourseSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(IctCourseSeeder.class);

    private final UserService userService;
    private final CourseService courseService;
    private final boolean enabled;
    private final String instructorEmail;
    private final String instructorPassword;

    public IctCourseSeeder(
            UserService userService,
            CourseService courseService,
            @Value("${SEED_ICT_COURSES:false}") boolean enabled,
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
        if (!enabled) return;
        if (instructorEmail.isEmpty() || instructorPassword.isBlank()) {
            log.warn(
                    "Skipping ICT course seeding: SEED_INSTRUCTOR_EMAIL and"
                            + " SEED_INSTRUCTOR_PASSWORD must both be set.");
            return;
        }

        Instructor instructor =
                userService.ensureInstructor(
                        "ICT Curriculum Instructor", instructorEmail, instructorPassword);
        int created = 0;
        for (Object programmeValue : asList(loadCatalogue().get("programmes"), "programmes")) {
            Map<String, Object> programme = asMap(programmeValue, "programme");
            String programmeName = asString(programme.get("name"), "programme name");
            for (Object semesterValue :
                    asList(programme.get("semesters"), programmeName + " semesters")) {
                Map<String, Object> semester = asMap(semesterValue, "semester");
                Integer ntaLevel = asInteger(semester.get("nta_level"), "NTA level");
                Integer semesterNumber = asInteger(semester.get("semester"), "semester number");
                for (Object moduleValue :
                        asList(semester.get("modules"), programmeName + " modules")) {
                    Map<String, Object> module = asMap(moduleValue, "module");
                    String name = asString(module.get("name"), "module name");
                    if (name.isBlank()) throw new IllegalStateException("ICT module name is blank");
                    if (courseService.createCurriculumCourse(
                            instructor,
                            programmeName,
                            ntaLevel,
                            semesterNumber,
                            name,
                            optionalString(module.get("code"), "module code"),
                            optionalInteger(module.get("credits"), "module credits"),
                            optionalInteger(module.get("page"), "prospectus page"))) {
                        created++;
                    }
                }
            }
        }
        log.info("Seeded {} unpublished ICT curriculum courses.", created);
    }

    private static Map<String, Object> loadCatalogue() {
        YamlMapFactoryBean factory = new YamlMapFactoryBean();
        factory.setResources(new ClassPathResource("modules/ict.yml"));
        Map<String, Object> catalogue = factory.getObject();
        if (catalogue == null) throw new IllegalStateException("Could not load modules/ict.yml");
        return catalogue;
    }

    private static Map<String, Object> asMap(Object value, String field) {
        if (!(value instanceof Map<?, ?> map))
            throw new IllegalStateException("Invalid ICT catalogue entry: " + field);
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        map.forEach(
                (key, entry) -> {
                    if (!(key instanceof String stringKey))
                        throw new IllegalStateException("Invalid ICT catalogue key: " + field);
                    result.put(stringKey, entry);
                });
        return result;
    }

    private static List<?> asList(Object value, String field) {
        if (!(value instanceof List<?> list))
            throw new IllegalStateException("Invalid ICT catalogue entry: " + field);
        return list;
    }

    private static String asString(Object value, String field) {
        if (!(value instanceof String text))
            throw new IllegalStateException("Invalid ICT catalogue entry: " + field);
        return text;
    }

    private static String optionalString(Object value, String field) {
        if (value == null) return null;
        return asString(value, field);
    }

    private static Integer asInteger(Object value, String field) {
        if (!(value instanceof Integer number))
            throw new IllegalStateException("Invalid ICT catalogue entry: " + field);
        return number;
    }

    private static Integer optionalInteger(Object value, String field) {
        return value == null ? null : asInteger(value, field);
    }
}
