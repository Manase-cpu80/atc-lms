package tz.ac.atc.lms.user;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.config.YamlMapFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class OnboardingCatalogue implements InitializingBean {
    private Map<String, List<Programme>> departments;
    private List<String> lecturerTitles;
    private Map<String, Map<String, Integer>> awardLevels;

    @Override
    public void afterPropertiesSet() {
        YamlMapFactoryBean factory = new YamlMapFactoryBean();
        factory.setResources(new ClassPathResource("catalogue.yml"));
        Map<String, Object> root = factory.getObject();
        if (root == null) throw new IllegalStateException("Could not load catalogue.yml");

        Map<String, Object> rawDepartments = asMap(root.get("departments"), "departments");
        Map<String, List<Programme>> parsedDepartments = new LinkedHashMap<>();
        rawDepartments.forEach(
                (department, value) -> {
                    Map<String, Object> details = asMap(value, department);
                    List<?> programmes =
                            asList(details.get("programmes"), department + " programmes");
                    List<Programme> parsed = new ArrayList<>();
                    for (Object programme : programmes) {
                        Map<String, Object> entry = asMap(programme, "programme");
                        parsed.add(
                                new Programme(
                                        asString(entry.get("award"), "programme award"),
                                        asString(entry.get("name"), "programme name")));
                    }
                    parsedDepartments.put(department, List.copyOf(parsed));
                });
        departments = java.util.Collections.unmodifiableMap(parsedDepartments);
        lecturerTitles =
                asList(root.get("lecturerTitles"), "lecturerTitles").stream()
                        .map(value -> asString(value, "lecturer title"))
                        .toList();
        Map<String, Map<String, Integer>> parsedAwardLevels = new LinkedHashMap<>();
        asMap(root.get("awards"), "awards")
                .forEach(
                        (award, value) -> {
                            Map<String, Object> details = asMap(value, award);
                            Map<String, Integer> levels = new LinkedHashMap<>();
                            asMap(details.get("ntaLevels"), award + " NTA levels")
                                    .forEach(
                                            (level, year) ->
                                                    levels.put(
                                                            level,
                                                            asInteger(year, "NTA study year")));
                            parsedAwardLevels.put(
                                    award, java.util.Collections.unmodifiableMap(levels));
                        });
        awardLevels = java.util.Collections.unmodifiableMap(parsedAwardLevels);
    }

    public Map<String, List<Programme>> departments() {
        return departments;
    }

    public List<String> departmentNames() {
        return List.copyOf(departments.keySet());
    }

    public List<String> lecturerTitles() {
        return lecturerTitles;
    }

    public List<NtaLevel> ntaLevels() {
        return awardLevels.entrySet().stream()
                .flatMap(
                        award ->
                                award.getValue().keySet().stream()
                                        .map(level -> new NtaLevel(award.getKey(), level)))
                .toList();
    }

    public Programme findProgramme(String department, String programme) {
        List<Programme> available = departments.get(department);
        if (available == null) return null;
        return available.stream()
                .filter(item -> (item.award() + "|" + item.name()).equals(programme))
                .findFirst()
                .orElse(null);
    }

    public boolean containsDepartment(String department) {
        return departments.containsKey(department);
    }

    public boolean containsTitle(String title) {
        return lecturerTitles.contains(title);
    }

    public boolean containsNtaLevel(String award, String level) {
        return awardLevels.containsKey(award) && awardLevels.get(award).containsKey(level);
    }

    public int yearOfStudy(String ntaLevel) {
        return awardLevels.values().stream()
                .map(levels -> levels.get(ntaLevel))
                .filter(java.util.Objects::nonNull)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Choose a valid NTA level"));
    }

    private static Map<String, Object> asMap(Object value, String field) {
        if (!(value instanceof Map<?, ?> map))
            throw new IllegalStateException("Invalid catalogue entry: " + field);
        Map<String, Object> result = new LinkedHashMap<>();
        map.forEach(
                (key, entry) -> {
                    if (!(key instanceof String stringKey))
                        throw new IllegalStateException("Invalid catalogue key: " + field);
                    result.put(stringKey, entry);
                });
        return result;
    }

    private static List<?> asList(Object value, String field) {
        if (!(value instanceof List<?> list))
            throw new IllegalStateException("Invalid catalogue entry: " + field);
        return list;
    }

    private static String asString(Object value, String field) {
        if (!(value instanceof String text))
            throw new IllegalStateException("Invalid catalogue entry: " + field);
        return text;
    }

    private static Integer asInteger(Object value, String field) {
        if (!(value instanceof Integer number))
            throw new IllegalStateException("Invalid catalogue entry: " + field);
        return number;
    }

    public record Programme(String award, String name) {}

    public record NtaLevel(String award, String value) {}
}
