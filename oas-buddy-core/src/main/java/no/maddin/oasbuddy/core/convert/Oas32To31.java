package no.maddin.oasbuddy.core.convert;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import no.maddin.oasbuddy.core.document.JsonNodes;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.document.SchemaWalker;
import no.maddin.oasbuddy.core.model.ComponentReferences;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * OAS 3.2 → 3.1. 3.2 only adds to 3.1, so nothing is respelled: what 3.1 cannot hold is set aside
 * as {@code x-oasbuddy-<keyword>} and reported (see {@link Kept}), and {@link Oas31To32} puts it
 * back.
 *
 * <p>Set aside in place: the root's {@code $self}; {@code components.mediaTypes}; a path item's
 * {@code query} operation and {@code additionalOperations}; a response's {@code summary}; a media
 * type's {@code description}, {@code itemSchema}, {@code itemEncoding}, {@code prefixEncoding}, and
 * its {@code $ref} (3.1 media types cannot be references); an encoding's nested {@code encoding},
 * {@code itemEncoding}, {@code prefixEncoding}; an example's {@code dataValue} and
 * {@code serializedValue}; a server's {@code name}; a tag's {@code summary}, {@code parent},
 * {@code kind}; a security scheme's {@code deprecated} and {@code oauth2MetadataUrl}, and the
 * {@code deviceAuthorization} flow; {@code allowReserved} on a header or on a parameter not in the
 * query; the cookie parameter style {@code cookie}; and in schemas, {@code discriminator.defaultMapping}
 * and {@code xml.nodeType}.
 *
 * <p>A parameter {@code in: querystring} cannot stay in a {@code parameters} array, where 3.1 would
 * reject its location: it moves to {@code x-oasbuddy-parameters} right after the array, under its
 * index, so it goes back to the same position. The moves happen after the walk, so every conflict
 * names a parameter by its index in the 3.2 document. A querystring component parameter moves to
 * {@code components.x-oasbuddy-parameters}, and a reference to it moves with the referring entry,
 * rewritten to point at the component's new place so that it still resolves.
 */
public final class Oas32To31 implements ConversionStep {

    static final String SELF = "$self";
    static final String MEDIA_TYPES = "mediaTypes";
    static final List<String> PATH_ITEM_KEYWORDS = List.of("query", OasObjects.ADDITIONAL_OPERATIONS);
    static final List<String> RESPONSE_KEYWORDS = List.of("summary");
    static final List<String> MEDIA_TYPE_KEYWORDS =
            List.of("$ref", "description", "itemSchema", "itemEncoding", "prefixEncoding");
    static final List<String> ENCODING_KEYWORDS = List.of("encoding", "itemEncoding", "prefixEncoding");
    static final List<String> EXAMPLE_KEYWORDS = List.of("dataValue", "serializedValue");
    static final List<String> SERVER_KEYWORDS = List.of("name");
    static final List<String> TAG_KEYWORDS = List.of("summary", "parent", "kind");
    static final List<String> SECURITY_SCHEME_KEYWORDS = List.of("deprecated", "oauth2MetadataUrl");
    static final String FLOWS = "flows";
    static final String DEVICE_AUTHORIZATION = "deviceAuthorization";
    static final String ALLOW_RESERVED = "allowReserved";
    static final String STYLE = "style";
    static final String DISCRIMINATOR = "discriminator";
    static final String DEFAULT_MAPPING = "defaultMapping";
    static final String XML = "xml";
    static final String NODE_TYPE = "nodeType";
    static final String PARAMETERS = "parameters";

    private static final String NOT_IN_31 = " does not exist in OAS 3.1";
    private static final String IN = "in";
    private static final String QUERYSTRING = "querystring";
    private static final String COOKIE = "cookie";
    static final String REF = "$ref";

    @Override
    public OasVersion from() {
        return OasVersion.V3_2;
    }

    @Override
    public OasVersion to() {
        return OasVersion.V3_1;
    }

    @Override
    public List<Conflict> apply(ObjectNode root) {
        List<Conflict> conflicts = new ArrayList<>();
        Set<String> querystringComponents = querystringComponents(root);
        List<Runnable> moves = new ArrayList<>();
        OasObjects.walk(root, new SetAside(querystringComponents, moves, conflicts));
        moves.forEach(Runnable::run);
        SchemaWalker.walk(root, (schema, location) -> {
            setAsideIn(schema, DISCRIMINATOR, DEFAULT_MAPPING, location, conflicts);
            setAsideIn(schema, XML, NODE_TYPE, location, conflicts);
        });
        root.put("openapi", OasVersion.V3_1.newDocumentVersion());
        return conflicts;
    }

    /** The {@code components.parameters} entries that are {@code in: querystring}. */
    private static Set<String> querystringComponents(ObjectNode root) {
        Set<String> names = new HashSet<>();
        JsonNode parameters = root.path("components").path(PARAMETERS);
        for (String name : JsonNodes.fieldNames(parameters)) {
            if (isQuerystring(parameters.get(name))) {
                names.add(name);
            }
        }
        return names;
    }

    private static boolean isQuerystring(JsonNode parameter) {
        return QUERYSTRING.equals(parameter.path(IN).asText());
    }

    private static void setAsideIn(ObjectNode schema, String object, String keyword, List<String> location,
                                   List<Conflict> conflicts) {
        if (schema.get(object) instanceof ObjectNode child) {
            Kept.setAside(child, keyword, Kept.append(location, object),
                    object + "." + keyword + NOT_IN_31, null, conflicts);
        }
    }

    private static void setAsideAll(ObjectNode node, List<String> keywords, String kind, List<String> location,
                                    List<Conflict> conflicts) {
        for (String keyword : keywords) {
            Kept.setAside(node, keyword, location, "the " + kind + " field " + keyword + NOT_IN_31, null,
                    conflicts);
        }
    }

