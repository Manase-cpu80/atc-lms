package tz.ac.atc.lms.admin;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.OnboardingCatalogue;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserRepository;

@Service
public class AcademicCatalogueService {
    private final AcademicReferenceRepository references;
    private final UserRepository users;
    private final OnboardingCatalogue onboarding;

    public AcademicCatalogueService(
            AcademicReferenceRepository references,
            UserRepository users,
            OnboardingCatalogue onboarding) {
        this.references = references;
        this.users = users;
        this.onboarding = onboarding;
    }

    @Transactional
    public void seedOnboardingCatalogue() {
        onboarding
                .departments()
                .forEach(
                        (department, programmes) -> {
                            saveIfMissing(
                                    new AcademicReference(
                                            AcademicReferenceKind.DEPARTMENT,
                                            department,
                                            null,
                                            null));
                            programmes.forEach(
                                    programme ->
                                            saveIfMissing(
                                                    new AcademicReference(
                                                            AcademicReferenceKind.PROGRAMME,
                                                            programme.name(),
                                                            department,
                                                            programme.award())));
                        });
    }

    @Transactional(readOnly = true)
    public Map<String, List<OnboardingCatalogue.Programme>> activeDepartments() {
        return references
                .findAllByKindAndArchivedFalseOrderByNameAsc(AcademicReferenceKind.DEPARTMENT)
                .stream()
                .collect(
                        java.util.stream.Collectors.toMap(
                                AcademicReference::getName,
                                department ->
                                        references
                                                .findAllByKindAndParentNameAndArchivedFalseOrderByNameAsc(
                                                        AcademicReferenceKind.PROGRAMME,
                                                        department.getName())
                                                .stream()
                                                .map(
                                                        programme ->
                                                                new OnboardingCatalogue.Programme(
                                                                        programme.getAward(),
                                                                        programme.getName()))
                                                .toList(),
                                (first, second) -> first,
                                java.util.LinkedHashMap::new));
    }

