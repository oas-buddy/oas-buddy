package no.maddin.oasbuddy.core.validation;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.openapiprocessor.jackson3.JacksonConverter;
import io.openapiprocessor.jsonschema.ouput.OutputConverter;
import io.openapiprocessor.jsonschema.ouput.OutputUnit;
import io.openapiprocessor.jsonschema.reader.UriReader;
import io.openapiprocessor.jsonschema.schema.DocumentLoader;
import io.openapiprocessor.jsonschema.schema.JsonInstance;
import io.openapiprocessor.jsonschema.schema.JsonSchema;
import io.openapiprocessor.jsonschema.schema.Output;
import io.openapiprocessor.jsonschema.schema.SchemaStore;
import io.openapiprocessor.jsonschema.validator.Validator;
import io.openapiprocessor.jsonschema.validator.ValidatorSettings;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Validates a document against the official OAS JSON Schema for its version, with openapi-processor's
 * JSON-Schema validator, and returns what {@link SchemaErrors} keeps, worded by {@link SchemaErrorText}.
 *
 * <p>The schemas are loaded and compiled once, on first use (about half a second); after that a
 * validation of a typical document takes around 10 ms. The tree is validated as it is in memory,
 * without going through a file. See {@link OasSchema} for why this does not go through
 * {@code OpenApiParser}.
 */
final class SchemaValidation {

    private static final ObjectMapper JSON = new JsonMapper();

    private SchemaValidation() {
    }

    /** Builds the compiled schemas, if that has not happened yet. */
    static void prepare() {
        Objects.requireNonNull(Schemas.INSTANCE);
    }

    static List<ValidationMessage> validate(JsonNode root, OasSchema schema) {
        Schemas schemas = Schemas.INSTANCE;
        OutputUnit output;
        synchronized (schemas) {
            Object instance = JSON.convertValue(root, Object.class);
            var step = new Validator(new ValidatorSettings())
                    .validate(schemas.compiled.get(schema), new JsonInstance(instance));
            output = new OutputConverter(Output.BASIC).convert(step);
        }
        if (output.isValid() || output.getErrors() == null) {
            return List.of();
        }
        List<SchemaError> raw = new ArrayList<>();
        for (OutputUnit unit : output.getErrors()) {
            raw.add(new SchemaError(unit.getInstanceLocation(), SchemaError.pointerTokens(unit.getKeywordLocation()),
                    unit.getAbsoluteKeywordLocation(), String.valueOf(unit.getError())));
        }
        return SchemaErrorText.messages(SchemaErrors.select(raw), root, schemas::schemaAt).stream()
                .map(text -> new ValidationMessage(ValidationSeverity.ERROR, text))
                .toList();
    }

    /** The compiled schemas, built on first use. */
    private static final class Schemas {

        static final Schemas INSTANCE = new Schemas();

        private final SchemaStore store;
        private final Map<OasSchema, JsonSchema> compiled = new EnumMap<>(OasSchema.class);

        private Schemas() {
            DocumentLoader loader = new DocumentLoader(new UriReader(), new JacksonConverter());
            store = new SchemaStore(loader);
            for (OasSchema schema : OasSchema.values()) {
                for (String supporting : schema.supporting()) {
                    store.register(OasSchema.id(supporting), OasSchema.resource(supporting));
                }
                store.register(schema.id(), schema.resource());
            }
            for (OasSchema schema : OasSchema.values()) {
                compiled.put(schema, store.getSchema(schema.id(), schema.dialect()));
            }
        }

        /** The schema node at an absolute keyword location, or null when it cannot be found. */
        Object schemaAt(String absoluteKeyword) {
            try {
                URI uri = URI.create(absoluteKeyword);
                URI document = new URI(uri.getScheme(), uri.getSchemeSpecificPart(), null);
                Object node = store.getDocuments().get(document);
                for (String token : SchemaError.pointerTokens(uri.getFragment() == null ? "" : uri.getFragment())) {
                    node = child(node, token);
                }
                return node;
            } catch (URISyntaxException | RuntimeException _) {
                return null;
            }
        }

        private static Object child(Object node, String token) {
            if (node instanceof Map<?, ?> map) {
                return map.get(token);
            }
            if (node instanceof List<?> list) {
                int index = Integer.parseInt(token);
                return index < list.size() ? list.get(index) : null;
            }
            return null;
        }
    }
}
