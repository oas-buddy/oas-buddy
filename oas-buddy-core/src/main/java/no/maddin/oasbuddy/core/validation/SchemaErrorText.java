package no.maddin.oasbuddy.core.validation;

import com.fasterxml.jackson.core.JsonPointer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.MissingNode;
import no.maddin.oasbuddy.core.convert.Location;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Words the errors {@link SchemaErrors} kept for a person, located the way the rest of the panel
 * locates things ({@code GET /pets → parameters → [0] → in}, see {@link Location}).
 *
 * <p>Some wording needs the schema itself, which {@code schemaAt} looks up by an error's absolute
 * keyword location: the values an {@code enum} allows, the fields a {@code not} forbids together, the
 * fields a {@code oneOf} wants exactly one of. Errors for the same place are merged where that reads
 * better: every "not one of the allowed values" into one list of values, and alternative "required
 * field missing" errors into one "one of the fields … is required".
 */
final class SchemaErrorText {

    private static final Pattern QUOTED = Pattern.compile("'([^']*)'");
    private static final Pattern BRACKETED = Pattern.compile("\\[([^]]*)]");
    private static final Pattern NUMBER = Pattern.compile("(-?\\d+(?:\\.\\d+)?)\\s*$");
    private static final String AT = " (at ";
    private static final String REQUIRED = "required";
    private static final String QUOTE = "'";
    private static final Set<String> ANNOTATIONS = Set.of("description", "title", "$comment");

    private SchemaErrorText() {
    }

    /**
     * @param schemaAt the schema node (a {@code Map}, a {@code List}, …) at an absolute keyword
     *                 location, or null when it cannot be found
     */
    static List<String> messages(List<SchemaError> errors, JsonNode root, Function<String, Object> schemaAt) {
        Map<String, List<SchemaError>> merged = new LinkedHashMap<>();
        for (SchemaError error : errors) {
            merged.computeIfAbsent(mergeKey(error), key -> new ArrayList<>()).add(error);
        }
        Set<String> messages = new LinkedHashSet<>();
        for (List<SchemaError> group : merged.values()) {
            messages.add(message(group, root, schemaAt));
        }
        return List.copyOf(messages);
    }

    /** Errors with the same key become one message. */
    private static String mergeKey(SchemaError error) {
        if ("enum".equals(error.kind())) {
            return "enum " + error.instance();
        }
        if (REQUIRED.equals(error.kind()) && error.alternative()) {
            return "one-of " + error.instance();
        }
        return "single " + System.identityHashCode(error);
    }

    private static String message(List<SchemaError> group, JsonNode root, Function<String, Object> schemaAt) {
        SchemaError error = group.getFirst();
        String at = AT + location(error.instance(), root) + ")";
        return switch (error.kind()) {
            case "enum" -> enumMessage(group, root, schemaAt);
            case REQUIRED -> group.size() > 1
                    ? "One of the fields " + quotedList(group.stream().map(e -> quoted(e.text())).toList(), "or")
                            + " is required" + at
                    : "Required field '" + quoted(error.text()) + "' is missing" + at;
            case "false" -> notAllowed(error.instance(), root);
            case "type" -> "Expected a value of type " + bracketed(error.text()) + ", but is "
                    + valueAt(root, error.instance()) + at;
            case "minimum" -> "Must be at least " + number(error.text()) + ", but is " + valueAt(root, error.instance()) + at;
            case "minLength" -> "Must be at least " + number(error.text()) + " characters long" + at;
            case "minItems", "minProperties" -> "Must have at least " + number(error.text()) + " entries" + at;
            case "uniqueItems" -> "The entries must be unique" + at;
            case "not" -> notMessage(error, schemaAt) + at;
            case "oneOf" -> oneOfMessage(error, schemaAt) + at;
            default -> capitalize(error.text()) + at;
        };
    }

    private static String notAllowed(String instance, JsonNode root) {
        List<String> tokens = SchemaError.pointerTokens(instance);
        if (tokens.isEmpty()) {
            return "The document is not allowed here";
        }
        String parent = instance.substring(0, instance.lastIndexOf('/'));
        return "Field '" + tokens.getLast() + "' is not allowed here" + AT + location(parent, root) + ")";
    }

