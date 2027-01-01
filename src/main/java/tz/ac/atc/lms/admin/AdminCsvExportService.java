package tz.ac.atc.lms.admin;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.CourseRepository;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserRepository;

@Service
public class AdminCsvExportService {
    private final UserRepository users;
    private final CourseRepository courses;

    public AdminCsvExportService(UserRepository users, CourseRepository courses) {
        this.users = users;
        this.courses = courses;
    }

    @Transactional(readOnly = true)
    public void writeUsers(OutputStream output) throws IOException {
        writeRow(
                output,
                List.of(
                        "name",
                        "email",
                        "role",
                        "status",
                        "enabled",
                        "department",
                        "programme",
                        "ntaLevel",
                        "registrationNumber",
                        "staffNumber",
                        "phone"));
        int pageNumber = 0;
        Page<User> page;
        do {
            page =
                    users.findAll(
                            PageRequest.of(
                                    pageNumber++,
                                    250,
                                    org.springframework.data.domain.Sort.by("id")));
            for (User user : page.getContent()) {
                String status =
                        user instanceof Instructor instructor
                                ? (instructor.isApproved() ? "Approved" : "Pending")
                                : (user.isEnabled() ? "Enabled" : "Disabled");
                writeRow(
                        output,
                        List.of(
                                safe(user.getName()),
                                safe(user.getEmail()),
                                user.role(),
                                status,
                                Boolean.toString(user.isEnabled()),
                                safe(
                                        user instanceof Student student
                                                ? student.getDepartment()
                                                : user instanceof Instructor instructor
                                                        ? instructor.getDepartment()
                                                        : null),
                                safe(
                                        user instanceof Student student
                                                ? student.getProgramme()
                                                : null),
                                safe(
                                        user instanceof Student student
                                                ? student.getNtaLevel()
                                                : null),
                                safe(
                                        user instanceof Student student
                                                ? student.getRegistrationNumber()
                                                : null),
                                safe(
                                        user instanceof Instructor instructor
                                                ? instructor.getStaffNumber()
                                                : null),
                                safe(
                                        user instanceof Student student
                                                ? student.getPhone()
                                                : user instanceof Instructor instructor
                                                        ? instructor.getPhone()
                                                        : null)));
            }
        } while (page.hasNext());
    }

    @Transactional(readOnly = true)
    public void writeModules(OutputStream output) throws IOException {
        writeRow(
                output,
                List.of(
                        "title",
                        "moduleCode",
                        "programme",
                        "ntaLevel",
                        "semester",
                        "academicYear",
                        "lecturer",
                        "archived"));
        int pageNumber = 0;
        Page<Course> page;
        do {
            page =
                    courses.findAll(
                            PageRequest.of(
                                    pageNumber++,
                                    250,
                                    org.springframework.data.domain.Sort.by("id")));
            for (Course course : page.getContent()) {
                Instructor instructor = course.getInstructor();
                writeRow(
                        output,
                        List.of(
                                safe(course.getTitle()),
                                safe(course.getModuleCode()),
                                safe(course.getProgramme()),
                                safe(
                                        course.getNtaLevel() == null
                                                ? null
                                                : course.getNtaLevel().toString()),
                                safe(
                                        course.getSemester() == null
                                                ? null
                                                : course.getSemester().toString()),
                                safe(course.getAcademicYear()),
                                safe(instructor == null ? null : instructor.getName()),
                                Boolean.toString(course.isArchived())));
            }
        } while (page.hasNext());
    }

    public static String safe(String value) {
        if (value == null) return "";
        int first = 0;
        while (first < value.length() && Character.isWhitespace(value.charAt(first))) first++;
        if (first < value.length()
                && (value.charAt(first) == '='
                        || value.charAt(first) == '+'
                        || value.charAt(first) == '-'
                        || value.charAt(first) == '@'
                        || value.charAt(first) == '\t'
                        || value.charAt(first) == '\r')) return "'" + value;
        return value;
    }

    private static void writeRow(OutputStream output, List<String> cells) throws IOException {
        StringBuilder line = new StringBuilder();
        for (int index = 0; index < cells.size(); index++) {
            if (index > 0) line.append(',');
            line.append('"').append(safe(cells.get(index)).replace("\"", "\"\"")).append('"');
        }
        line.append("\r\n");
        output.write(line.toString().getBytes(StandardCharsets.UTF_8));
    }
}
