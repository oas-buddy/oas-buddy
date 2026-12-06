package no.maddin.oasbuddy.core.model;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.StringNode;
import no.maddin.oasbuddy.core.document.JsonNodes;
import no.maddin.oasbuddy.core.document.OasVersion;

import java.util.ArrayList;
import java.util.List;

public final class Schema {

    /** Where a {@code $ref} to a schema declared in this document's components points. */
    public static final String COMPONENT_REF_PREFIX = "#/components/schemas/";

    private static final String TYPE = "type";
    private static final String FORMAT = "format";
    private static final String REF = "$ref";
    private static final String ITEMS = "items";
    private static final String ADDITIONAL_PROPERTIES = "additionalProperties";
    private static final String ENUM = "enum";
    private static final String DEFAULT = "default";
    private static final String EXAMPLE = "example";
    private static final String EXAMPLES = "examples";
    private static final String CONST = "const";
    private static final String PROPERTIES = "properties";
    private static final String REQUIRED = "required";
    private static final String NULLABLE = "nullable";
    /** The JSON type a 3.1 {@code type} array names to admit {@code null}. */
    private static final String NULL = "null";

    private final ObjectNode node;

    public Schema(ObjectNode node) {
        this.node = node;
    }

    public String getRef() {
        return JsonNodes.text(node, REF);
    }

    public void setRef(String ref) {
        JsonNodes.setText(node, REF, ref);
    }

    /**
     * @return the name of the component schema this schema refers to, or {@code null} if it is not
     *         a reference, or refers somewhere other than {@code #/components/schemas}
     */
    public String getReferencedSchemaName() {
        String ref = getRef();
        return ref != null && ref.startsWith(COMPONENT_REF_PREFIX)
                ? ref.substring(COMPONENT_REF_PREFIX.length())
                : null;
    }

    /**
     * Makes this schema a reference to a component schema, as a type picker does. The inline type
     * it replaces goes with it — {@code type}, {@code format} and {@code items}, which a
     * {@code $ref} would make dead weight — but nothing else: a description or an {@code x-}
     * extension is not the picker's to drop.
     */
    public void referTo(String schemaName) {
        node.remove(List.of(TYPE, FORMAT, ITEMS));
        setRef(COMPONENT_REF_PREFIX + schemaName);
    }

    public ExternalDocs getExternalDocs() {
        return new ExternalDocs(node);
    }

    /** The {@code xml}. A read never adds it. */
    public Xml getXml() {
        return new Xml(node);
    }

    /** The {@code discriminator}. A read never adds it. */
    public Discriminator getDiscriminator() {
        return new Discriminator(node);
    }

    /**
     * The type. For a 3.1 {@code type} array it is the one type beside {@code "null"} —
     * {@code [string, "null"]} is a nullable {@code string} — or {@code null} when the array names
     * several real types, since there is then no single type to show.
     */
    public String getType() {
        if (node.get(TYPE) instanceof ArrayNode) {
            List<String> real = getTypes().stream().filter(type -> !NULL.equals(type)).toList();
            return real.size() == 1 ? real.getFirst() : null;
        }
        return JsonNodes.text(node, TYPE);
    }

    /**
     * Every type named, in order and {@code "null"} included: one for a plain {@code type}, each
     * element of a 3.1 {@code type} array, none when there is no {@code type}.
     */
    public List<String> getTypes() {
        JsonNode type = node.get(TYPE);
        List<String> types = new ArrayList<>();
        if (type instanceof ArrayNode array) {
            array.forEach(element -> types.add(element.asString("")));
        } else if (type != null && !type.isNull()) {
            types.add(type.asString(""));
        }
        return types;
    }

    /**
     * Sets the type, keeping the schema nullable if it is in the 3.1 sense: {@code "null"} stays in
     * the {@code type} array, in its place, beside the new type. Anything else in the array goes.
     * {@code null} removes the key.
     */
    public void setType(String type) {
        if (type != null && node.get(TYPE) instanceof ArrayNode types && contains(types, NULL)) {
            ArrayNode replaced = node.arrayNode();
            boolean written = false;
            for (JsonNode element : types) {
                if (NULL.equals(element.asString(""))) {
                    replaced.add(element);
                } else if (!written) {
                    replaced.add(type);
                    written = true;
                }
            }
            if (!written) {
                replaced.insert(0, type);
            }
            node.set(TYPE, replaced);
            return;
        }
        JsonNodes.setText(node, TYPE, type);
    }

    /**
     * Changes the type as a type picker does, dropping what the new type no longer uses: the
     * {@code $ref} it replaces, and {@code items} unless the new type is {@code array}.
     *
     * <p>{@link #setType} stays a plain setter, because a free-text field calls it on every
     * keystroke, and typing over {@code array} must not throw away its {@code items} on the way.
     */
    public void changeTypeTo(String type) {
        node.remove(REF);
        if (!"array".equals(type)) {
            node.remove(ITEMS);
        }
        setType(type);
    }

