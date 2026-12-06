package no.maddin.oasbuddy.core.model;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Every operation of a raw path item node — the fixed fields, {@code query} included, then OAS 3.2's
 * {@code additionalOperations} — for the checks, which work on the tree rather than the facade.
 * {@link PathItem#allOperations()} is the facade's counterpart; both list in the same order.
 */
public final class OperationNodes {

    /**
     * @param method   as people name it: {@code GET}, or a custom name as written
     * @param segments the field names leading from the path item to the operation
     * @param node     the operation
     */
    public record OperationNode(String method, List<String> segments, ObjectNode node) {
    }

    private OperationNodes() {
    }

    public static List<OperationNode> of(JsonNode pathItem) {
        List<OperationNode> operations = new ArrayList<>();
        for (HttpMethod method : HttpMethod.values()) {
            if (pathItem.path(method.fieldName()) instanceof ObjectNode operation) {
                operations.add(new OperationNode(method.name(), List.of(method.fieldName()), operation));
            }
        }
        if (pathItem.path(AdditionalOperations.FIELD) instanceof ObjectNode additional) {
            for (Map.Entry<String, JsonNode> entry : additional.properties()) {
                if (entry.getValue() instanceof ObjectNode operation) {
                    operations.add(new OperationNode(entry.getKey(),
                            List.of(AdditionalOperations.FIELD, entry.getKey()), operation));
                }
            }
        }
        return operations;
    }
}
