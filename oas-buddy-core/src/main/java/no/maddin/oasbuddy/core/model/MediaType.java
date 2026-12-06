package no.maddin.oasbuddy.core.model;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;
import no.maddin.oasbuddy.core.document.JsonNodes;

/**
 * One entry of a {@link Content} map: its {@code schema} (and the 3.2 {@code itemSchema}), a single
 * {@code example}, and named
 * {@code examples}. OAS makes {@code example} and {@code examples} mutually exclusive; both are
 * editable here and a document using both is left for validation to report.
 */
public final class MediaType {

    private static final String EXAMPLE = "example";
    private static final String SCHEMA = "schema";
    private static final String ITEM_SCHEMA = "itemSchema";

    private final ObjectNode node;

    public MediaType(ObjectNode node) {
        this.node = node;
    }

    /** The schema, creating it if absent. */
    public Schema getSchema() {
        return new Schema(JsonNodes.objectChild(node, SCHEMA));
    }

    /** The schema if there is one, otherwise {@code null}. Reads only. */
    public Schema findSchema() {
        return JsonNodes.wrap(node.get(SCHEMA), Schema::new);
    }

    public void removeSchema() {
        node.remove(SCHEMA);
    }

    /**
     * The schema each item of a sequential media type follows (OAS 3.2, e.g. {@code application/jsonl}),
     * creating it if absent — directly after {@code schema} when there is one, so the two stay together.
     * A value that is not an object is replaced where it stands.
     */
    public Schema getItemSchema() {
        if (node.get(ITEM_SCHEMA) instanceof ObjectNode itemSchema) {
            return new Schema(itemSchema);
        }
        ObjectNode itemSchema = node.objectNode();
        if (node.has(ITEM_SCHEMA)) {
            node.set(ITEM_SCHEMA, itemSchema);
        } else {
            JsonNodes.setAfter(node, SCHEMA, ITEM_SCHEMA, itemSchema);
        }
        return new Schema(itemSchema);
    }

    /** The item schema if there is one, otherwise {@code null}. Reads only. */
    public Schema findItemSchema() {
        return JsonNodes.wrap(node.get(ITEM_SCHEMA), Schema::new);
    }

    public void removeItemSchema() {
        node.remove(ITEM_SCHEMA);
    }

    public JsonNode getExample() {
        return node.get(EXAMPLE);
    }

    /** {@code null} removes the key. */
    public void setExample(JsonNode example) {
        if (example == null) {
            node.remove(EXAMPLE);
        } else {
            node.set(EXAMPLE, example);
        }
    }

    /** The named {@code examples}, each inline or a reference to a component example. */
    public MediaTypeExamples getExamples() {
        return new MediaTypeExamples(node);
    }

    /** A description of the media type (OAS 3.2); {@code null} removes it. */
    public String getDescription() {
        return JsonNodes.text(node, "description");
    }

    public void setDescription(String description) {
        JsonNodes.setText(node, "description", description);
    }
}
