package no.maddin.oasbuddy.core.model;

import tools.jackson.databind.node.ObjectNode;

/**
 * An {@code encoding} map: property name → {@link Encoding}. Lazy like every named map: a read
 * never adds the key, and removing the last entry takes it out; renaming keeps the position.
 */
public final class Encodings extends NamedObjects<Encoding> {

    public static final String FIELD = "encoding";

    Encodings(ObjectNode parent) {
        super(parent, FIELD, Encoding::new);
    }
}
