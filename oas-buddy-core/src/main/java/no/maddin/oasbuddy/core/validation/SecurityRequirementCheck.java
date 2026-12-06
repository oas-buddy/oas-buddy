package no.maddin.oasbuddy.core.validation;

import no.maddin.oasbuddy.core.convert.Location;
import no.maddin.oasbuddy.core.document.JsonNodes;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.model.Callbacks;
import no.maddin.oasbuddy.core.model.OperationNodes;
import no.maddin.oasbuddy.core.model.SecuritySchemes;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Reports a Security Requirement naming a scheme this document does not declare, which the OAS
 * schemas cannot check: a requirement is a map whose keys are scheme names (or, from OAS 3.2, scheme
 * URIs), and a schema cannot compare keys with {@code components.securitySchemes}.
 *
 * <p>Keys resolve the way {@link SecuritySchemes#resolve} says. A URI into this document's own
 * schemes that names none ({@code #/components/securitySchemes/Gone}) dangles for certain and is an
 * error, like a {@code $ref} {@link ReferenceCheck} reports. A plain name nothing declares is a
 * warning: it is almost always a typo or a removed scheme, but OAS 3.2 reads such a key as a relative
 * URI to another document, so it is not certainly wrong. Any other URI ({@code ./foo},
 * {@code https://…}) is left alone, as external references are everywhere.
 *
 * <p>Requirements are found where OAS puts them — the root and every operation, including those of
 * webhooks, callbacks and {@code components.pathItems} — not by a field named {@code security}
 * anywhere, since a schema property may have that name.
 */
final class SecurityRequirementCheck {

    private static final String SECURITY = "security";

    private SecurityRequirementCheck() {
    }

    static List<ValidationMessage> check(JsonNode root, OasVersion version) {
        Collection<String> declared = JsonNodes.fieldNames(root.path("components").path(SecuritySchemes.SECTION));
        Walker walker = new Walker(declared, new ArrayList<>());
        walker.requirements(root.path(SECURITY), List.of(SECURITY));
        walker.pathItems(root.path("paths"), List.of("paths"));
        walker.pathItems(root.path("webhooks"), List.of("webhooks"));
        walker.pathItems(root.path("components").path("pathItems"), List.of("components", "pathItems"));
        if (root.path("components").path(Callbacks.FIELD) instanceof ObjectNode callbacks) {
            for (Map.Entry<String, JsonNode> callback : callbacks.properties()) {
                walker.pathItems(callback.getValue(), List.of("components", Callbacks.FIELD, callback.getKey()));
            }
        }
        return walker.messages();
    }

    private record Walker(Collection<String> declared, List<ValidationMessage> messages) {

        void pathItems(JsonNode pathItems, List<String> location) {
            if (pathItems instanceof ObjectNode) {
                for (Map.Entry<String, JsonNode> entry : pathItems.properties()) {
                    for (OperationNodes.OperationNode operation : OperationNodes.of(entry.getValue())) {
                        List<String> at = with(with(location, entry.getKey()), operation.segments());
                        requirements(operation.node().path(SECURITY), with(at, List.of(SECURITY)));
                        callbacks(operation.node().path(Callbacks.FIELD), with(at, List.of(Callbacks.FIELD)));
                    }
                }
            }
        }

        void callbacks(JsonNode callbacks, List<String> location) {
            if (callbacks instanceof ObjectNode) {
                for (Map.Entry<String, JsonNode> callback : callbacks.properties()) {
                    pathItems(callback.getValue(), with(location, callback.getKey()));
                }
            }
        }

        void requirements(JsonNode requirements, List<String> location) {
            if (!(requirements instanceof ArrayNode list)) {
                return;
            }
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i) instanceof ObjectNode requirement) {
                    String where = Location.render(with(location, "[" + i + "]"));
                    requirement.propertyNames().forEach(key -> checkKey(key, where));
                }
            }
        }

        private void checkKey(String key, String where) {
            if (SecuritySchemes.resolve(key, declared) != null) {
                return;
            }
            if (SecuritySchemes.isLocalReference(key)) {
                messages.add(new ValidationMessage(ValidationSeverity.ERROR,
                        "Security requirement refers to " + key + ", which does not resolve (at " + where + ")"));
            } else if (isPlainName(key)) {
                messages.add(new ValidationMessage(ValidationSeverity.WARNING,
                        "Security requirement names \"" + key + "\", which is not a declared security scheme"
                                + " (at " + where + ")"));
            }
        }

        /** A key that reads as a name rather than a URI: no path, fragment, scheme or dot segment. */
        private static boolean isPlainName(String key) {
            return !key.isEmpty() && key.chars().noneMatch(c -> c == '/' || c == '#' || c == ':' || c == '.');
        }

        private static List<String> with(List<String> location, String segment) {
            return with(location, List.of(segment));
        }

        private static List<String> with(List<String> location, List<String> segments) {
            List<String> extended = new ArrayList<>(location);
            extended.addAll(segments);
            return extended;
        }
    }
}
