package tz.ac.atc.lms.admin;

import java.time.Clock;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.course.Course;
import tz.ac.atc.lms.course.CourseRepository;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.StudentAcademicStatus;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserRepository;

@Service
public class AdminPromotionService {
    private static final DateTimeFormatter EAT_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm")
                    .withZone(ZoneId.of("Africa/Dar_es_Salaam"));
    private final UserRepository users;
    private final CourseRepository courses;
    private final StudentPromotionRepository promotions;
    private final StudentPromotionCarryRepository carries;
    private final AcademicCatalogueService academic;
    private final Clock clock;

    @Autowired
    public AdminPromotionService(
            UserRepository users,
            CourseRepository courses,
            StudentPromotionRepository promotions,
            StudentPromotionCarryRepository carries,
            AcademicCatalogueService academic) {
        this(users, courses, promotions, carries, academic, Clock.systemUTC());
    }

    AdminPromotionService(
            UserRepository users,
            CourseRepository courses,
            StudentPromotionRepository promotions,
            StudentPromotionCarryRepository carries,
            AcademicCatalogueService academic,
            Clock clock) {
        this.users = users;
        this.courses = courses;
        this.promotions = promotions;
        this.carries = carries;
        this.academic = academic;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Student> preview(long actorId, String programme, String ntaLevel, int yearOfStudy) {
        requireAdmin(actorId);
        if (programme == null || programme.isBlank() || ntaLevel == null || ntaLevel.isBlank())
            throw new IllegalArgumentException("Choose a programme and NTA level");
        if (yearOfStudy < 1 || yearOfStudy > 6)
            throw new IllegalArgumentException("Choose a valid year of study");
        return users.findAllByProgrammeAndNtaLevelAndYearOfStudyAndAcademicStatusOrderByNameAsc(
                programme.strip(), ntaLevel.strip(), yearOfStudy, StudentAcademicStatus.ACTIVE);
    }

    @Transactional(readOnly = true)
    public Map<Long, List<Course>> carryChoices(long actorId, List<Student> students) {
        requireAdmin(actorId);
        return students.stream()
                .collect(
                        Collectors.toMap(
                                Student::getId,
                                student ->
                                        courses.findActiveCoursesForProgrammeAndLevel(
                                                student.getProgramme(),
                                                levelNumber(student.getNtaLevel()))));
    }

    @Transactional
    public int confirm(
            long actorId,
            String programme,
            String fromNtaLevel,
            int fromYearOfStudy,
            String academicYear,
            List<PromotionCommand> commands) {
        Admin actor = requireAdmin(actorId);
        if (!academic.hasActiveAcademicYear(academicYear))
            throw new IllegalArgumentException("Choose an active academic year");
        if (commands == null || commands.isEmpty())
            throw new IllegalArgumentException("The preview contains no student decisions");
        List<Student> cohort = preview(actorId, programme, fromNtaLevel, fromYearOfStudy);
        Map<Long, Student> studentsById =
                cohort.stream().collect(Collectors.toMap(Student::getId, student -> student));
        Set<Long> submittedIds =
                commands.stream().map(PromotionCommand::studentId).collect(Collectors.toSet());
        if (submittedIds.size() != commands.size()
                || !studentsById.keySet().containsAll(submittedIds))
            throw new IllegalArgumentException("The student list changed; run the preview again");

        List<PreparedPromotion> prepared = new ArrayList<>();
        for (PromotionCommand command : commands) {
            Student student = studentsById.get(command.studentId());
            if (promotions.existsByStudentIdAndAcademicYear(student.getId(), academicYear))
                throw new IllegalStateException(
                        "A promotion decision already exists for " + student.getName());
            validateCommand(command);
            List<Course> carriedCourses = validateCarryCourses(student, command.carriedCourseIds());
            prepared.add(new PreparedPromotion(student, command, carriedCourses));
        }
        for (PreparedPromotion item : prepared) {
            Student student = item.student();
            PromotionCommand command = item.command();
            String toLevel =
                    command.decision() == StudentPromotionDecision.PROMOTE
                            ? command.targetNtaLevel().strip()
                            : null;
            Integer toYear =
                    command.decision() == StudentPromotionDecision.PROMOTE
                            ? command.targetYearOfStudy()
                            : null;
            StudentPromotionRecord record =
                    promotions.save(
                            new StudentPromotionRecord(
                                    student,
                                    academicYear.strip(),
                                    command.decision(),
                                    toLevel,
                                    toYear,
                                    actor,
                                    clock.instant()));
            item.carriedCourses().stream()
                    .map(course -> new StudentPromotionCarry(record, course))
                    .forEach(carries::save);
            switch (command.decision()) {
                case PROMOTE -> student.promoteTo(toLevel, toYear);
                case REPEAT -> {}
                case GRADUATE -> student.graduate();
            }
        }
        return prepared.size();
    }

    @Transactional(readOnly = true)
    public List<PromotionSummary> history(long actorId) {
        requireAdmin(actorId);
        return promotions.findAllByOrderByCreatedAtDesc().stream()
                .map(
                        record -> {
                            String carriedTitles =
                                    carries
                                            .findAllByPromotionIdOrderByCourseTitleAsc(
                                                    record.getId())
                                            .stream()
                                            .map(carry -> carry.getCourse().getTitle())
                                            .collect(Collectors.joining(", "));
                            return new PromotionSummary(
                                    record.getStudent().getName(),
                                    record.getStudent().getRegistrationNumber(),
                                    record.getAcademicYear(),
                                    record.getDecision().name(),
                                    record.getFromNtaLevel(),
                                    record.getFromYearOfStudy(),
                                    record.getToNtaLevel(),
                                    record.getToYearOfStudy(),
                                    carriedTitles,
                                    record.getCreatedAt(),
                                    EAT_FORMAT.format(record.getCreatedAt()));
                        })
                .toList();
    }

    private List<Course> validateCarryCourses(Student student, List<Long> courseIds) {
        if (courseIds == null || courseIds.isEmpty()) return List.of();
        int level = levelNumber(student.getNtaLevel());
        List<Course> selected =
                courseIds.stream()
                        .distinct()
                        .map(
                                id ->
                                        courses.findById(id)
                                                .orElseThrow(
                                                        () ->
                                                                new IllegalArgumentException(
                                                                        "A carried module was not found")))
                        .toList();
        if (selected.stream()
                .anyMatch(
                        course ->
                                !Objects.equals(course.getProgramme(), student.getProgramme())
                                        || !Objects.equals(course.getNtaLevel(), level)
                                        || course.isArchived()))
            throw new IllegalArgumentException(
                    "Carried modules must be active modules in this student's programme and NTA level");
        return selected;
    }

    private static void validateCommand(PromotionCommand command) {
        if (command.decision() == null)
            throw new IllegalArgumentException("Choose a decision for every student");
        if (command.decision() == StudentPromotionDecision.PROMOTE) {
            if (command.targetNtaLevel() == null || command.targetNtaLevel().isBlank())
                throw new IllegalArgumentException(
                        "Choose the next NTA level for each promoted student");
            if (command.targetYearOfStudy() == null
                    || command.targetYearOfStudy() < 1
                    || command.targetYearOfStudy() > 6)
                throw new IllegalArgumentException("Choose a valid next year of study");
        }
        if (command.decision() == StudentPromotionDecision.GRADUATE
                && command.carriedCourseIds() != null
                && !command.carriedCourseIds().isEmpty())
            throw new IllegalArgumentException("Graduates cannot carry modules");
    }

    private static int levelNumber(String ntaLevel) {
        try {
            String number = ntaLevel.strip().split("-", 2)[0];
            int level = Integer.parseInt(number);
            if (level < 1 || level > 8) throw new NumberFormatException();
            return level;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Student NTA level is not recognised", exception);
        }
    }

    private Admin requireAdmin(long actorId) {
        User actor = users.findById(actorId).orElseThrow();
        if (!(actor instanceof Admin admin) || !admin.isEnabled())
            throw new AccessDeniedException("Administrator access is required");
        return admin;
    }

    public record PromotionCommand(
            Long studentId,
            StudentPromotionDecision decision,
            String targetNtaLevel,
            Integer targetYearOfStudy,
            List<Long> carriedCourseIds) {}

    public record PromotionSummary(
            String studentName,
            String registrationNumber,
            String academicYear,
            String decision,
            String fromNtaLevel,
            Integer fromYearOfStudy,
            String toNtaLevel,
            Integer toYearOfStudy,
            String carriedModules,
            java.time.Instant createdAt,
            String createdAtLabel) {}

    private record PreparedPromotion(
            Student student, PromotionCommand command, List<Course> carriedCourses) {}
}
