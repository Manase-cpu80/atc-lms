package tz.ac.atc.lms.admin;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.Instructor;
import tz.ac.atc.lms.user.OnboardingCatalogue;
import tz.ac.atc.lms.user.Student;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserRepository;

@Service
public class AdminUserImportService {
    public static final int MAX_ROWS = 1000;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Map<ImportKind, List<String>> HEADERS =
            Map.of(
                    ImportKind.STUDENT,
                    List.of(
                            "name",
                            "email",
                            "registrationNumber",
                            "department",
                            "programme",
                            "ntaLevel",
                            "phone"),
                    ImportKind.LECTURER,
                    List.of("name", "email", "staffNumber", "department", "title", "phone"));

    private final UserRepository users;
    private final AcademicCatalogueService academicCatalogue;
    private final OnboardingCatalogue onboarding;
    private final PasswordEncoder passwordEncoder;
    private final AdminAccountService accounts;

    public AdminUserImportService(
            UserRepository users,
            AcademicCatalogueService academicCatalogue,
            OnboardingCatalogue onboarding,
            PasswordEncoder passwordEncoder,
            AdminAccountService accounts) {
        this.users = users;
        this.academicCatalogue = academicCatalogue;
        this.onboarding = onboarding;
        this.passwordEncoder = passwordEncoder;
        this.accounts = accounts;
    }

    @Transactional(readOnly = true)
    public ImportPreview preview(String kindValue, String csv) {
        ImportKind kind = parseKind(kindValue);
        List<List<String>> records = parseCsv(csv);
        if (records.isEmpty()) throw new IllegalArgumentException("The CSV file is empty");
        List<String> headers = normaliseHeaders(records.getFirst());
        List<String> requiredHeaders = HEADERS.get(kind);
        if (!headers.containsAll(requiredHeaders) || headers.size() != requiredHeaders.size())
            throw new IllegalArgumentException(
                    "Required columns: " + String.join(", ", requiredHeaders));
        if (records.size() - 1 > MAX_ROWS)
            throw new IllegalArgumentException("Import at most " + MAX_ROWS + " rows at a time");

        Set<String> seenEmails = new HashSet<>();
        Set<String> seenNumbers = new HashSet<>();
        List<PreviewRow> rows = new ArrayList<>();
        for (int index = 1; index < records.size(); index++) {
            List<String> record = records.get(index);
            if (record.stream().allMatch(String::isBlank)) continue;
            if (record.size() != headers.size()) {
                rows.add(
                        new PreviewRow(
                                index + 1,
                                "",
                                "",
                                "",
                                List.of(
                                        "Row has "
                                                + record.size()
                                                + " fields; expected "
                                                + headers.size()),
                                null,
                                null));
                continue;
            }
            Map<String, String> values = mapRow(headers, record);
            rows.add(validateRow(kind, index + 1, values, seenEmails, seenNumbers));
        }
        if (rows.isEmpty()) throw new IllegalArgumentException("The CSV file has no data rows");
        return new ImportPreview(kind, List.copyOf(rows));
    }

    @Transactional
    public ImportResult importValidRows(long actorId, ImportPreview preview) {
        requireAdmin(actorId);
        Set<String> importedEmails = new HashSet<>();
        Set<String> importedNumbers = new HashSet<>();
        List<ImportOutcome> outcomes = new ArrayList<>();
        for (PreviewRow row : preview.rows()) {
            if (!row.valid()) {
                outcomes.add(new ImportOutcome(row, false, row.errors()));
                continue;
            }
            List<String> errors = new ArrayList<>();
            String email = normaliseEmail(row.email());
            if (users.existsByEmail(email) || !importedEmails.add(email))
                errors.add("Email is already in use");
            String number = row.identifier().strip().toLowerCase(Locale.ROOT);
            if (!importedNumbers.add(number)) errors.add("Number is duplicated in this import");
            if (preview.kind() == ImportKind.STUDENT && users.existsStudentNumber(row.identifier()))
                errors.add("Registration number is already in use");
            if (preview.kind() == ImportKind.LECTURER
                    && users.existsInstructorNumber(row.identifier()))
                errors.add("Staff number is already in use");
            if (!errors.isEmpty()) {
                outcomes.add(new ImportOutcome(row, false, List.copyOf(errors)));
                continue;
            }
            User created = createUser(preview.kind(), row);
            users.saveAndFlush(created);
            AdminAccountService.IssuedResetLink reset =
                    accounts.issueResetLink(actorId, created.getId());
            outcomes.add(new ImportOutcome(row, true, List.of(), reset.token(), reset.expiresAt()));
        }
        return new ImportResult(preview.kind(), List.copyOf(outcomes));
    }

