package no.maddin.oasbuddy.core.validation;

import tools.jackson.core.JsonPointer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import no.maddin.oasbuddy.core.document.OasVersion;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reports a local {@code $ref} that points at nothing — what removing a still-referenced schema,
 * response or other component deliberately leaves behind for this panel to report.
 *
 * <p>A JSON Schema cannot check this, so the schema validation never reports it. Without this check
 * the removal dialogs' promise that the validation panel reports what they leave dangling would not
 * hold. It covers every kind of local reference, schema references included (swagger-parser, which
 * used to report those, is gone).
 *
 * <p>Only local references ({@code #/...}) are checked; external ones are out of scope for the MVP.
 * {@code example}, {@code default} and {@code enum} hold data rather than OAS objects, as does an
 * Example object's {@code value}, so a {@code $ref} key inside them is not a reference and is
 * skipped — the same distinction {@code ConstraintCheck} draws.
 */
final class ReferenceCheck {

    private static final String REF = "$ref";
    private static final String LOCATION_SEPARATOR = " → ";
    private static final String EXAMPLES = "examples";

    private ReferenceCheck() {
    }

    static List<ValidationMessage> check(JsonNode root, OasVersion version) {
        List<ValidationMessage> messages = new ArrayList<>();
        walk(root, root, new ArrayList<>(), messages);
        return messages;
    }

    private static void walk(JsonNode root, JsonNode node, List<String> location,
                             List<ValidationMessage> messages) {
        if (node instanceof ObjectNode object) {
            JsonNode ref = object.get(REF);
            if (ref != null && ref.isString()) {
                checkRef(root, ref.asString(""), location, messages);
                return;
            }
            for (Map.Entry<String, JsonNode> field : object.properties()) {
                if (isData(field.getKey(), location)) {
                    continue;
                }
                location.add(field.getKey());
                walk(root, field.getValue(), location, messages);
                location.removeLast();
            }
        } else if (node instanceof ArrayNode array) {
            for (int i = 0; i < array.size(); i++) {
                location.add("[" + i + "]");
                walk(root, array.get(i), location, messages);
                location.removeLast();
            }
        }
    }

    /** An Example object's {@code value} sits two levels below an {@code examples} map. */
    private static boolean isData(String field, List<String> location) {
        return Check.DATA_FIELDS.contains(field)
                || "value".equals(field) && location.size() >= 2
                        && EXAMPLES.equals(location.get(location.size() - 2));
    }

    private static void checkRef(JsonNode root, String ref, List<String> location,
                                 List<ValidationMessage> messages) {
        if (!ref.startsWith("#/")) {
            return;
        }
        if (!resolves(root, ref)) {
            messages.add(new ValidationMessage(ValidationSeverity.ERROR,
                    "Reference " + ref + " does not resolve (at " + String.join(LOCATION_SEPARATOR, location) + ")"));
        }
    }

    /** Whether a local reference ({@code #/...}) points at a node of this document. */
    static boolean resolves(JsonNode root, String ref) {
        try {
            String pointer = URLDecoder.decode(ref.substring(1), StandardCharsets.UTF_8);
            return !root.at(JsonPointer.compile(pointer)).isMissingNode();
        } catch (IllegalArgumentException _) {
            return false;
        }
    }
}