    @Transactional(readOnly = true)
    public List<String> activeDepartmentNames() {
        return references
                .findAllByKindAndArchivedFalseOrderByNameAsc(AcademicReferenceKind.DEPARTMENT)
                .stream()
                .map(AcademicReference::getName)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<String> activeProgrammeNames() {
        return references
                .findAllByKindAndArchivedFalseOrderByNameAsc(AcademicReferenceKind.PROGRAMME)
                .stream()
                .map(AcademicReference::getName)
                .distinct()
                .toList();
    }

    @Transactional(readOnly = true)
    public List<String> activeAcademicYears() {
        return references
                .findAllByKindAndArchivedFalseOrderByNameAsc(AcademicReferenceKind.ACADEMIC_YEAR)
                .stream()
                .map(AcademicReference::getName)
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean hasActiveProgramme(String name) {
        return references
                .findAllByKindAndArchivedFalseOrderByNameAsc(AcademicReferenceKind.PROGRAMME)
                .stream()
                .anyMatch(reference -> reference.getName().equals(name));
    }

    @Transactional(readOnly = true)
    public boolean hasActiveAcademicYear(String name) {
        return references
                .findByKindAndNameAndParentNameAndAward(
                        AcademicReferenceKind.ACADEMIC_YEAR, name, null, null)
                .filter(reference -> !reference.isArchived())
                .isPresent();
    }

    @Transactional(readOnly = true)
    public boolean hasActiveSemester(String year, int semesterNumber) {
        return references
                .findAllByKindAndParentNameAndArchivedFalseOrderByNameAsc(
                        AcademicReferenceKind.SEMESTER, year)
                .stream()
                .anyMatch(
                        reference -> Integer.toString(semesterNumber).equals(reference.getAward()));
    }

    @Transactional(readOnly = true)
    public boolean hasActiveDepartment(String name) {
        return references
                .findByKindAndNameAndParentNameAndAward(
                        AcademicReferenceKind.DEPARTMENT, name, null, null)
                .filter(reference -> !reference.isArchived())
                .isPresent();
    }

    @Transactional(readOnly = true)
    public OnboardingCatalogue.Programme findActiveProgramme(String department, String programme) {
        String selectedAward = null;
        String selectedName = programme;
        if (programme != null && programme.length() > 2 && programme.charAt(1) == '|') {
            selectedAward = programme.substring(0, 1);
            selectedName = programme.substring(2);
        }
        String award = selectedAward;
        String name = selectedName;
        return references
                .findAllByKindAndParentNameAndArchivedFalseOrderByNameAsc(
                        AcademicReferenceKind.PROGRAMME, department)
                .stream()
                .filter(reference -> reference.getName().equals(name))
                .filter(reference -> award == null || award.equals(reference.getAward()))
                .findFirst()
                .map(reference -> new OnboardingCatalogue.Programme(reference.getAward(), name))
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<AcademicReference> allReferences(AcademicReferenceKind kind) {
        return references.findAllByKindOrderByNameAsc(kind);
    }

    @Transactional
    public AcademicReference create(
            long actorId,
            AcademicReferenceKind kind,
            String name,
            String parentName,
            String award) {
        requireAdmin(actorId);
        String cleanName = required(name, "Name");
        String cleanParent = blankToNull(parentName);
        String cleanAward = blankToNull(award);
        validate(kind, cleanParent, cleanAward);
        if (references
                .findByKindAndNameAndParentNameAndAward(kind, cleanName, cleanParent, cleanAward)
                .isPresent())
            throw new IllegalArgumentException("This academic item already exists");
        return references.save(new AcademicReference(kind, cleanName, cleanParent, cleanAward));
    }

    @Transactional
    public void update(long actorId, long id, String name, String parentName, String award) {
        requireAdmin(actorId);
        AcademicReference reference = references.findById(id).orElseThrow();
        String cleanName = required(name, "Name");
        String cleanParent = blankToNull(parentName);
        String cleanAward = blankToNull(award);
        validate(reference.getKind(), cleanParent, cleanAward);
        if (references
                .findByKindAndNameAndParentNameAndAward(
                        reference.getKind(), cleanName, cleanParent, cleanAward)
                .filter(other -> !other.getId().equals(id))
                .isPresent())
            throw new IllegalArgumentException("This academic item already exists");
        if (reference.getKind() == AcademicReferenceKind.DEPARTMENT
                && !Objects.equals(reference.getName(), cleanName))
            references
                    .findAllByKindAndParentNameOrderByNameAsc(
                            AcademicReferenceKind.PROGRAMME, reference.getName())
                    .forEach(
                            programme ->
                                    programme.update(
                                            programme.getName(), cleanName, programme.getAward()));
        if (reference.getKind() == AcademicReferenceKind.ACADEMIC_YEAR
                && !Objects.equals(reference.getName(), cleanName))
            references
                    .findAllByKindAndParentNameOrderByNameAsc(
                            AcademicReferenceKind.SEMESTER, reference.getName())
                    .forEach(semester -> semester.update(semester.getName(), cleanName, null));
        reference.update(cleanName, cleanParent, cleanAward);
    }

    @Transactional
    public void setArchived(long actorId, long id, boolean archived) {
        requireAdmin(actorId);
        AcademicReference reference = references.findById(id).orElseThrow();
        if (archived) {
            reference.archive();
            AcademicReferenceKind childKind = childKind(reference.getKind());
            if (childKind != null)
                references
                        .findAllByKindAndParentNameOrderByNameAsc(childKind, reference.getName())
                        .forEach(AcademicReference::archive);
        } else {
            reference.restore();
        }
    }

    private void saveIfMissing(AcademicReference reference) {
        if (references
                .findByKindAndNameAndParentNameAndAward(
                        reference.getKind(),
                        reference.getName(),
                        reference.getParentName(),
                        reference.getAward())
                .isEmpty()) references.save(reference);
    }

    private void validate(AcademicReferenceKind kind, String parentName, String award) {
        if (kind == AcademicReferenceKind.PROGRAMME) {
            if (parentName == null || !hasActiveDepartment(parentName))
                throw new IllegalArgumentException("Choose an active department");
            if (!"D".equals(award) && !"B".equals(award))
                throw new IllegalArgumentException("Choose a valid programme award");
        } else if (kind == AcademicReferenceKind.SEMESTER) {
            if (parentName == null
                    || references
                            .findByKindAndNameAndParentNameAndAward(
                                    AcademicReferenceKind.ACADEMIC_YEAR, parentName, null, null)
                            .filter(year -> !year.isArchived())
                            .isEmpty())
                throw new IllegalArgumentException("Choose an active academic year");
            try {
                int number = Integer.parseInt(required(award, "Semester number"));
                if (number < 1 || number > 4)
                    throw new IllegalArgumentException("Semester number must be from 1 to 4");
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException("Semester number must be from 1 to 4");
            }
        } else if (parentName != null || award != null) {
            throw new IllegalArgumentException("This academic item does not use a parent or award");
        }
    }

    private Admin requireAdmin(long actorId) {
        User actor = users.findById(actorId).orElseThrow();
        if (!(actor instanceof Admin admin) || !admin.isEnabled())
            throw new AccessDeniedException("Administrator access is required");
        return admin;
    }

    private static AcademicReferenceKind childKind(AcademicReferenceKind kind) {
        return switch (kind) {
            case DEPARTMENT -> AcademicReferenceKind.PROGRAMME;
            case ACADEMIC_YEAR -> AcademicReferenceKind.SEMESTER;
            case PROGRAMME, SEMESTER -> null;
        };
    }

    private static String required(String value, String label) {
        String result = blankToNull(value);
        if (result == null) throw new IllegalArgumentException(label + " is required");
        if (result.length() > 150) throw new IllegalArgumentException(label + " is too long");
        return result;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
