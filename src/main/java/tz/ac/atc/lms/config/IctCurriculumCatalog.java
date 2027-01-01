package tz.ac.atc.lms.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.config.YamlMapFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** Read-only typed access to the existing ICT curriculum catalogue. */
@Component
public class IctCurriculumCatalog {
    private final List<Module> modules;

    public IctCurriculumCatalog() {
        YamlMapFactoryBean factory = new YamlMapFactoryBean();
        factory.setResources(new ClassPathResource("modules/ict.yml"));
        Map<String, Object> catalogue = factory.getObject();
        if (catalogue == null) throw new IllegalStateException("Could not load modules/ict.yml");
        List<Module> parsed = new ArrayList<>();
        for (Object programmeValue : asList(catalogue.get("programmes"), "programmes")) {
            Map<String, Object> programme = asMap(programmeValue, "programme");
            String programmeName = asString(programme.get("name"), "programme name");
            for (Object semesterValue :
                    asList(programme.get("semesters"), programmeName + " semesters")) {
                Map<String, Object> semester = asMap(semesterValue, "semester");
                int ntaLevel = asInteger(semester.get("nta_level"), "NTA level");
                int semesterNumber = asInteger(semester.get("semester"), "semester number");
                for (Object moduleValue :
                        asList(semester.get("modules"), programmeName + " modules")) {
                    Map<String, Object> module = asMap(moduleValue, "module");
                    parsed.add(
                            new Module(
                                    programmeName,
                                    ntaLevel,
                                    semesterNumber,
                                    asString(module.get("name"), "module name"),
                                    optionalString(module.get("code")),
                                    optionalInteger(module.get("credits")),
                                    optionalInteger(module.get("page"))));
                }
            }
        }
        modules = List.copyOf(parsed);
    }

    public List<Module> modulesFor(String programme, int ntaLevel, int semester) {
        return modules.stream()
                .filter(
                        module ->
                                module.programme().equals(programme)
                                        && module.ntaLevel() == ntaLevel
                                        && module.semester() == semester)
                .toList();
    }

    public Module requireModule(String programme, int ntaLevel, int semester, String moduleName) {
        return modules.stream()
                .filter(
                        module ->
                                module.programme().equals(programme)
                                        && module.ntaLevel() == ntaLevel
                                        && module.semester() == semester
                                        && module.name().equals(moduleName))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Module is not in ict.yml"));
    }

    private static Map<String, Object> asMap(Object value, String field) {
        if (!(value instanceof Map<?, ?> map))
            throw new IllegalStateException("Invalid ICT catalogue entry: " + field);
        Map<String, Object> result = new LinkedHashMap<>();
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

    private static String optionalString(Object value) {
        return value == null ? null : asString(value, "module code");
    }

    private static Integer optionalInteger(Object value) {
        return value == null ? null : asInteger(value, "optional module number");
    }

    private static Integer asInteger(Object value, String field) {
        if (!(value instanceof Integer number))
            throw new IllegalStateException("Invalid ICT catalogue entry: " + field);
        return number;
    }

    public record Module(
            String programme,
            int ntaLevel,
            int semester,
            String name,
            String code,
            Integer credits,
            Integer prospectusPage) {}
}
