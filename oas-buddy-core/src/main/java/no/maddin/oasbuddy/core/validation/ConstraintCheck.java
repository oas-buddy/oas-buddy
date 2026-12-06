package no.maddin.oasbuddy.core.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.document.SchemaWalker;
import no.maddin.oasbuddy.core.model.Constraint;

import java.util.ArrayList;
import java.util.List;

/**
 * Reports ranges of schema validation keywords that admit no value — a {@code minLength} above its
 * {@code maxLength}, a {@code minimum} above its {@code maximum} — which a JSON Schema cannot express.
 * The editor lets the user enter these — editing an invalid spec is always allowed — so this is where
 * they get reported. A value of the wrong kind (a string {@code minimum}, a negative {@code minItems})
 * is the OAS schema's to report.
 *
 * <p>Schemas are found by {@link SchemaWalker}, by where OAS puts them rather than by looking for
 * the keywords anywhere: a property may well be <em>named</em> {@code minLength}, and that is not a
 * constraint.
 *
 * <p>Which keywords form a range depends on the version — the exclusive bounds are booleans in 3.0
 * but numbers, bounds of their own, in 3.1 — which {@link Constraint#ranges} states.
 */
final class ConstraintCheck {

    private ConstraintCheck() {
    }

    static List<ValidationMessage> check(JsonNode root, OasVersion version) {
        List<ValidationMessage> messages = new ArrayList<>();
        if (root instanceof ObjectNode document) {
            SchemaWalker.walk(document, (schema, location) -> checkRanges(schema, render(location), version, messages));
        }
        return messages;
    }

    /** {@code components.schemas.Pet.allOf[0]}: dotted, with an array index attached to its field. */
    private static String render(List<String> location) {
        StringBuilder text = new StringBuilder();
        for (String segment : location) {
            if (!text.isEmpty() && !segment.startsWith("[")) {
                text.append('.');
            }
            text.append(segment);
        }
        return text.toString();
    }

    private static void checkRanges(ObjectNode schema, String location, OasVersion version,
                                    List<ValidationMessage> messages) {
        for (List<Constraint> range : Constraint.ranges(version)) {
            Constraint lower = range.get(0);
            Constraint upper = range.get(1);
            JsonNode low = schema.get(lower.key());
            JsonNode high = schema.get(upper.key());
            if (low != null && high != null && low.isNumber() && high.isNumber()
                    && low.decimalValue().compareTo(high.decimalValue()) > 0) {
                messages.add(error(location + ": " + lower.key() + " (" + low + ") is greater than "
                        + upper.key() + " (" + high + "), so no value can satisfy it"));
            }
        }
    }

    private static ValidationMessage error(String message) {
        return new ValidationMessage(ValidationSeverity.ERROR, message);
    }
}
