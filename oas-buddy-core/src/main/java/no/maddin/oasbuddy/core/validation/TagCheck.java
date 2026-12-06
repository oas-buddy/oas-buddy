package no.maddin.oasbuddy.core.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.model.HttpMethod;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Checks the tag problems a JSON Schema cannot express.
 *
 * <p>A duplicate name in the root list is an error: the spec requires each name to be unique. The
 * 3.0 schema's {@code uniqueItems} only catches entries that are identical as a whole, and the 3.1 and
 * 3.2 schemas do not check it at all, so it is reported here, by name, for every version, and
 * {@code SchemaErrors} drops the schema's own report.
 *
 * <p>An operation naming an undefined tag is not rewritten on load — see {@code core.model.Tags} —
 * so this is where it gets reported instead, at {@link ValidationSeverity#WARNING}: OAS does not
 * actually require a tag an operation uses to be declared at the root, unlike a duplicate root name,
 * which is a real spec violation and stays an error.
 */
final class TagCheck {

    private TagCheck() {
    }

    /** Root {@code tags} and operation {@code tags} have the same shape in every version. */
    static List<ValidationMessage> check(JsonNode root, OasVersion version) {
        List<ValidationMessage> messages = new ArrayList<>();
        Set<String> defined = definedNames(root, messages);
        if (root.path("paths") instanceof ObjectNode paths) {
            for (Map.Entry<String, JsonNode> pathEntry : paths.properties()) {
                checkPathItem(pathEntry.getKey(), pathEntry.getValue(), defined, messages);
            }
        }
        return messages;
    }

    /** The names the root list declares; a name declared twice is reported once, as an error. */
    private static Set<String> definedNames(JsonNode root, List<ValidationMessage> messages) {
        Set<String> defined = new HashSet<>();
        Set<String> reported = new HashSet<>();
        if (root.path("tags") instanceof ArrayNode tags) {
            for (JsonNode tag : tags) {
                String name = tag.path("name").asText(null);
                if (name != null && !defined.add(name) && reported.add(name)) {
                    messages.add(new ValidationMessage(ValidationSeverity.ERROR,
                            "Tag \"" + name + "\" is declared more than once (at tags)"));
                }
            }
        }
        return defined;
    }

    private static void checkPathItem(String path, JsonNode pathItem, Set<String> defined,
                                      List<ValidationMessage> messages) {
        if (!(pathItem instanceof ObjectNode pathItemNode)) {
            return;
        }
        for (HttpMethod method : HttpMethod.values()) {
            if (pathItemNode.get(method.fieldName()) instanceof ObjectNode operation
                    && operation.get("tags") instanceof ArrayNode tags) {
                for (JsonNode tagNode : tags) {
                    String tag = tagNode.asText(null);
                    if (tag != null && !defined.contains(tag)) {
                        messages.add(warning(method.name() + " " + path
                                + " uses undefined tag \"" + tag + "\"."));
                    }
                }
            }
        }
    }

    private static ValidationMessage warning(String message) {
        return new ValidationMessage(ValidationSeverity.WARNING, message);
    }
}