    private PreviewRow validateRow(
            ImportKind kind,
            int line,
            Map<String, String> values,
            Set<String> seenEmails,
            Set<String> seenNumbers) {
        String name = values.getOrDefault("name", "").strip();
        String email = normaliseEmail(values.getOrDefault("email", ""));
        String identifier =
                values.getOrDefault(
                                kind == ImportKind.STUDENT ? "registrationNumber" : "staffNumber",
                                "")
                        .strip();
        List<String> errors = new ArrayList<>();
        if (name.isBlank() || name.length() > 100)
            errors.add("Name is required (max 100 characters)");
        if (!validEmail(email)) errors.add("Enter a valid email address");
        else if (users.existsByEmail(email) || !seenEmails.add(email))
            errors.add("Email is already in use or duplicated in this file");
        if (identifier.isBlank() || identifier.length() > 100)
            errors.add("A number is required (max 100 characters)");
        else if (!seenNumbers.add(identifier.toLowerCase(Locale.ROOT)))
            errors.add("Number is duplicated in this file");
        else if (kind == ImportKind.STUDENT && users.existsStudentNumber(identifier))
            errors.add("Registration number is already in use");
        else if (kind == ImportKind.LECTURER && users.existsInstructorNumber(identifier))
            errors.add("Staff number is already in use");
        String department = values.getOrDefault("department", "").strip();
        if (!academicCatalogue.hasActiveDepartment(department))
            errors.add("Choose an active department");
        String phone = values.getOrDefault("phone", "").strip();
        if (phone.isBlank() || phone.length() > 50)
            errors.add("Phone is required (max 50 characters)");

        StudentData student = null;
        LecturerData lecturer = null;
        if (kind == ImportKind.STUDENT) {
            String programme = values.getOrDefault("programme", "").strip();
            OnboardingCatalogue.Programme matchingProgramme =
                    academicCatalogue.findActiveProgramme(department, programme);
            if (matchingProgramme == null) errors.add("Programme does not match the department");
            String ntaLevel = values.getOrDefault("ntaLevel", "").strip();
            if (matchingProgramme != null
                    && !onboarding.containsNtaLevel(matchingProgramme.award(), ntaLevel))
                errors.add("NTA level does not match the programme award");
            Integer year = null;
            if (matchingProgramme != null
                    && onboarding.containsNtaLevel(matchingProgramme.award(), ntaLevel))
                year = onboarding.yearOfStudy(ntaLevel);
            student = new StudentData(identifier, department, programme, ntaLevel, year, phone);
        } else {
            String title = values.getOrDefault("title", "").strip();
            if (!onboarding.containsTitle(title)) errors.add("Choose a valid lecturer title");
            lecturer = new LecturerData(identifier, department, title, phone);
        }
        return new PreviewRow(
                line, name, email, identifier, List.copyOf(errors), student, lecturer);
    }

    private User createUser(ImportKind kind, PreviewRow row) {
        byte[] randomPassword = new byte[32];
        RANDOM.nextBytes(randomPassword);
        String passwordHash =
                passwordEncoder.encode(
                        Base64.getUrlEncoder().withoutPadding().encodeToString(randomPassword));
        if (kind == ImportKind.STUDENT) {
            StudentData data = row.student();
            return new Student(
                    row.name(),
                    normaliseEmail(row.email()),
                    passwordHash,
                    data.registrationNumber(),
                    data.department(),
                    data.programme().substring(2),
                    data.ntaLevel(),
                    data.yearOfStudy(),
                    data.phone());
        }
        LecturerData data = row.lecturer();
        return new Instructor(
                row.name(),
                normaliseEmail(row.email()),
                passwordHash,
                data.staffNumber(),
                data.department(),
                data.title(),
                data.phone(),
                false);
    }