    public String getFormat() {
        return JsonNodes.text(node, FORMAT);
    }

    public void setFormat(String format) {
        JsonNodes.setText(node, FORMAT, format);
    }

    public String getDescription() {
        return JsonNodes.text(node, "description");
    }

    public void setDescription(String description) {
        JsonNodes.setText(node, "description", description);
    }

    public String getTitle() {
        return JsonNodes.text(node, "title");
    }

    public void setTitle(String title) {
        JsonNodes.setText(node, "title", title);
    }

    /** The allowed values, in order, as typed values (see {@link SchemaValues}). Empty if none. */
    public List<JsonNode> getEnum() {
        return values(ENUM);
    }

    /** Replaces the allowed values; an empty list removes {@code enum} rather than leaving {@code []}. */
    public void setEnum(List<JsonNode> values) {
        setValues(ENUM, values);
    }

    /**
     * OAS 3.1: the example values, in order. Empty if none — also when {@code examples} is not an
     * array, which this editor leaves alone rather than reading as a list.
     */
    public List<JsonNode> getExamples() {
        return values(EXAMPLES);
    }

    /** Replaces the example values; an empty list removes {@code examples} rather than leaving {@code []}. */
    public void setExamples(List<JsonNode> values) {
        setValues(EXAMPLES, values);
    }

    /**
     * OAS 3.1: the one value the schema allows, or {@code null} if absent. A JSON {@code null} is a
     * legitimate constant and comes back as a {@code NullNode}.
     */
    public JsonNode getConst() {
        return node.get(CONST);
    }

    /** {@code null} removes the key. */
    public void setConst(JsonNode value) {
        setValue(CONST, value);
    }

    /**
     * @return the value, or {@code null} if absent. A JSON {@code null} is a legitimate default and
     *         comes back as a {@code NullNode}, not as {@code null}.
     */
    public JsonNode getDefault() {
        return node.get(DEFAULT);
    }

    /** {@code null} removes the key. */
    public void setDefault(JsonNode value) {
        setValue(DEFAULT, value);
    }

    public JsonNode getExample() {
        return node.get(EXAMPLE);
    }

    /** {@code null} removes the key. */
    public void setExample(JsonNode value) {
        setValue(EXAMPLE, value);
    }

    /** Nullable in either form: {@code nullable: true} (3.0) or {@code "null"} in a type array (3.1). */
    public boolean isNullable() {
        return flag(NULLABLE) || node.get(TYPE) instanceof ArrayNode types && contains(types, NULL);
    }

    /**
     * Makes the schema admit {@code null} in the form the version uses: the {@code nullable} flag in
     * 3.0, {@code "null"} added to the {@code type} in 3.1. A 3.1 schema without a type already
     * admits {@code null} along with everything else, so nothing is written for it — {@code type:
     * ["null"]} would admit null <em>only</em>.
     *
     * <p>Clearing removes both forms, whichever the file has, collapsing a {@code [x, "null"]} pair
     * back to a plain {@code x}.
     */
    public void setNullable(boolean nullable, OasVersion version) {
        if (!nullable) {
            node.remove(NULLABLE);
            removeNullType();
        } else if (!version.isAtLeast(OasVersion.V3_1)) {
            setFlag(NULLABLE, true);
        } else if (node.get(TYPE) instanceof ArrayNode types) {
            if (!contains(types, NULL)) {
                types.add(NULL);
            }
        } else if (getType() != null) {
            node.set(TYPE, node.arrayNode().add(getType()).add(NULL));
        }
    }

    private void removeNullType() {
        if (!(node.get(TYPE) instanceof ArrayNode types)) {
            return;
        }
        for (int i = types.size() - 1; i >= 0; i--) {
            if (NULL.equals(types.get(i).asString(""))) {
                types.remove(i);
            }
        }
        if (types.size() == 1) {
            node.set(TYPE, types.get(0));
        } else if (types.isEmpty()) {
            node.remove(TYPE);
        }
    }

    private static boolean contains(ArrayNode array, String text) {
        for (JsonNode element : array) {
            if (text.equals(element.asString(""))) {
                return true;
            }
        }
        return false;
    }

    public boolean isReadOnly() {
        return flag("readOnly");
    }

    public void setReadOnly(boolean readOnly) {
        setFlag("readOnly", readOnly);
    }

    public boolean isWriteOnly() {
        return flag("writeOnly");
    }

    public void setWriteOnly(boolean writeOnly) {
        setFlag("writeOnly", writeOnly);
    }

    public boolean isDeprecated() {
        return flag("deprecated");
    }

    public void setDeprecated(boolean deprecated) {
        setFlag("deprecated", deprecated);
    }

    /** @return the constraint's value as written, or {@code null} if absent */
    public JsonNode getConstraint(Constraint constraint) {
        return node.get(constraint.key());
    }

    /** {@code null} removes the key. */
    public void setConstraint(Constraint constraint, JsonNode value) {
        setValue(constraint.key(), value);
    }

