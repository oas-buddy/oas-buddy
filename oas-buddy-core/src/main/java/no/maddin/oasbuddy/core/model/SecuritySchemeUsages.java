package no.maddin.oasbuddy.core.model;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import no.maddin.oasbuddy.core.document.OasDocument;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

/**
 * Finds the {@code security} requirements that name a scheme, so a caller can tell the user what a
 * removal would leave dangling.
 *
 * <p>The counterpart to {@link SchemaReferences}, but schemes are referenced by bare name rather
 * than by {@code $ref}: a requirement is an entry in a {@code security} array whose field name is
 * the scheme's. That is why the search keys on the enclosing {@code security} array rather than on
 * the name alone — a schema property or a response header that happens to share the name is not a
 * usage, and reporting it would teach the user to ignore the dialog.
 *
 * <p>From OAS 3.2 a requirement may name the scheme by URI ({@code #/components/securitySchemes/ApiKey})
 * instead; keys are matched through {@link SecuritySchemes#resolve}, so that counts too.
 *
 * <p>Like {@link SchemaReferences} this walks the raw tree, because a {@code security} requirement
 * can sit at the document root, on any operation, and in documents using features the facade does
 * not expose.
 */
public final class SecuritySchemeUsages {

    private static final String SECURITY_FIELD = "security";
    private static final String LOCATION_SEPARATOR = " → ";

    private SecuritySchemeUsages() {
    }

    /**
     * @return the requirements naming {@code schemeName}, in document order, each rendered as a
     *         readable path such as {@code paths → /pets → get → security → [0]}. Empty if nothing
     *         requires the scheme.
     */
    public static List<String> find(OasDocument document, String schemeName) {
        List<String> usages = new ArrayList<>();
        Usage usage = new Usage(schemeName, document.getComponents().getSecuritySchemes().names());
        collect(document.getRoot(), usage, new ArrayDeque<>(), usages);
        return usages;
    }

    /** The scheme looked for, and the declared names a key is resolved against. */
    private record Usage(String schemeName, Collection<String> declared) {

        boolean isNamedBy(ObjectNode requirement) {
            for (String key : requirement.propertyNames()) {
                if (schemeName.equals(SecuritySchemes.resolve(key, declared))) {
                    return true;
                }
            }
            return false;
        }
    }

    private static void collect(JsonNode node, Usage usage, Deque<String> location, List<String> usages) {
        if (node instanceof ObjectNode objectNode) {
            Iterator<String> fields = objectNode.propertyNames().iterator();
            while (fields.hasNext()) {
                String field = fields.next();
                location.addLast(field);
                if (SECURITY_FIELD.equals(field) && objectNode.get(field) instanceof ArrayNode requirements) {
                    collectRequirements(requirements, usage, location, usages);
                } else {
                    collect(objectNode.get(field), usage, location, usages);
                }
                location.removeLast();
            }
        } else if (node instanceof ArrayNode arrayNode) {
            int index = 0;
            for (JsonNode element : arrayNode) {
                location.addLast("[" + index++ + "]");
                collect(element, usage, location, usages);
                location.removeLast();
            }
        }
    }

    private static void collectRequirements(ArrayNode requirements, Usage usage,
                                            Deque<String> location, List<String> usages) {
        int index = 0;
        for (JsonNode requirement : requirements) {
            if (requirement instanceof ObjectNode objectNode && usage.isNamedBy(objectNode)) {
                location.addLast("[" + index + "]");
                usages.add(String.join(LOCATION_SEPARATOR, location));
                location.removeLast();
            }
            index++;
        }
    }
}