    private static String enumMessage(List<SchemaError> group, JsonNode root, Function<String, Object> schemaAt) {
        String instance = group.getFirst().instance();
        Set<String> values = new LinkedHashSet<>();
        for (SchemaError error : group) {
            if (schemaAt.apply(error.absoluteKeyword()) instanceof Collection<?> allowed) {
                allowed.forEach(value -> values.add(String.valueOf(value)));
            }
        }
        String expected = values.isEmpty() ? "" : "; expected one of: " + String.join(", ", values);
        return capitalize(valueAt(root, instance)) + " is not allowed" + AT + location(instance, root) + ")" + expected;
    }

    /** A {@code not} that forbids a set of fields together: what OAS uses for mutually exclusive fields. */
    private static String notMessage(SchemaError error, Function<String, Object> schemaAt) {
        List<String> fields = requiredFields(schemaAt.apply(error.absoluteKeyword()));
        return fields.size() > 1
                ? "Fields " + quotedList(fields, "and") + " must not be used together"
                : "This value is not allowed here";
    }

    /** A {@code oneOf} reported on its own: more than one branch matched. */
    private static String oneOfMessage(SchemaError error, Function<String, Object> schemaAt) {
        List<String> fields = new ArrayList<>();
        if (schemaAt.apply(error.absoluteKeyword()) instanceof List<?> branches) {
            for (Object branch : branches) {
                List<String> required = requiredFields(branch);
                if (required.size() != 1) {
                    return "The value matches more than one of the forms allowed here";
                }
                fields.add(required.getFirst());
            }
        }
        return fields.size() > 1
                ? "Exactly one of the fields " + quotedList(fields, "or") + " may be set"
                : "The value matches more than one of the forms allowed here";
    }

    /**
     * The fields of a schema that says nothing but {@code required: [...]} (annotations such as a
     * {@code description} aside); empty for any other.
     */
    private static List<String> requiredFields(Object schema) {
        if (schema instanceof Map<?, ?> map && map.get(REQUIRED) instanceof List<?> fields
                && ANNOTATIONS.containsAll(map.keySet().stream().filter(key -> !REQUIRED.equals(key)).toList())) {
            return fields.stream().map(String::valueOf).toList();
        }
        return List.of();
    }

    /** The JSON Pointer as the panel's arrow path, with array positions written {@code [0]}. */
    static String location(String instance, JsonNode root) {
        List<String> segments = new ArrayList<>();
        JsonNode node = root;
        for (String token : SchemaError.pointerTokens(instance)) {
            segments.add(node.isArray() ? "[" + token + "]" : token);
            node = node.isArray() ? node.path(parseIndex(token)) : node.path(token);
        }
        return Location.render(segments);
    }

    private static int parseIndex(String token) {
        try {
            return Integer.parseInt(token);
        } catch (NumberFormatException _) {
            return -1;
        }
    }

    /** The value at a place, as it reads in the file: {@code 'body'}, {@code 5}, or "an object". */
    private static String valueAt(JsonNode root, String instance) {
        JsonNode node;
        try {
            node = root.at(JsonPointer.compile(instance));
        } catch (IllegalArgumentException _) {
            node = MissingNode.getInstance();
        }
        if (node.isTextual()) {
            return QUOTE + node.asText() + QUOTE;
        }
        if (node.isObject()) {
            return "an object";
        }
        if (node.isArray()) {
            return "a list";
        }
        return node.isMissingNode() ? "this value" : node.toString();
    }

    private static String quotedList(List<String> fields, String conjunction) {
        List<String> quoted = fields.stream().map(field -> QUOTE + field + QUOTE).toList();
        if (quoted.size() < 2) {
            return String.join("", quoted);
        }
        return String.join(", ", quoted.subList(0, quoted.size() - 1)) + " " + conjunction + " " + quoted.getLast();
    }

    private static String quoted(String text) {
        Matcher matcher = QUOTED.matcher(text);
        return matcher.find() ? matcher.group(1) : text;
    }

    private static String bracketed(String text) {
        Matcher matcher = BRACKETED.matcher(text);
        if (!matcher.find()) {
            return text;
        }
        List<String> types = new ArrayList<>();
        for (String type : matcher.group(1).split(",")) {
            types.add("array".equals(type.strip()) ? "list" : type.strip());
        }
        return String.join(" or ", types);
    }

    private static String number(String text) {
        Matcher matcher = NUMBER.matcher(text);
        return matcher.find() ? matcher.group(1) : text;
    }

    private static String capitalize(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