    /**
     * The constraints present on this schema that do not apply to its type. Changing the type
     * hides a constraint rather than deleting it, so an integer that becomes a number and back
     * keeps its bounds; this is what lets the editor say what it is not showing.
     */
    public List<Constraint> constraintsNotApplying() {
        String type = getType();
        List<Constraint> present = new ArrayList<>();
        for (Constraint constraint : Constraint.values()) {
            if (node.has(constraint.key()) && !constraint.appliesTo(type)) {
                present.add(constraint);
            }
        }
        return present;
    }

    public List<String> getRequired() {
        List<String> required = new ArrayList<>();
        var existing = node.get(REQUIRED);
        if (existing instanceof ArrayNode arrayNode) {
            for (var element : arrayNode) {
                required.add(element.asString(""));
            }
        }
        return required;
    }

    public void setRequired(List<String> required) {
        ArrayNode array = JsonNodes.arrayChild(node, REQUIRED);
        array.removeAll();
        for (String name : required) {
            array.add(name);
        }
    }

    public List<String> propertyNames() {
        return JsonNodes.fieldNames(node.get(PROPERTIES));
    }

    public Schema getProperty(String name) {
        var properties = node.get(PROPERTIES);
        if (!(properties instanceof ObjectNode objectNode)) {
            return null;
        }
        var existing = objectNode.get(name);
        return JsonNodes.wrap(existing, Schema::new);
    }

    public Schema addProperty(String name) {
        ObjectNode properties = JsonNodes.objectChild(node, PROPERTIES);
        return new Schema(JsonNodes.objectChild(properties, name));
    }

    public void removeProperty(String name) {
        var properties = node.get(PROPERTIES);
        if (properties instanceof ObjectNode objectNode) {
            objectNode.remove(name);
        }
    }

    /**
     * Renames a property, keeping its position and body, and renames it in {@code required} too
     * (in place, at the same index — a JSON array supports that natively, unlike an object field).
     *
     * @return {@code false}, changing nothing, if {@code from} does not exist or {@code to} is
     *         already taken (a collision is refused, never silently overwritten)
     */
    public boolean renameProperty(String from, String to) {
        var properties = node.get(PROPERTIES);
        if (!(properties instanceof ObjectNode objectNode) || !JsonNodes.renameField(objectNode, from, to)) {
            return false;
        }
        if (node.get(REQUIRED) instanceof ArrayNode required) {
            for (int i = 0; i < required.size(); i++) {
                if (from.equals(required.get(i).asString(""))) {
                    required.set(i, StringNode.valueOf(to));
                }
            }
        }
        return true;
    }

    /** The element schema of an array, or {@code null} if there is none. Reads only. */
    public Schema getItems() {
        return JsonNodes.wrap(node.get(ITEMS), Schema::new);
    }

    /** The element schema of an array, adding an empty one if there is none. */
    public Schema createItems() {
        return new Schema(JsonNodes.objectChild(node, ITEMS));
    }

    /**
     * @return the boolean form of {@code additionalProperties}, or {@code null} when it is absent
     *         or in its schema form
     */
    public Boolean getAdditionalPropertiesAllowed() {
        var value = node.get(ADDITIONAL_PROPERTIES);
        return value != null && value.isBoolean() ? value.asBoolean(false) : null;
    }

    /** Sets the boolean form, replacing a schema form; {@code null} removes the key. */
    public void setAdditionalPropertiesAllowed(Boolean allowed) {
        JsonNodes.setBool(node, ADDITIONAL_PROPERTIES, allowed);
    }

    /** The schema form of {@code additionalProperties}, or {@code null}. Reads only. */
    public Schema getAdditionalPropertiesSchema() {
        return JsonNodes.wrap(node.get(ADDITIONAL_PROPERTIES), Schema::new);
    }

    /** The schema form, replacing a boolean form with an empty schema if need be. */
    public Schema createAdditionalPropertiesSchema() {
        return new Schema(JsonNodes.objectChild(node, ADDITIONAL_PROPERTIES));
    }

    private List<JsonNode> values(String field) {
        List<JsonNode> values = new ArrayList<>();
        if (node.get(field) instanceof ArrayNode arrayNode) {
            arrayNode.forEach(values::add);
        }
        return values;
    }

    private void setValues(String field, List<JsonNode> values) {
        if (values.isEmpty()) {
            node.remove(field);
            return;
        }
        ArrayNode array = JsonNodes.arrayChild(node, field);
        array.removeAll();
        values.forEach(array::add);
    }

    private void setValue(String field, JsonNode value) {
        if (value == null) {
            node.remove(field);
        } else {
            node.set(field, value);
        }
    }

    private boolean flag(String field) {
        return Boolean.TRUE.equals(JsonNodes.bool(node, field));
    }

    /**
     * Every flag defaults to {@code false}, so only {@code true} is written: an untouched schema
     * must not gain a {@code readOnly: false} it never had.
     */
    private void setFlag(String field, boolean value) {
        JsonNodes.setBool(node, field, value ? Boolean.TRUE : null);
    }
}
