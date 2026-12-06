package no.maddin.oasbuddy.core.convert;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import no.maddin.oasbuddy.core.document.JsonNodes;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.document.SchemaWalker;
import no.maddin.oasbuddy.core.model.ComponentReferences;

import java.util.List;

/**
 * OAS 3.1 → 3.2. Every 3.1 document is a valid 3.2 document apart from its version, so this step
 * loses nothing and reports nothing: it bumps the version and restores what {@link Oas32To31} set
 * aside, so converting 3.2 → 3.1 → 3.2 gives back the original, key order included.
 */
public final class Oas31To32 implements ConversionStep {

    @Override
    public OasVersion from() {
        return OasVersion.V3_1;
    }

    @Override
    public OasVersion to() {
        return OasVersion.V3_2;
    }

    @Override
    public List<Conflict> apply(ObjectNode root) {
        OasObjects.walk(root, new Restore());
        SchemaWalker.walk(root, (schema, location) -> {
            Kept.restore(schema.get(Oas32To31.DISCRIMINATOR), List.of(Oas32To31.DEFAULT_MAPPING));
            Kept.restore(schema.get(Oas32To31.XML), List.of(Oas32To31.NODE_TYPE));
        });
        root.put("openapi", OasVersion.V3_2.newDocumentVersion());
        return List.of();
    }

    private static final class Restore implements OasObjects.Visitor {

        private static final String KEPT_PARAMETERS = Kept.name(Oas32To31.PARAMETERS);

        @Override
        public void root(ObjectNode root) {
            Kept.restore(root, List.of(Oas32To31.SELF));
        }

        @Override
        public void components(ObjectNode components, List<String> location) {
            Kept.restore(components, List.of(Oas32To31.MEDIA_TYPES));
            if (!(components.get(KEPT_PARAMETERS) instanceof ObjectNode moved)) {
                return;
            }
            ObjectNode parameters = JsonNodes.objectChild(components, Oas32To31.PARAMETERS);
            for (String name : JsonNodes.fieldNames(moved)) {
                if (!parameters.has(name)) {
                    parameters.set(name, moved.remove(name));
                }
            }
            if (moved.isEmpty()) {
                components.remove(KEPT_PARAMETERS);
            }
        }

        @Override
        public void pathItem(ObjectNode pathItem, List<String> location) {
            Kept.restore(pathItem, Oas32To31.PATH_ITEM_KEYWORDS);
        }

        /** Puts each moved querystring parameter back at the index it was taken from. */
        @Override
        public void parameters(ObjectNode parent, ArrayNode parameters, List<String> location) {
            if (!(parent.get(KEPT_PARAMETERS) instanceof ObjectNode moved)) {
                return;
            }
            for (String index : JsonNodes.fieldNames(moved)) {
                JsonNode parameter = moved.get(index);
                String name = ComponentReferences.nameOf(KEPT_PARAMETERS, parameter.path(Oas32To31.REF).asText(null));
                if (name != null) {
                    ((ObjectNode) parameter).put(Oas32To31.REF, ComponentReferences.ref(Oas32To31.PARAMETERS, name));
                }
                int at = parseIndex(index);
                if (at >= 0 && at <= parameters.size()) {
                    parameters.insert(at, parameter);
                } else {
                    parameters.add(parameter);
                }
            }
            parent.remove(KEPT_PARAMETERS);
        }

        private static int parseIndex(String index) {
            try {
                return Integer.parseInt(index);
            } catch (NumberFormatException e) {
                return -1;
            }
        }

        @Override
        public void parameter(ObjectNode parameter, List<String> location) {
            Kept.restore(parameter, List.of(Oas32To31.ALLOW_RESERVED, Oas32To31.STYLE));
        }

        @Override
        public void header(ObjectNode header, List<String> location) {
            Kept.restore(header, List.of(Oas32To31.ALLOW_RESERVED));
        }

        @Override
        public void response(ObjectNode response, List<String> location) {
            Kept.restore(response, Oas32To31.RESPONSE_KEYWORDS);
        }

        @Override
        public void mediaType(ObjectNode mediaType, List<String> location) {
            Kept.restore(mediaType, Oas32To31.MEDIA_TYPE_KEYWORDS);
        }

        @Override
        public void encoding(ObjectNode encoding, List<String> location) {
            Kept.restore(encoding, Oas32To31.ENCODING_KEYWORDS);
        }

        @Override
        public void example(ObjectNode example, List<String> location) {
            Kept.restore(example, Oas32To31.EXAMPLE_KEYWORDS);
        }

        @Override
        public void server(ObjectNode server, List<String> location) {
            Kept.restore(server, Oas32To31.SERVER_KEYWORDS);
        }

        @Override
        public void tag(ObjectNode tag, List<String> location) {
            Kept.restore(tag, Oas32To31.TAG_KEYWORDS);
        }

        @Override
        public void securityScheme(ObjectNode scheme, List<String> location) {
            Kept.restore(scheme, Oas32To31.SECURITY_SCHEME_KEYWORDS);
            Kept.restore(scheme.get(Oas32To31.FLOWS), List.of(Oas32To31.DEVICE_AUTHORIZATION));
        }
    }
}
