package no.maddin.oasbuddy.core.validation;

import com.fasterxml.jackson.databind.JsonNode;
import io.openapiprocessor.jsonschema.schema.SchemaVersion;

import java.net.URI;
import java.util.List;
import java.util.Optional;

/**
 * The official OpenAPI JSON Schemas a document is validated against, as the openapi-parser jar
 * ships them (under {@code /openapi/}).
 *
 * <p>3.1 and 3.2 use the {@code schema-base} variant, which also checks every Schema Object against
 * the OAS dialect — the plain {@code schema} lets {@code type: strnig} through. It refers to the plain
 * schema, the dialect and its meta schema by id, so those are registered beside it ({@link #supporting()}).
 *
 * <p><strong>Why these are registered here, not through {@code OpenApiParser}:</strong> openapi-parser
 * 2026.3 points its 3.2 schema at a resource its jar does not contain
 * ({@code /openapi/3.2/schema/2025-09-15.yaml}; the jar has {@code 2025-09-17}) and its
 * {@code validate} answers "valid" when loading fails, so every 3.2 document passes (fix proposed in
 * https://github.com/openapi-processor/openapi-parser/pull/310). And
 * {@code OpenApiParser.parse} throws on a dangling local {@code $ref}, so a half-written document
 * could not be validated at all (https://github.com/openapi-processor/openapi-parser/issues/311). Once both are fixed upstream, {@code OasValidator} should use
 * {@code OpenApiParser.parse(...).validate(...)} and this enum can go.
 */
enum OasSchema {
    V3_0("3.0", "3.0/schema/2024-10-18", SchemaVersion.Draft4, List.of()),
    V3_1("3.1", "3.1/schema-base/2025-09-15", SchemaVersion.Draft202012,
            List.of("3.1/schema/2025-09-15", "3.1/dialect/2024-11-10", "3.1/meta/2024-11-10")),
    V3_2("3.2", "3.2/schema-base/2025-09-17", SchemaVersion.Draft202012,
            List.of("3.2/schema/2025-09-17", "3.2/dialect/2025-09-17", "3.2/meta/2025-09-17"));

    private static final String ID_BASE = "https://spec.openapis.org/oas/";
    private static final String RESOURCE_BASE = "/openapi/";

    private final String version;
    private final String path;
    private final SchemaVersion dialect;
    private final List<String> supporting;

    OasSchema(String version, String path, SchemaVersion dialect, List<String> supporting) {
        this.version = version;
        this.path = path;
        this.dialect = dialect;
        this.supporting = supporting;
    }

    /** The schema for the {@code openapi} version a document declares, empty for any other. */
    static Optional<OasSchema> declaredBy(JsonNode root) {
        JsonNode declared = root.path("openapi");
        if (!declared.isTextual() && !declared.isNumber()) {
            return Optional.empty();
        }
        String text = declared.asText();
        for (OasSchema schema : values()) {
            if (text.equals(schema.version) || text.startsWith(schema.version + ".")) {
                return Optional.of(schema);
            }
        }
        return Optional.empty();
    }

    URI id() {
        return id(path);
    }

    String resource() {
        return resource(path);
    }

    SchemaVersion dialect() {
        return dialect;
    }

    /** The schemas this one refers to by id, as paths below {@code /openapi/}. */
    List<String> supporting() {
        return supporting;
    }

    static URI id(String path) {
        return URI.create(ID_BASE + path);
    }

    static String resource(String path) {
        return RESOURCE_BASE + path;
    }
}
