package no.maddin.oasbuddy.core.validation;

import com.fasterxml.jackson.core.JsonPointer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.model.HttpMethod;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reports a path template variable ({@code /pets/{id}}) that an operation does not declare as a
 * {@code path} parameter, neither on the operation nor on its path item. The spec requires one for
 * every variable.
 *
 * <p>A JSON Schema cannot express this; swagger-parser used to report it, and this check took over
 * when it was replaced. A parameter given as a local {@code $ref} counts when it resolves; one that
 * does not is {@code ReferenceCheck}'s to report, so it is not reported again here as undeclared.
 */
final class PathParameterCheck {

    private static final Pattern VARIABLE = Pattern.compile("\\{([^}/]+)}");
    private static final String PARAMETERS = "parameters";

    private PathParameterCheck() {
    }

    static List<ValidationMessage> check(JsonNode root, OasVersion version) {
        List<ValidationMessage> messages = new ArrayList<>();
        if (root.path("paths") instanceof ObjectNode paths) {
            for (Map.Entry<String, JsonNode> entry : paths.properties()) {
                if (entry.getValue() instanceof ObjectNode pathItem) {
                    checkPathItem(root, entry.getKey(), pathItem, messages);
                }
            }
        }
        return messages;
    }

    private static void checkPathItem(JsonNode root, String path, ObjectNode pathItem,
                                      List<ValidationMessage> messages) {
        Set<String> variables = variables(path);
        if (variables.isEmpty()) {
            return;
        }
        Set<String> pathLevel = new LinkedHashSet<>();
        boolean pathLevelUnresolved = declared(root, pathItem.path(PARAMETERS), pathLevel);
        for (HttpMethod method : HttpMethod.values()) {
            if (pathItem.get(method.fieldName()) instanceof ObjectNode operation) {
                Set<String> declared = new LinkedHashSet<>(pathLevel);
                boolean unresolved = declared(root, operation.path(PARAMETERS), declared) || pathLevelUnresolved;
                for (String variable : variables) {
                    if (!declared.contains(variable) && !unresolved) {
                        messages.add(new ValidationMessage(ValidationSeverity.ERROR,
                                "Path parameter '" + variable + "' is not declared (at "
                                        + method.name() + " " + path + ")"));
                    }
                }
            }
        }
    }

    private static Set<String> variables(String path) {
        Set<String> variables = new LinkedHashSet<>();
        Matcher matcher = VARIABLE.matcher(path);
        while (matcher.find()) {
            variables.add(matcher.group(1));
        }
        return variables;
    }

    /**
     * Adds the names of the {@code path} parameters in the list.
     *
     * @return true when a parameter is a reference that does not resolve, so what it declares is unknown
     */
    private static boolean declared(JsonNode root, JsonNode parameters, Set<String> names) {
        boolean unresolved = false;
        if (parameters instanceof ArrayNode list) {
            for (JsonNode parameter : list) {
                JsonNode resolved = resolve(root, parameter);
                if (resolved == null) {
                    unresolved = true;
                } else if ("path".equals(resolved.path("in").asText())) {
                    names.add(resolved.path("name").asText());
                }
            }
        }
        return unresolved;
    }

    /** The parameter itself, the one a local {@code $ref} points at, or null for one that does not resolve. */
    private static JsonNode resolve(JsonNode root, JsonNode parameter) {
        JsonNode ref = parameter.get("$ref");
        if (ref == null || !ref.isTextual()) {
            return parameter;
        }
        String text = ref.asText();
        if (!text.startsWith("#/")) {
            return null;
        }
        try {
            JsonNode target = root.at(JsonPointer.compile(URLDecoder.decode(text.substring(1), StandardCharsets.UTF_8)));
            return target.isMissingNode() ? null : target;
        } catch (IllegalArgumentException _) {
            return null;
        }
    }
}
