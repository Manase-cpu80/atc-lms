package tz.ac.atc.lms.course;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.config.YamlMapFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** Read-only module list from the ICT prospectus catalogue. */
@Component
public class IctCurriculumCatalogue implements InitializingBean {
    private Map<String, List<Module>> programmes;

    @Override
    public void afterPropertiesSet() {
        YamlMapFactoryBean factory = new YamlMapFactoryBean();
        factory.setResources(new ClassPathResource("modules/ict.yml"));
        Map<String, Object> root = factory.getObject();
        if (root == null) throw new IllegalStateException("Could not load modules/ict.yml");

        Map<String, List<Module>> parsed = new LinkedHashMap<>();
        for (Object programmeValue : asList(root.get("programmes"), "programmes")) {
            Map<String, Object> programme = asMap(programmeValue, "programme");
            String programmeName = asString(programme.get("name"), "programme name");
            List<Module> modules = new ArrayList<>();
            for (Object semesterValue : asList(programme.get("semesters"), "semesters")) {
                Map<String, Object> semester = asMap(semesterValue, "semester");
                Integer ntaLevel = asInteger(semester.get("nta_level"), "NTA level");
                Integer semesterNumber = asInteger(semester.get("semester"), "semester number");
                for (Object moduleValue : asList(semester.get("modules"), "modules")) {
                    Map<String, Object> module = asMap(moduleValue, "module");
                    modules.add(
                            new Module(
                                    programmeName,
                                    ntaLevel,
                                    semesterNumber,
                                    optionalString(module.get("code")),
                                    asString(module.get("name"), "module name")));
                }
            }
            parsed.put(programmeName, List.copyOf(modules));
        }
        programmes = java.util.Collections.unmodifiableMap(parsed);
    }

    public List<Module> modules(String programme, int ntaLevel, List<Integer> semesters) {
        return programmes.getOrDefault(programme, List.of()).stream()
                .filter(module -> module.ntaLevel() == ntaLevel)
                .filter(module -> semesters.contains(module.semester()))
                .toList();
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

    private static Integer asInteger(Object value, String field) {
        if (!(value instanceof Integer number))
            throw new IllegalStateException("Invalid ICT catalogue entry: " + field);
        return number;
    }

    public record Module(String programme, int ntaLevel, int semester, String code, String name) {}
}
