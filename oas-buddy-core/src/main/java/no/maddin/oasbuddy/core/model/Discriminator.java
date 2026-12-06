package no.maddin.oasbuddy.core.model;

import no.maddin.oasbuddy.core.document.JsonNodes;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.List;

/**
 * The {@code discriminator} of a Schema Object: {@code propertyName}, the {@code mapping} from a
 * property value to a schema, and from OAS 3.2 {@code defaultMapping}.
 *
 * <p>It takes the parent schema node, so a read never adds the key. When the last field goes, the
 * key goes too. An {@code x-} extension inside counts as content. A {@code discriminator} that is
 * not an object reads as empty and is not {@link #isEditable() editable}: the editor does not
 * rewrite what it cannot show.
 *
 * <p>A mapping target is a schema name or a URI reference such as
 * {@code #/components/schemas/Dog}. This class keeps the text as written.
 */
public final class Discriminator {

    public static final String FIELD = "discriminator";
    public static final String DEFAULT_MAPPING = "defaultMapping";

    private static final String PROPERTY_NAME = "propertyName";
    private static final String MAPPING = "mapping";

    private final ObjectNode parent;

    Discriminator(ObjectNode parent) {
        this.parent = parent;
    }

    /** {@code false} when the key holds something other than an object. */
    public boolean isEditable() {
        JsonNode existing = parent.get(FIELD);
        return existing == null || existing instanceof ObjectNode;
    }

    /** Whether the key is in the file. */
    public boolean isDeclared() {
        return parent.has(FIELD);
    }

    public String getPropertyName() {
        return text(PROPERTY_NAME);
    }

    /** A blank or {@code null} value removes the field. */
    public void setPropertyName(String propertyName) {
        setText(PROPERTY_NAME, propertyName);
    }

    /** OAS 3.2: the schema for a value that no mapping names. */
    public String getDefaultMapping() {
        return text(DEFAULT_MAPPING);
    }

    /** A blank or {@code null} value removes the field. */
    public void setDefaultMapping(String target) {
        setText(DEFAULT_MAPPING, target);
    }

    /** The mapped values, in document order. */
    public List<String> mappingValues() {
        return JsonNodes.fieldNames(mapping());
    }

    /** The target of a value, or {@code null}. */
    public String getMapping(String value) {
        ObjectNode mapping = mapping();
        return mapping == null ? null : JsonNodes.text(mapping, value);
    }

    /** Adds a value or changes its target. An existing value keeps its position. */
    public void putMapping(String value, String target) {
        ObjectNode discriminator = create();
        if (discriminator != null) {
            JsonNodes.objectChild(discriminator, MAPPING).put(value, target == null ? "" : target);
        }
    }

    public void removeMapping(String value) {
        ObjectNode mapping = mapping();
        if (mapping != null) {
            mapping.remove(value);
            if (mapping.isEmpty()) {
                discriminator().remove(MAPPING);
            }
            removeIfEmpty();
        }
    }

    /** In place, so the file keeps its order. {@code false} means refused; see {@link JsonNodes#renameField}. */
    public boolean renameMapping(String from, String to) {
        ObjectNode mapping = mapping();
        return mapping != null && JsonNodes.renameField(mapping, from, to);
    }

    private String text(String field) {
        ObjectNode discriminator = discriminator();
        return discriminator == null ? null : JsonNodes.text(discriminator, field);
    }

    private void setText(String field, String value) {
        String text = value == null || value.isBlank() ? null : value;
        if (text == null) {
            ObjectNode discriminator = discriminator();
            if (discriminator != null) {
                discriminator.remove(field);
                removeIfEmpty();
            }
            return;
        }
        ObjectNode discriminator = create();
        if (discriminator != null) {
            discriminator.put(field, text);
        }
    }

    private ObjectNode discriminator() {
        return JsonNodes.objectOrNull(parent.get(FIELD));
    }

    private ObjectNode mapping() {
        ObjectNode discriminator = discriminator();
        return discriminator == null ? null : JsonNodes.objectOrNull(discriminator.get(MAPPING));
    }

    /** The object, added if need be; {@code null} when the key holds something else. */
    private ObjectNode create() {
        return isEditable() ? JsonNodes.objectChild(parent, FIELD) : null;
    }

    private void removeIfEmpty() {
        ObjectNode discriminator = discriminator();
        if (discriminator != null && discriminator.isEmpty()) {
            parent.remove(FIELD);
        }
    }
}
