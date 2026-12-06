package no.maddin.oasbuddy.core.model;

import no.maddin.oasbuddy.core.document.OasVersion;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The operations a Path Item names by a fixed field. {@code QUERY} came with OAS 3.2; a method
 * offered to add is one the document's version has ({@link #offeredIn}), while one already in the
 * file is read whatever the version, so the editor never hides it. Custom methods live in
 * {@code additionalOperations} ({@link AdditionalOperations}).
 */
public enum HttpMethod {
    GET, PUT, POST, DELETE, OPTIONS, HEAD, PATCH, TRACE, QUERY(OasVersion.V3_2);

    private final OasVersion since;

    HttpMethod() {
        this(OasVersion.V3_0);
    }

    HttpMethod(OasVersion since) {
        this.since = since;
    }

    public String fieldName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The methods a document of the given version may add, in the editor's order. */
    public static List<HttpMethod> offeredIn(OasVersion version) {
        return Arrays.stream(values()).filter(method -> version.isAtLeast(method.since)).toList();
    }

    /** Whether {@code name} is one of these, in any case: such a name may not be a custom method. */
    public static boolean isStandard(String name) {
        return name != null && Arrays.stream(values()).anyMatch(method -> method.name().equalsIgnoreCase(name.strip()));
    }
}
