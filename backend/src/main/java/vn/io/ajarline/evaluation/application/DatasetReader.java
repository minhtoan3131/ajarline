package vn.io.ajarline.evaluation.application;

import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.MarkedYAMLException;
import org.yaml.snakeyaml.error.YAMLException;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.evaluation.model.DatasetException;
import vn.io.ajarline.evaluation.model.EvaluationCase;
import vn.io.ajarline.evaluation.model.EvaluationDataset;
import vn.io.ajarline.evaluation.model.Judgment;
import vn.io.ajarline.evaluation.model.OrderingConstraint;
import vn.io.ajarline.evaluation.model.QueryFamily;
import vn.io.ajarline.evaluation.model.Relevance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Reads the dataset file. It checks the shape of the file. The rules of a case live in the
 * dataset types, so a wrong dataset cannot be built.
 */
@Component
public class DatasetReader {

    private static final Set<String> DATASET_FIELDS =
            Set.of("datasetRevision", "corpusChecksum", "cases");
    private static final Set<String> CASE_FIELDS = Set.of(
            "id", "query", "allowedResultTypes", "category",
            "judgments", "orderingConstraints", "expectNoResult", "holdout");
    private static final Set<String> JUDGMENT_FIELDS = Set.of("contentId", "relevance");
    private static final Set<String> ORDERING_FIELDS = Set.of("before", "after");

    public EvaluationDataset read(Path file) {
        String text;
        try {
            text = Files.readString(file);
        } catch (IOException failure) {
            throw new DatasetException(null, "file", "the dataset file cannot be read");
        }
        return parse(text);
    }

    EvaluationDataset parse(String yamlText) {
        Map<String, Object> root = asMap(load(yamlText), null, "dataset");
        rejectUnknown(root, DATASET_FIELDS, null);

        int revision = wholeNumber(root, "datasetRevision", null);
        String checksum = text(root, "corpusChecksum", null);
        List<EvaluationCase> cases = new ArrayList<>();
        for (Object item : list(root, "cases", null, true)) {
            cases.add(toCase(item));
        }
        return new EvaluationDataset(revision, checksum, cases);
    }

    private static EvaluationCase toCase(Object item) {
        Map<String, Object> map = asMap(item, null, "cases");
        String caseId = map.get("id") instanceof String value ? value : null;
        rejectUnknown(map, CASE_FIELDS, caseId);

        Set<ContentType> types = EnumSet.noneOf(ContentType.class);
        for (Object type : list(map, "allowedResultTypes", caseId, true)) {
            types.add(enumValue(ContentType.class, type, caseId, "allowedResultTypes"));
        }

        List<Judgment> judgments = new ArrayList<>();
        for (Object entry : list(map, "judgments", caseId, false)) {
            Map<String, Object> fields = asMap(entry, caseId, "judgments");
            rejectUnknown(fields, JUDGMENT_FIELDS, caseId);
            judgments.add(new Judgment(
                    uuid(fields, "contentId", caseId),
                    enumValue(Relevance.class, fields.get("relevance"), caseId, "relevance")));
        }

        List<OrderingConstraint> ordering = new ArrayList<>();
        for (Object entry : list(map, "orderingConstraints", caseId, false)) {
            Map<String, Object> fields = asMap(entry, caseId, "orderingConstraints");
            rejectUnknown(fields, ORDERING_FIELDS, caseId);
            ordering.add(new OrderingConstraint(
                    uuid(fields, "before", caseId),
                    uuid(fields, "after", caseId)));
        }

        String categoryId = text(map, "category", caseId);
        QueryFamily family = QueryFamily.fromId(categoryId).orElseThrow(
                () -> new DatasetException(caseId, "category", "is not a known category"));

        return new EvaluationCase(
                text(map, "id", caseId),
                text(map, "query", caseId),
                types,
                family,
                judgments,
                ordering,
                flag(map, "expectNoResult", caseId),
                flag(map, "holdout", caseId));
    }

    private static Object load(String yamlText) {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        Yaml yaml = new Yaml(new SafeConstructor(options));
        try {
            return yaml.load(yamlText);
        } catch (MarkedYAMLException failure) {
            int line = failure.getProblemMark() == null ? 0 : failure.getProblemMark().getLine() + 1;
            throw new DatasetException(null, "yaml", "is not valid YAML near line " + line);
        } catch (YAMLException failure) {
            throw new DatasetException(null, "yaml", "is not valid YAML");
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value, String caseId, String field) {
        if (value instanceof Map<?, ?> map) {
            for (Object key : map.keySet()) {
                if (!(key instanceof String)) {
                    throw new DatasetException(caseId, field, "has a key that is not text");
                }
            }
            return (Map<String, Object>) map;
        }
        throw new DatasetException(caseId, field, "must be a mapping");
    }

    private static void rejectUnknown(Map<String, Object> map, Set<String> known, String caseId) {
        map.keySet().stream()
                .filter(key -> !known.contains(key))
                .sorted()
                .findFirst()
                .ifPresent(key -> {
                    throw new DatasetException(caseId, key, "is not a known field");
                });
    }

    private static String text(Map<String, Object> map, String key, String caseId) {
        Object value = map.get(key);
        if (value == null) {
            throw new DatasetException(caseId, key, "is required");
        }
        if (value instanceof String string) {
            return string;
        }
        throw new DatasetException(caseId, key, "must be text. Put it in quotes");
    }

    private static int wholeNumber(Map<String, Object> map, String key, String caseId) {
        Object value = map.get(key);
        if (value == null) {
            throw new DatasetException(caseId, key, "is required");
        }
        if (value instanceof Integer number) {
            return number;
        }
        throw new DatasetException(caseId, key, "must be a whole number");
    }

    private static boolean flag(Map<String, Object> map, String key, String caseId) {
        Object value = map.get(key);
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean flag) {
            return flag;
        }
        throw new DatasetException(caseId, key, "must be true or false");
    }

    private static List<?> list(Map<String, Object> map, String key, String caseId,
                                boolean required) {
        Object value = map.get(key);
        if (value == null) {
            if (required) {
                throw new DatasetException(caseId, key, "is required");
            }
            return List.of();
        }
        if (value instanceof List<?> items) {
            return items;
        }
        throw new DatasetException(caseId, key, "must be a list");
    }

    private static UUID uuid(Map<String, Object> map, String key, String caseId) {
        try {
            return UUID.fromString(text(map, key, caseId));
        } catch (IllegalArgumentException invalid) {
            throw new DatasetException(caseId, key, "must be a UUID");
        }
    }

    private static <E extends Enum<E>> E enumValue(
            Class<E> type, Object value, String caseId, String field) {
        if (value == null) {
            throw new DatasetException(caseId, field, "is required");
        }
        if (value instanceof String name) {
            try {
                return Enum.valueOf(type, name);
            } catch (IllegalArgumentException unknown) {
                throw new DatasetException(caseId, field, "has the unknown value " + name);
            }
        }
        throw new DatasetException(caseId, field, "must be text");
    }
}
