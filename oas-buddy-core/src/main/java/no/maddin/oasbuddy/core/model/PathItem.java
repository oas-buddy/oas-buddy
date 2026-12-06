package no.maddin.oasbuddy.core.model;

import tools.jackson.databind.node.ObjectNode;
import no.maddin.oasbuddy.core.document.JsonNodes;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

public final class PathItem {

    private final ObjectNode node;

    public PathItem(ObjectNode node) {
        this.node = node;
    }

    public String getSummary() {
        return JsonNodes.text(node, "summary");
    }

    public void setSummary(String summary) {
        JsonNodes.setText(node, "summary", summary);
    }

    public String getDescription() {
        return JsonNodes.text(node, "description");
    }

    public void setDescription(String description) {
        JsonNodes.setText(node, "description", description);
    }

    /** Parameters declared once for the path, applying to every operation on it. */
    public Parameters getParameters() {
        return new Parameters(node);
    }

    /** This item's own server override; absent inherits the document servers. See {@link Servers}. */
    public Servers getServers() {
        return new Servers(node);
    }

    public Map<HttpMethod, Operation> getOperations() {
        Map<HttpMethod, Operation> operations = new EnumMap<>(HttpMethod.class);
        for (HttpMethod method : HttpMethod.values()) {
            var existing = node.get(method.fieldName());
            if (existing instanceof ObjectNode objectNode) {
                operations.put(method, new Operation(objectNode));
            }
        }
        return operations;
    }

    /** OAS 3.2's custom methods. */
    public AdditionalOperations getAdditionalOperations() {
        return new AdditionalOperations(node);
    }

    /**
     * Every operation: the fixed fields in {@link HttpMethod} order, then the custom methods in
     * document order. What anything asking "which operations are there" should iterate.
     */
    public Map<OperationMethod, Operation> allOperations() {
        Map<OperationMethod, Operation> operations = new LinkedHashMap<>();
        getOperations().forEach((method, operation) -> operations.put(OperationMethod.of(method), operation));
        AdditionalOperations additional = getAdditionalOperations();
        for (String name : additional.names()) {
            Operation operation = additional.get(name);
            if (operation != null) {
                operations.put(OperationMethod.additional(name), operation);
            }
        }
        return operations;
    }

    public void removeOperation(OperationMethod method) {
        if (method.isAdditional()) {
            getAdditionalOperations().remove(method.custom());
        } else {
            removeOperation(method.standard());
        }
    }

    public Operation getOperation(HttpMethod method) {
        var existing = node.get(method.fieldName());
        return JsonNodes.wrap(existing, Operation::new);
    }

    public Operation addOperation(HttpMethod method) {
        return new Operation(JsonNodes.objectChild(node, method.fieldName()));
    }

    public void removeOperation(HttpMethod method) {
        node.remove(method.fieldName());
    }
}
