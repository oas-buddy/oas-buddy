package no.maddin.oasbuddy.core.model;

/**
 * Which operation of a path item: one of the fixed fields ({@link HttpMethod}), or a custom method
 * under OAS 3.2's {@code additionalOperations}, named as it is written there.
 *
 * @param standard the fixed field, or {@code null} for a custom method
 * @param custom   the {@code additionalOperations} key, or {@code null} for a fixed field
 */
public record OperationMethod(HttpMethod standard, String custom) {

    public static OperationMethod of(HttpMethod method) {
        return new OperationMethod(method, null);
    }

    public static OperationMethod additional(String name) {
        return new OperationMethod(null, name);
    }

    public boolean isAdditional() {
        return standard == null;
    }

    /** As people name it: {@code GET}, {@code QUERY}, or the custom name as written ({@code COPY}). */
    public String label() {
        return isAdditional() ? custom : standard.name();
    }

    @Override
    public String toString() {
        return label();
    }
}
