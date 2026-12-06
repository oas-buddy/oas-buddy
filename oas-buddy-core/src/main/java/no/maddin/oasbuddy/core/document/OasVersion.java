package no.maddin.oasbuddy.core.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The OpenAPI versions this editor knows; all of them are edited.
 *
 * <p>Each constant knows the root key that declares it ({@code openapi}), which values of that key it
 * accepts, and the value a new document is created with.
 *
 * <p>Swagger 2.0 is not one of them: OAS Buddy 3 neither opens nor converts it (#115). OAS Buddy 2.x
 * converts it to OpenAPI 3. {@link #isSwagger20} recognises such a document so that it can be
 * refused with {@link #SWAGGER_20_NOT_SUPPORTED} rather than mistaken for a broken 3.0 document.
 */
public enum OasVersion {
    V3_0("openapi", Pattern.compile("3\\.0(\\.\\d+.*)?"), "3.0.3", "OpenAPI 3.0"),
    V3_1("openapi", Pattern.compile("3\\.1(\\.\\d+.*)?"), "3.1.0", "OpenAPI 3.1"),
    V3_2("openapi", Pattern.compile("3\\.2(\\.\\d+.*)?"), "3.2.0", "OpenAPI 3.2");

    /** What a person is told when they try to open or validate a Swagger 2.0 document. */
    public static final String SWAGGER_20_NOT_SUPPORTED = "Swagger 2.0 is no longer supported."
            + " Convert the document to OpenAPI 3 with OAS Buddy 2.x first; the README explains how.";

    private final String key;
    private final Pattern accepts;
    private final String newDocumentVersion;
    private final String label;

    OasVersion(String key, Pattern accepts, String newDocumentVersion, String label) {
        this.key = key;
        this.accepts = accepts;
        this.newDocumentVersion = newDocumentVersion;
        this.label = label;
    }

    /** The name a person knows the version by: {@code OpenAPI 3.1}. */
    public String label() {
        return label;
    }

    /** The root key that declares this version: {@code openapi}. */
    public String key() {
        return key;
    }

    /** The version string a newly created document of this version declares. */
    public String newDocumentVersion() {
        return newDocumentVersion;
    }

    /**
     * The version a document declares, or empty when it declares none this editor knows (a missing
     * key, {@code openapi: 3.2.0}, a value that is not a version at all).
     *
     * <p>Detection only reads. A version written as a bare YAML number ({@code openapi: 3.0}) is
     * recognized by its text, and left a number in the tree.
     */
    public static Optional<OasVersion> detect(ObjectNode root) {
        for (OasVersion version : values()) {
            JsonNode value = root.get(version.key);
            if (value != null && (value.isTextual() || value.isNumber())
                    && version.accepts.matcher(value.asText()).matches()) {
                return Optional.of(version);
            }
        }
        return Optional.empty();
    }

    /**
     * Whether this version is {@code other} or a later one. The constants are declared oldest first,
     * and a feature a version introduces stays in every later one: {@code isAtLeast(V3_1)} is "has
     * webhooks, JSON Schema 2020-12 types, numeric exclusive bounds" — true for 3.2 as well.
     */
    public boolean isAtLeast(OasVersion other) {
        return compareTo(other) >= 0;
    }

    /**
     * Whether a document is Swagger 2.0, which declares itself with a {@code swagger} key rather than
     * {@code openapi}. Any {@code swagger} key counts, whatever its value: no other OpenAPI version
     * uses that key, and the point is to tell the person what they opened.
     */
    public static boolean isSwagger20(JsonNode root) {
        return root.has("swagger") && !root.has("openapi");
    }
}