    /** Moving a querystring parameter out of its array is deferred to {@code moves}; see the class doc. */
    private record SetAside(Set<String> querystringComponents, List<Runnable> moves, List<Conflict> conflicts)
            implements OasObjects.Visitor {

        @Override
        public void root(ObjectNode root) {
            Kept.setAside(root, SELF, List.of(), SELF + NOT_IN_31, null, conflicts);
        }

        @Override
        public void components(ObjectNode components, List<String> location) {
            Kept.setAside(components, MEDIA_TYPES, location, "components.mediaTypes" + NOT_IN_31,
                    "media types referring to them are kept aside too", conflicts);
            if (!(components.get(PARAMETERS) instanceof ObjectNode parameters)) {
                return;
            }
            for (String name : querystringComponents) {
                String kept = Kept.name(PARAMETERS);
                JsonNodes.objectChild(components, kept).set(name, parameters.remove(name));
                conflicts.add(Conflict.at(Kept.append(location, PARAMETERS, name),
                        "querystring parameters" + NOT_IN_31, "kept under components → " + kept
                                + ", together with every parameter list entry referring to it"));
            }
        }

        @Override
        public void pathItem(ObjectNode pathItem, List<String> location) {
            Kept.setAside(pathItem, "query", location, "the QUERY method" + NOT_IN_31, null, conflicts);
            Kept.setAside(pathItem, OasObjects.ADDITIONAL_OPERATIONS, location,
                    "additionalOperations" + NOT_IN_31, null, conflicts);
        }

        @Override
        public void parameters(ObjectNode parent, ArrayNode parameters, List<String> location) {
            List<Integer> querystring = new ArrayList<>();
            for (int i = 0; i < parameters.size(); i++) {
                if (isQuerystring(parameters.get(i)) || referredName(parameters.get(i)) != null) {
                    querystring.add(i);
                    conflicts.add(Conflict.at(Kept.append(location, "[" + i + "]"),
                            "querystring parameters" + NOT_IN_31, "kept as " + Kept.name(PARAMETERS)));
                }
            }
            if (!querystring.isEmpty()) {
                moves.add(() -> moveOut(parent, parameters, querystring));
            }
        }

        /** Removes the entries at {@code indexes} (ascending) and keeps them under their index. */
        private void moveOut(ObjectNode parent, ArrayNode parameters, List<Integer> indexes) {
            ObjectNode moved = parent.objectNode();
            for (int index : indexes) {
                JsonNode parameter = parameters.get(index);
                String name = referredName(parameter);
                if (name != null) {
                    ((ObjectNode) parameter).put(REF, ComponentReferences.ref(Kept.name(PARAMETERS), name));
                }
                moved.set(Integer.toString(index), parameter);
            }
            for (int i = indexes.size() - 1; i >= 0; i--) {
                parameters.remove(indexes.get(i).intValue());
            }
            JsonNodes.setAfter(parent, PARAMETERS, Kept.name(PARAMETERS), moved);
        }

        /** The querystring component this entry refers to, or {@code null}. */
        private String referredName(JsonNode parameter) {
            String name = ComponentReferences.nameOf(PARAMETERS, parameter.path(REF).asText(null));
            return name != null && querystringComponents.contains(name) ? name : null;
        }

        @Override
        public void parameter(ObjectNode parameter, List<String> location) {
            String in = parameter.path(IN).asText();
            if (!"query".equals(in)) {
                Kept.setAside(parameter, ALLOW_RESERVED, location,
                        "allowReserved on a parameter not in the query" + NOT_IN_31, null, conflicts);
            }
            if (COOKIE.equals(in) && COOKIE.equals(parameter.path(STYLE).asText())) {
                Kept.setAside(parameter, STYLE, location, "the cookie parameter style cookie" + NOT_IN_31,
                        "the parameter falls back to style form", conflicts);
            }
        }

        @Override
        public void header(ObjectNode header, List<String> location) {
            Kept.setAside(header, ALLOW_RESERVED, location, "allowReserved on a header" + NOT_IN_31, null,
                    conflicts);
        }

        @Override
        public void response(ObjectNode response, List<String> location) {
            setAsideAll(response, RESPONSE_KEYWORDS, "response", location, conflicts);
        }

        @Override
        public void mediaType(ObjectNode mediaType, List<String> location) {
            setAsideAll(mediaType, MEDIA_TYPE_KEYWORDS, "media type", location, conflicts);
        }

        @Override
        public void encoding(ObjectNode encoding, List<String> location) {
            setAsideAll(encoding, ENCODING_KEYWORDS, "encoding", location, conflicts);
        }

        @Override
        public void example(ObjectNode example, List<String> location) {
            setAsideAll(example, EXAMPLE_KEYWORDS, "example", location, conflicts);
        }

        @Override
        public void server(ObjectNode server, List<String> location) {
            setAsideAll(server, SERVER_KEYWORDS, "server", location, conflicts);
        }

        @Override
        public void tag(ObjectNode tag, List<String> location) {
            setAsideAll(tag, TAG_KEYWORDS, "tag", location, conflicts);
        }

        @Override
        public void securityScheme(ObjectNode scheme, List<String> location) {
            setAsideAll(scheme, SECURITY_SCHEME_KEYWORDS, "security scheme", location, conflicts);
            if (scheme.get(FLOWS) instanceof ObjectNode flows) {
                Kept.setAside(flows, DEVICE_AUTHORIZATION, Kept.append(location, FLOWS),
                        "the deviceAuthorization OAuth flow" + NOT_IN_31, null, conflicts);
            }
        }
    }
}
