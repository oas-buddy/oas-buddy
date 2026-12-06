package no.maddin.oasbuddy.core.validation;

import no.maddin.oasbuddy.core.document.JsonNodes;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.document.SchemaWalker;
import no.maddin.oasbuddy.core.model.Discriminator;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Reports a discriminator {@code mapping} or {@code defaultMapping} (OAS 3.2) whose target is not
 * in the document. A JSON Schema cannot compare a value with {@code components.schemas}.
 *
 * <p>A target identical to a component schema name is that schema. A local reference
 * ({@code #/...}) that resolves to nothing is an error. A plain name that no schema has is a
 * warning: the spec also reads such a value as a relative URI to another document. Other URIs
 * are not checked, as with external references everywhere.
 *
 * <p>Schemas are found by {@link SchemaWalker}, so a property named {@code discriminator} does not count.
 */
final class DiscriminatorCheck {

    private static final String MAPPING = "mapping";

    private DiscriminatorCheck() {
    }

    static List<ValidationMessage> check(JsonNode root, OasVersion version) {
        List<ValidationMessage> messages = new ArrayList<>();
        if (root instanceof ObjectNode document) {
            List<String> schemas = JsonNodes.fieldNames(document.at("/components/schemas"));
            SchemaWalker.walk(document, (schema, location) -> {
                if (schema.get(Discriminator.FIELD) instanceof ObjectNode discriminator) {
                    List<String> here = with(location, Discriminator.FIELD);
                    if (discriminator.get(MAPPING) instanceof ObjectNode mapping) {
                        for (String value : mapping.propertyNames()) {
                            checkTarget(document, schemas, mapping.get(value), with(with(here, MAPPING), value),
                                    messages);
                        }
                    }
                    checkTarget(document, schemas, discriminator.get(Discriminator.DEFAULT_MAPPING),
                            with(here, Discriminator.DEFAULT_MAPPING), messages);
                }
            });
        }
        return messages;
    }

    private static void checkTarget(ObjectNode root, List<String> schemas, JsonNode target, List<String> location,
                                    List<ValidationMessage> messages) {
        if (target == null || !target.isString()) {
            return;
        }
        String text = target.stringValue(null);
        String where = ConstraintCheck.render(location);
        if (schemas.contains(text)) {
            return;
        }
        if (text.startsWith("#")) {
            if (!ReferenceCheck.resolves(root, text)) {
                messages.add(new ValidationMessage(ValidationSeverity.ERROR,
                        "Discriminator mapping refers to " + text + ", which does not resolve (at " + where + ")"));
            }
        } else if (!text.isEmpty() && text.chars().noneMatch(c -> c == '/' || c == ':' || c == '.')) {
            messages.add(new ValidationMessage(ValidationSeverity.WARNING,
                    "Discriminator mapping names \"" + text + "\", which is not a declared schema (at " + where + ")"));
        }
    }

    private static List<String> with(List<String> location, String segment) {
        List<String> extended = new ArrayList<>(location);
        extended.add(segment);
        return extended;
    }
}
