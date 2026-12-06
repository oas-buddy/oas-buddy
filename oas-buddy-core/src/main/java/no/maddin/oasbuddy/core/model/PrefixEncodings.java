package no.maddin.oasbuddy.core.model;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;

/**
 * OAS 3.2's {@code prefixEncoding}: the encodings of the first parts of a multipart body, by
 * position. Lazy: a read never adds the key, and removing the last entry takes it out. An entry is
 * addressed by its {@link Encoding} object (node identity), so a non-object element in a
 * hand-edited list cannot shift which entry an edit lands on.
 */
public final class PrefixEncodings {

    public static final String FIELD = "prefixEncoding";

    private final ObjectNode parent;

    PrefixEncodings(ObjectNode parent) {
        this.parent = parent;
    }

    /** The entries that are objects, in order. */
    public List<Encoding> all() {
        List<Encoding> encodings = new ArrayList<>();
        if (parent.get(FIELD) instanceof ArrayNode list) {
            for (JsonNode element : list) {
                if (element instanceof ObjectNode encoding) {
                    encodings.add(new Encoding(encoding));
                }
            }
        }
        return encodings;
    }

    /** Whether the key is there at all, whatever it holds. */
    public boolean isDeclared() {
        return parent.has(FIELD);
    }

    /** Appends an empty encoding, adding the list (or replacing a non-list value) if need be. */
    public Encoding add() {
        if (!(parent.get(FIELD) instanceof ArrayNode)) {
            parent.set(FIELD, parent.arrayNode());
        }
        return new Encoding(((ArrayNode) parent.get(FIELD)).addObject());
    }

    public void remove(Encoding encoding) {
        if (parent.get(FIELD) instanceof ArrayNode list) {
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i) == encoding.node()) {
                    list.remove(i);
                    break;
                }
            }
            if (list.isEmpty()) {
                parent.remove(FIELD);
            }
        }
    }
}
