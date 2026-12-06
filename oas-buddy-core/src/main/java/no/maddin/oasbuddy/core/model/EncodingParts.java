package no.maddin.oasbuddy.core.model;

import no.maddin.oasbuddy.core.document.JsonNodes;
import tools.jackson.databind.node.ObjectNode;

/**
 * The encoding fields a Media Type Object carries — {@code encoding} in every version, and from OAS
 * 3.2 {@code itemEncoding} (one {@link Encoding} for every item of a sequential or multipart body)
 * and {@code prefixEncoding} (one per leading part, by position) — and which, from 3.2, an
 * Encoding Object nests in turn. One class for both holders, so the editor builds one form.
 */
public final class EncodingParts {

    public static final String ITEM_ENCODING = "itemEncoding";

    private final ObjectNode node;

    EncodingParts(ObjectNode node) {
        this.node = node;
    }

    /** {@code encoding}: property name → encoding. */
    public Encodings getEncodings() {
        return new Encodings(node);
    }

    /** The item encoding if there is one, otherwise {@code null}. Reads only. */
    public Encoding findItemEncoding() {
        return JsonNodes.wrap(node.get(ITEM_ENCODING), Encoding::new);
    }

    /** The item encoding, created (or a non-object value replaced, in place) if need be. */
    public Encoding getItemEncoding() {
        return new Encoding(JsonNodes.objectChild(node, ITEM_ENCODING));
    }

    public void removeItemEncoding() {
        node.remove(ITEM_ENCODING);
    }

    public PrefixEncodings getPrefixEncodings() {
        return new PrefixEncodings(node);
    }

    /** Whether any of the three is in the file, so a collapsed section can open itself. */
    public boolean hasAny() {
        return node.has(Encodings.FIELD) || node.has(ITEM_ENCODING) || node.has(PrefixEncodings.FIELD);
    }
}
