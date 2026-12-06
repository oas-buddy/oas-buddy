package no.maddin.oasbuddy.core.convert;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import no.maddin.oasbuddy.core.document.JsonNodes;
import no.maddin.oasbuddy.core.model.HttpMethod;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.stream.Stream;

/**
 * Visits the OAS objects of a document by kind — path items, operations, parameters, media types,
 * … — wherever OAS puts them: under {@code paths}, {@code webhooks}, {@code components} and inside
 * callbacks, at any depth. The counterpart of {@code SchemaWalker} for everything that is not a
 * Schema Object (schemas themselves are not entered).
 *
 * <p>A parent is visited before its children, and the children are looked up after the visit, so a
 * visitor may set a key aside (rename it to an {@code x-} extension) and the walk then does not
 * enter it. An {@code x-} extension is never entered, and neither is a Reference Object's target:
 * a {@code {$ref: …}} entry is visited as the kind it stands for, and has no children.
 */
final class OasObjects {

    /** Receives each object with the field names leading to it ({@code [i]} for an array element). */
    interface Visitor {
        // Every walk so far needs every kind, so there are no empty defaults to override selectively.
        void root(ObjectNode root);

        void components(ObjectNode components, List<String> location);

        void pathItem(ObjectNode pathItem, List<String> location);

        /**
         * Called once per {@code parameters} array, before its parameters are visited, with the
         * object holding it (a path item or an operation) and the array's own location.
         */
        void parameters(ObjectNode parent, ArrayNode parameters, List<String> location);

        void parameter(ObjectNode parameter, List<String> location);

        void header(ObjectNode header, List<String> location);

        void response(ObjectNode response, List<String> location);

        void mediaType(ObjectNode mediaType, List<String> location);

        void encoding(ObjectNode encoding, List<String> location);

        void example(ObjectNode example, List<String> location);

        void server(ObjectNode server, List<String> location);

        void tag(ObjectNode tag, List<String> location);

        void securityScheme(ObjectNode scheme, List<String> location);
    }

    /** The operations of a path item: the fixed fields, and {@code query}, which OAS 3.2 added. */
    static final List<String> OPERATIONS = Stream.concat(
            Arrays.stream(HttpMethod.values()).map(HttpMethod::fieldName), Stream.of("query")).toList();
    static final String ADDITIONAL_OPERATIONS = "additionalOperations";

    private static final String CONTENT = "content";
    private static final String EXAMPLES = "examples";
    private static final String HEADERS = "headers";
    private static final String PARAMETERS = "parameters";
    private static final String SERVERS = "servers";
    private static final String ENCODING = "encoding";
    private static final String ITEM_ENCODING = "itemEncoding";
    private static final String PREFIX_ENCODING = "prefixEncoding";

    private final Visitor visitor;
    private final Deque<String> location = new ArrayDeque<>();

    private OasObjects(Visitor visitor) {
        this.visitor = visitor;
    }

    static void walk(ObjectNode root, Visitor visitor) {
        new OasObjects(visitor).walkRoot(root);
    }

    private void walkRoot(ObjectNode root) {
        visitor.root(root);
        array(root, SERVERS, this::server);
        array(root, "tags", node -> visitor.tag(node, here()));
        map(root, "paths", this::pathItem);
        map(root, "webhooks", this::pathItem);
        if (root.get("components") instanceof ObjectNode components) {
            descend("components", () -> components(components));
        }
    }

    private void components(ObjectNode components) {
        visitor.components(components, here());
        map(components, "responses", this::response);
        map(components, PARAMETERS, this::parameter);
        map(components, EXAMPLES, this::example);
        map(components, "requestBodies", this::requestBody);
        map(components, HEADERS, this::header);
        map(components, "securitySchemes", node -> visitor.securityScheme(node, here()));
        map(components, "callbacks", this::callback);
        map(components, "pathItems", this::pathItem);
        map(components, "mediaTypes", this::mediaType);
    }

