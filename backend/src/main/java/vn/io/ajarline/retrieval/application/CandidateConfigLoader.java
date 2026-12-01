package vn.io.ajarline.retrieval.application;

import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.MarkedYAMLException;
import org.yaml.snakeyaml.error.YAMLException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;
import vn.io.ajarline.retrieval.contract.ConfigChange;
import vn.io.ajarline.retrieval.model.RetrievalConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * Builds the config of the process. Without a candidate file it is the built-in set. With a
 * file, the values in the file replace the built-in values, and only an evaluation run may
 * have such a file. A wrong file stops the start, so no search runs on a half-checked config.
 */
@Component
class CandidateConfigLoader {

    static final String KEY = "ajarline.retrieval.candidate-file";

    private static final String PROFILE = "evaluation";
    private static final String VERSION_FIELD = "version";
    private static final String VERSION_PREFIX = "m1-cand-";

    // A duration is written as text such as PT720H, the same way a candidate file writes it.
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .disable(DateTimeFeature.WRITE_DURATIONS_AS_TIMESTAMPS)
            .build();

    private final CandidateOverride override;

    CandidateConfigLoader(CandidateProperties properties, Environment environment) {
        boolean evaluation = environment.acceptsProfiles(Profiles.of(PROFILE));
        this.override = load(properties.candidateFile(), evaluation);
    }

    CandidateOverride override() {
        return override;
    }

    private static CandidateOverride load(Path file, boolean evaluation) {
        RetrievalConfig builtIn = RetrievalConfig.current();
        if (file == null) {
            return new CandidateOverride(builtIn, List.of());
        }
        if (!evaluation) {
            throw new IllegalStateException(
                    KEY + " is allowed only in the profile " + PROFILE);
        }
        try {
            ObjectNode builtInTree = MAPPER.valueToTree(builtIn);
            ObjectNode candidate = MAPPER.valueToTree(read(file));
            requireVersion(candidate);

            ObjectNode merged = builtInTree.deepCopy();
            overlay(merged, candidate, "");
            RetrievalConfig config = build(merged);

            JsonNode configTree = MAPPER.valueToTree(config);
            return new CandidateOverride(config, changes(builtInTree, configTree));
        } catch (IllegalArgumentException problem) {
            throw new IllegalStateException(
                    KEY + " (" + file + "): " + problem.getMessage(), problem);
        }
    }

    private static Map<?, ?> read(Path file) {
        String text;
        try {
            text = Files.readString(file);
        } catch (IOException failure) {
            throw new IllegalArgumentException("the file cannot be read");
        }
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        Object root;
        try {
            root = new Yaml(new SafeConstructor(options)).load(text);
        } catch (MarkedYAMLException failure) {
            int line = failure.getProblemMark() == null
                    ? 0 : failure.getProblemMark().getLine() + 1;
            throw new IllegalArgumentException("is not valid YAML near line " + line);
        } catch (YAMLException failure) {
            throw new IllegalArgumentException("is not valid YAML");
        }
        if (root instanceof Map<?, ?> map
                && map.keySet().stream().allMatch(String.class::isInstance)) {
            return map;
        }
        throw new IllegalArgumentException("must be a mapping of names to values");
    }

    private static void requireVersion(ObjectNode candidate) {
        JsonNode version = candidate.get(VERSION_FIELD);
        if (version == null || !version.isString()
                || !version.asString().startsWith(VERSION_PREFIX)) {
            throw new IllegalArgumentException(
                    VERSION_FIELD + " is required and must start with " + VERSION_PREFIX);
        }
    }

    /**
     * Puts the values of the source into the target. A group such as ranking is merged by
     * name; any other value, a list included, is replaced as a whole.
     */
    private static void overlay(ObjectNode target, ObjectNode source, String prefix) {
        for (Map.Entry<String, JsonNode> entry : source.properties()) {
            String name = entry.getKey();
            String field = prefix + name;
            JsonNode current = target.get(name);
            JsonNode value = entry.getValue();
            if (current == null) {
                throw new IllegalArgumentException(field + " is not a known value");
            }
            if (current.isObject()) {
                if (!value.isObject()) {
                    throw new IllegalArgumentException(field + " must be a group of values");
                }
                overlay((ObjectNode) current, (ObjectNode) value, field + ".");
            } else {
                requireSameKind(field, current, value);
                target.set(name, value);
            }
        }
    }

    // A text such as "0.8" must not pass for a number, and 60.5 must not pass for a count.
    private static void requireSameKind(String field, JsonNode current, JsonNode value) {
        boolean same;
        if (current.isIntegralNumber()) {
            same = value.isIntegralNumber();
        } else if (current.isNumber()) {
            same = value.isNumber();
        } else if (current.isString()) {
            same = value.isString();
        } else if (current.isArray()) {
            same = value.isArray() && allMatch(value, JsonNode::isString);
        } else {
            same = false;
        }
        if (!same) {
            throw new IllegalArgumentException(field + " has a value of the wrong kind");
        }
    }

    private static boolean allMatch(JsonNode array, Predicate<JsonNode> test) {
        for (JsonNode item : array) {
            if (!test.test(item)) {
                return false;
            }
        }
        return true;
    }

    private static RetrievalConfig build(ObjectNode tree) {
        try {
            return MAPPER.treeToValue(tree, RetrievalConfig.class);
        } catch (JacksonException failure) {
            // The record checks its own values. Show that rule, not the library text around it.
            for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                if (cause instanceof IllegalArgumentException rule) {
                    throw new IllegalArgumentException(rule.getMessage());
                }
            }
            throw new IllegalArgumentException(failure.getMessage());
        }
    }

    private static List<ConfigChange> changes(JsonNode before, JsonNode after) {
        Map<String, String> from = flatten(before);
        List<ConfigChange> changes = new ArrayList<>();
        for (Map.Entry<String, String> entry : flatten(after).entrySet()) {
            String field = entry.getKey();
            if (!field.equals(VERSION_FIELD) && !entry.getValue().equals(from.get(field))) {
                changes.add(new ConfigChange(field, from.get(field), entry.getValue()));
            }
        }
        return changes;
    }

    // The map is sorted by field. A set is written in alphabetical order, so the same set
    // always gives the same text.
    private static Map<String, String> flatten(JsonNode tree) {
        Map<String, String> values = new TreeMap<>();
        flatten(tree, "", values);
        return values;
    }

    private static void flatten(JsonNode node, String prefix, Map<String, String> values) {
        if (node.isObject()) {
            for (Map.Entry<String, JsonNode> entry : node.properties()) {
                flatten(entry.getValue(), prefix + entry.getKey() + ".", values);
            }
            return;
        }
        String field = prefix.substring(0, prefix.length() - 1);
        if (node.isArray()) {
            List<String> items = new ArrayList<>();
            node.forEach(item -> items.add(item.asString()));
            Collections.sort(items);
            values.put(field, "[" + String.join(", ", items) + "]");
        } else {
            values.put(field, node.asString());
        }
    }
}