    private void requireAdmin(long actorId) {
        User actor = users.findById(actorId).orElseThrow();
        if (!(actor instanceof Admin admin) || !admin.isEnabled())
            throw new AccessDeniedException("Administrator access is required");
    }

    private static Map<String, String> mapRow(List<String> headers, List<String> record) {
        Map<String, String> values = new LinkedHashMap<>();
        for (int index = 0; index < headers.size(); index++)
            values.put(headers.get(index), index < record.size() ? record.get(index).strip() : "");
        return values;
    }

    private static List<String> normaliseHeaders(List<String> values) {
        List<String> result =
                values.stream().map(value -> value.replace("\uFEFF", "").strip()).toList();
        if (new HashSet<>(result).size() != result.size())
            throw new IllegalArgumentException("CSV column names must be unique");
        return result;
    }

    private static ImportKind parseKind(String value) {
        try {
            return ImportKind.valueOf(value.strip().toUpperCase(Locale.ROOT));
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Choose Student or Lecturer import");
        }
    }

    private static String normaliseEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static boolean validEmail(String email) {
        return email.length() <= 255 && email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    }

    private static List<List<String>> parseCsv(String input) {
        if (input == null || input.isBlank()) return List.of();
        String csv = input.replace("\uFEFF", "");
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int index = 0; index < csv.length(); index++) {
            char current = csv.charAt(index);
            if (quoted) {
                if (current == '"' && index + 1 < csv.length() && csv.charAt(index + 1) == '"') {
                    cell.append('"');
                    index++;
                } else if (current == '"') {
                    quoted = false;
                } else {
                    cell.append(current);
                }
            } else if (current == '"' && cell.isEmpty()) {
                quoted = true;
            } else if (current == ',') {
                row.add(cell.toString());
                cell.setLength(0);
            } else if (current == '\n' || current == '\r') {
                row.add(cell.toString());
                cell.setLength(0);
                rows.add(List.copyOf(row));
                row.clear();
                if (current == '\r' && index + 1 < csv.length() && csv.charAt(index + 1) == '\n')
                    index++;
            } else {
                cell.append(current);
            }
            if (rows.size() > MAX_ROWS + 1)
                throw new IllegalArgumentException(
                        "Import at most " + MAX_ROWS + " rows at a time");
        }
        if (quoted) throw new IllegalArgumentException("CSV contains an unclosed quoted field");
        if (!row.isEmpty() || !cell.isEmpty()) {
            row.add(cell.toString());
            rows.add(List.copyOf(row));
        }
        return rows;
    }

    public enum ImportKind {
        STUDENT,
        LECTURER
    }

    public record StudentData(
            String registrationNumber,
            String department,
            String programme,
            String ntaLevel,
            Integer yearOfStudy,
            String phone) {}

    public record LecturerData(String staffNumber, String department, String title, String phone) {}

    public record PreviewRow(
            int lineNumber,
            String name,
            String email,
            String identifier,
            List<String> errors,
            StudentData student,
            LecturerData lecturer) {
        public boolean valid() {
            return errors.isEmpty();
        }
    }

    public record ImportPreview(ImportKind kind, List<PreviewRow> rows) {
        public long validCount() {
            return rows.stream().filter(PreviewRow::valid).count();
        }

        public long invalidCount() {
            return rows.size() - validCount();
        }
    }

    public record ImportOutcome(
            PreviewRow row,
            boolean imported,
            List<String> errors,
            String resetToken,
            java.time.Instant expiresAt) {
        public ImportOutcome(PreviewRow row, boolean imported, List<String> errors) {
            this(row, imported, errors, null, null);
        }
    }

    public record ImportResult(ImportKind kind, List<ImportOutcome> rows) {
        public long importedCount() {
            return rows.stream().filter(ImportOutcome::imported).count();
        }

        public long rejectedCount() {
            return rows.size() - importedCount();
        }
    }
}
