package tz.ac.atc.lms.course;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import tz.ac.atc.lms.admin.AcademicCatalogueService;
import tz.ac.atc.lms.user.OnboardingCatalogue;

/** Applies the admin module list's course, study year, and semester filters. */
@Service
public class AdminModuleFilterService {
    private final CourseService courses;
    private final OnboardingCatalogue onboardingCatalogue;
    private final AcademicCatalogueService academicCatalogue;

    public AdminModuleFilterService(
            CourseService courses,
            OnboardingCatalogue onboardingCatalogue,
            AcademicCatalogueService academicCatalogue) {
        this.courses = courses;
        this.onboardingCatalogue = onboardingCatalogue;
        this.academicCatalogue = academicCatalogue;
    }

    public List<Course> filter(String course, Integer yearOfStudy, Integer semester) {
        return courses.allModules().stream()
                .filter(
                        module ->
                                course == null
                                        || course.isBlank()
                                        || course.equals(module.getProgramme()))
                .filter(module -> yearOfStudy == null || yearOfStudy.equals(yearOfStudy(module)))
                .filter(module -> semester == null || semester.equals(module.getSemester()))
                .toList();
    }

    public Page<Course> page(
            String search,
            String programme,
            Integer ntaLevel,
            Integer yearOfStudy,
            Integer semester,
            String assignment,
            int page,
            int size) {
        return courses.searchAdminModules(
                blankToNull(search),
                blankToNull(programme),
                ntaLevel,
                yearOfStudy,
                semester,
                "ASSIGNED".equals(assignment) || "UNASSIGNED".equals(assignment)
                        ? assignment
                        : null,
                PageRequest.of(
                        Math.max(page, 0),
                        Math.min(Math.max(size, 1), 50),
                        Sort.by("programme", "ntaLevel", "semester", "title")));
    }

    public List<String> availableCourses() {
        return academicCatalogue.activeProgrammeNames();
    }

    public List<String> availableAcademicYears() {
        return academicCatalogue.activeAcademicYears();
    }

    public List<Integer> availableNtaLevels() {
        return courses.availableNtaLevels();
    }

    public List<Integer> availableSemesters() {
        return courses.availableSemesters();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private Integer yearOfStudy(Course module) {
        Integer ntaLevel = module.getNtaLevel();
        Integer semester = module.getSemester();
        if (ntaLevel == null || semester == null) return null;

        String catalogueLevel =
                switch (ntaLevel) {
                    case 4, 5, 6, 8 -> ntaLevel.toString();
                    case 7 ->
                            switch (semester) {
                                case 1, 2 -> "7-1";
                                case 3, 4 -> "7-2";
                                default -> null;
                            };
                    default -> null;
                };
        if (catalogueLevel == null) return null;
        try {
            return onboardingCatalogue.yearOfStudy(catalogueLevel);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
