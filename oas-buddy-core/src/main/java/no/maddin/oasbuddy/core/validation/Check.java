package no.maddin.oasbuddy.core.validation;

import com.fasterxml.jackson.databind.JsonNode;
import no.maddin.oasbuddy.core.document.OasVersion;

import java.util.List;
import java.util.Set;

/** One check run over the parsed document, for what the OAS JSON Schema cannot express. Read-only. */
@FunctionalInterface
interface Check {

    /**
     * Keys that hold example data rather than OAS objects, so nothing inside them is a schema or a
     * reference. Each check adds what else is data for it ({@code examples} for constraints, an
     * Example object's {@code value} for references).
     */
    Set<String> DATA_FIELDS = Set.of("example", "default", "enum");

    /**
     * @param version the version the document declares, or {@link OasVersion#V3_0} when it declares
     *                none this editor knows — {@code OasValidator} reports that, and the checks still help
     */
    List<ValidationMessage> check(JsonNode root, OasVersion version);
}
