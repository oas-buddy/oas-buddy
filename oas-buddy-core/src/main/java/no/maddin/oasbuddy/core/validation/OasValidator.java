package no.maddin.oasbuddy.core.validation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import no.maddin.oasbuddy.core.document.OasDocument;
import no.maddin.oasbuddy.core.document.OasVersion;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Validates a document as the version it declares: against the official OAS JSON Schema for 3.0, 3.1
 * or 3.2 ({@link SchemaValidation}), then with the editor's own {@link Check}s for what a JSON Schema
 * cannot express — dangling references, undeclared path parameters, duplicate tags, contradictory
 * constraints, links to unknown operations.
 *
 * <p>A document declaring a version with no schema here is reported as such and validated as 3.0,
 * the version the editor treats it as, without the 3.0 schema's own complaint about the
 * {@code openapi} value. A Swagger 2.0 document gets one message saying it is not supported.
 */
public final class OasValidator {

    /** Reads YAML and, YAML being a superset of it, JSON. */
    private static final ObjectMapper YAML = new ObjectMapper(new YAMLFactory());

    /** What the editor checks beyond the schema, in the order its messages are listed. */
    private static final List<Check> CHECKS = List.of(
            ConstraintCheck::check, TagCheck::check, ReferenceCheck::check, LinkCheck::check,
            PathParameterCheck::check);

    /**
     * Loads and compiles the OAS schemas now rather than in the first {@link #validate} call, which
     * otherwise pays for it (about a second). Meant to be called once, off the UI thread, at start-up.
     */
    public static void prepare() {
        SchemaValidation.prepare();
    }

    public ValidationResult validate(OasDocument document) {
        return validate(document.getRoot());
    }

    public ValidationResult validate(String content) {
        try {
            return validate(YAML.readTree(content));
        } catch (JsonProcessingException e) {
            return new ValidationResult(List.of(new ValidationMessage(ValidationSeverity.ERROR,
                    "The document cannot be read: " + e.getOriginalMessage()
                            + (e.getLocation() == null ? "" : " (line " + e.getLocation().getLineNr()
                            + ", column " + e.getLocation().getColumnNr() + ")"))));
        }
    }

    private static ValidationResult validate(JsonNode tree) {
        if (!(tree instanceof ObjectNode root)) {
            return new ValidationResult(List.of(new ValidationMessage(ValidationSeverity.ERROR,
                    "The document is not an OpenAPI description: it must be a YAML or JSON object")));
        }
        if (OasVersion.isSwagger20(root)) {
            return new ValidationResult(List.of(
                    new ValidationMessage(ValidationSeverity.ERROR, OasVersion.SWAGGER_20_NOT_SUPPORTED)));
        }
        OasVersion version = OasVersion.detect(root).orElse(OasVersion.V3_0);
        List<ValidationMessage> messages = new ArrayList<>(schemaMessages(root));
        CHECKS.forEach(check -> messages.addAll(check.check(root, version)));
        return new ValidationResult(messages);
    }

    private static List<ValidationMessage> schemaMessages(ObjectNode root) {
        Optional<OasSchema> schema = OasSchema.declaredBy(root);
        if (schema.isPresent()) {
            return SchemaValidation.validate(root, schema.get());
        }
        List<ValidationMessage> messages = new ArrayList<>();
        JsonNode openapi = root.get("openapi");
        messages.add(new ValidationMessage(ValidationSeverity.ERROR, openapi == null
                ? "Required field 'openapi' is missing (at document root)"
                : "OpenAPI version '" + openapi.asText() + "' is not supported: OAS Buddy validates 3.0, 3.1"
                        + " and 3.2, so the document is checked as 3.0"));
        SchemaValidation.validate(root, OasSchema.V3_0).stream()
                .filter(message -> !message.message().contains("(at openapi)")
                        && !message.message().contains("'openapi' is missing"))
                .forEach(messages::add);
        return messages;
    }
}
