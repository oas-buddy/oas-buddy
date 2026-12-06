package no.maddin.oasbuddy.core.model;

import java.util.function.Consumer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;
import no.maddin.oasbuddy.core.document.JsonNodes;

/**
 * An optional object of text and flag fields hanging off a parent ({@code externalDocs},
 * {@code contact}, {@code license}, {@code xml}), addressed through the <em>parent</em> so a read
 * never adds it.
 *
 * <p>Writing a value adds the object; clearing its last field takes the key out again rather than
 * leaving {@code {}} behind (an {@code x-} extension inside counts as content and keeps it alive).
 * A key that exists but holds something other than an object reads as empty and is not
 * {@link #isEditable() editable}: writing would replace it, and the editor never rewrites what it
 * cannot show.
 *
 * <p>{@link UrlObject} adds the {@code url} that all of these objects except {@code xml} have.
 */
abstract class OptionalObject {

    private final ObjectNode parent;
    private final String field;

    OptionalObject(ObjectNode parent, String field) {
        this.parent = parent;
        this.field = field;
    }

    /** {@code false} when the key holds something other than an object; see the class comment. */
    public boolean isEditable() {
        JsonNode existing = parent.get(field);
        return existing == null || existing instanceof ObjectNode;
    }

    /** Whether the key is in the file, whatever it holds. */
    public boolean isDeclared() {
        return parent.has(field);
    }

    final String read(String name) {
        return parent.get(field) instanceof ObjectNode node ? JsonNodes.text(node, name) : null;
    }

    /** A blank or {@code null} value removes the field. */
    final void write(String name, String value) {
        String text = value == null || value.isBlank() ? null : value;
        update(name, text == null ? null : node -> JsonNodes.setText(node, name, text));
    }

    /** Whether a flag that defaults to {@code false} is {@code true}. */
    final boolean readFlag(String name) {
        return parent.get(field) instanceof ObjectNode node && Boolean.TRUE.equals(JsonNodes.bool(node, name));
    }

    /** Only {@code true} is written; {@code false} removes the field. */
    final void writeFlag(String name, boolean value) {
        update(name, value ? node -> node.put(name, true) : null);
    }

    /** Sets a field with {@code setter}, or removes it when {@code setter} is {@code null}. */
    private void update(String name, Consumer<ObjectNode> setter) {
        if (!isEditable()) {
            return;
        }
        if (parent.get(field) instanceof ObjectNode node) {
            if (setter == null) {
                node.remove(name);
            } else {
                setter.accept(node);
            }
            if (node.isEmpty()) {
                parent.remove(field);
            }
        } else if (setter != null) {
            setter.accept(JsonNodes.objectChild(parent, field));
        }
    }
}