    private void pathItem(ObjectNode pathItem) {
        visitor.pathItem(pathItem, here());
        array(pathItem, SERVERS, this::server);
        parameters(pathItem);
        for (String method : OPERATIONS) {
            if (pathItem.get(method) instanceof ObjectNode operation) {
                descend(method, () -> operation(operation));
            }
        }
        map(pathItem, ADDITIONAL_OPERATIONS, this::operation);
    }

    private void operation(ObjectNode operation) {
        parameters(operation);
        if (operation.get("requestBody") instanceof ObjectNode body) {
            descend("requestBody", () -> requestBody(body));
        }
        map(operation, "responses", this::response);
        map(operation, "callbacks", this::callback);
        array(operation, SERVERS, this::server);
    }

    private void parameters(ObjectNode parent) {
        if (parent.get(PARAMETERS) instanceof ArrayNode parameters) {
            descend(PARAMETERS, () -> {
                visitor.parameters(parent, parameters, here());
                for (int i = 0; i < parameters.size(); i++) {
                    if (parameters.get(i) instanceof ObjectNode parameter) {
                        descend("[" + i + "]", () -> parameter(parameter));
                    }
                }
            });
        }
    }

    private void parameter(ObjectNode parameter) {
        visitor.parameter(parameter, here());
        map(parameter, EXAMPLES, this::example);
        map(parameter, CONTENT, this::mediaType);
    }

    private void header(ObjectNode header) {
        visitor.header(header, here());
        map(header, EXAMPLES, this::example);
        map(header, CONTENT, this::mediaType);
    }

    private void requestBody(ObjectNode body) {
        map(body, CONTENT, this::mediaType);
    }

    private void response(ObjectNode response) {
        visitor.response(response, here());
        map(response, HEADERS, this::header);
        map(response, CONTENT, this::mediaType);
    }

    private void callback(ObjectNode callback) {
        for (String expression : JsonNodes.fieldNames(callback)) {
            if (!isExtension(expression) && callback.get(expression) instanceof ObjectNode pathItem) {
                descend(expression, () -> pathItem(pathItem));
            }
        }
    }

    private void mediaType(ObjectNode mediaType) {
        visitor.mediaType(mediaType, here());
        map(mediaType, EXAMPLES, this::example);
        encodings(mediaType);
    }

    /** A media type and (since 3.2) an encoding hold encodings by name, for items, and by position. */
    private void encodings(ObjectNode parent) {
        map(parent, ENCODING, this::encoding);
        if (parent.get(ITEM_ENCODING) instanceof ObjectNode item) {
            descend(ITEM_ENCODING, () -> encoding(item));
        }
        array(parent, PREFIX_ENCODING, this::encoding);
    }

    private void encoding(ObjectNode encoding) {
        visitor.encoding(encoding, here());
        map(encoding, HEADERS, this::header);
        encodings(encoding);
    }

    private void example(ObjectNode example) {
        visitor.example(example, here());
    }

    private void server(ObjectNode server) {
        visitor.server(server, here());
    }

    private interface Kind {
        void walk(ObjectNode node);
    }

    /** Each object entry of the map at {@code parent.field}, skipping {@code x-} keys. */
    private void map(ObjectNode parent, String field, Kind kind) {
        if (!(parent.get(field) instanceof ObjectNode map)) {
            return;
        }
        descend(field, () -> {
            for (String name : JsonNodes.fieldNames(map)) {
                if (!isExtension(name) && map.get(name) instanceof ObjectNode entry) {
                    descend(name, () -> kind.walk(entry));
                }
            }
        });
    }

    /** Each object element of the array at {@code parent.field}. */
    private void array(ObjectNode parent, String field, Kind kind) {
        if (!(parent.get(field) instanceof ArrayNode array)) {
            return;
        }
        descend(field, () -> {
            for (int i = 0; i < array.size(); i++) {
                if (array.get(i) instanceof ObjectNode element) {
                    descend("[" + i + "]", () -> kind.walk(element));
                }
            }
        });
    }

    private void descend(String segment, Runnable body) {
        location.addLast(segment);
        try {
            body.run();
        } finally {
            location.removeLast();
        }
    }

    private List<String> here() {
        return List.copyOf(location);
    }

    private static boolean isExtension(String key) {
        return key.startsWith("x-");
    }
}
