package no.maddin.oasbuddy.core.model;

import tools.jackson.databind.node.ObjectNode;

/**
 * A path item's {@code additionalOperations} (OAS 3.2): custom method name → operation, for methods
 * the fixed fields do not cover ({@code COPY}, {@code LINK}, …). Lazy like every named map: a read
 * never adds the key, and removing the last entry takes it out. A standard method name, in any case,
 * is not allowed as a key — the schema rejects it — so {@link #add} and {@link #rename} refuse one.
 */
public final class AdditionalOperations extends NamedObjects<Operation> {

    public static final String FIELD = "additionalOperations";

    AdditionalOperations(ObjectNode pathItem) {
        super(pathItem, FIELD, Operation::new);
    }

    /**
     * Why {@code name} cannot be added (or renamed to), or {@code null} when it can: blank, a
     * standard method, or already there.
     */
    public String refusal(String name) {
        if (name == null || name.isBlank()) {
            return "A method needs a name.";
        }
        if (HttpMethod.isStandard(name)) {
            return name.strip() + " is a standard method; add it with its own button.";
        }
        if (names().contains(name.strip())) {
            return "There is already a " + name.strip() + " operation.";
        }
        return null;
    }

    /** Adds an empty operation, or returns {@code null}, changing nothing, when {@link #refusal} objects. */
    @Override
    public Operation add(String name) {
        return refusal(name) == null ? super.add(name.strip()) : null;
    }

    @Override
    public boolean rename(String from, String to) {
        return refusal(to) == null && super.rename(from, to.strip());
    }
}
