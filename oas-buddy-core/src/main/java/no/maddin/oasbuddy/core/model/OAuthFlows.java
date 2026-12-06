package no.maddin.oasbuddy.core.model;

import com.fasterxml.jackson.databind.node.ObjectNode;
import no.maddin.oasbuddy.core.document.JsonNodes;
import no.maddin.oasbuddy.core.document.LazyObjectNode;
import no.maddin.oasbuddy.core.document.OasVersion;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The {@code flows} object of an oauth2 security scheme: up to four named flows (five from OAS 3.2), each with its own
 * URLs and scopes.
 */
public final class OAuthFlows {

    /** The flows OAS 3.0 defines, in the order the spec lists them. */
    public static final List<String> FLOW_NAMES =
            List.of("implicit", "password", "clientCredentials", "authorizationCode");

    /** The device authorization flow (RFC 8628), which OAS 3.2 added. */
    public static final String DEVICE_AUTHORIZATION = "deviceAuthorization";

    /**
     * Which URLs each flow carries. Kept here rather than in the editor so the form renders what
     * the spec says instead of restating it: {@code implicit} has no token URL, and
     * {@code clientCredentials} has no authorization URL.
     */
    private static final Map<String, List<OAuthFlowUrl>> URLS_BY_FLOW = Map.of(
            "implicit", List.of(OAuthFlowUrl.AUTHORIZATION_URL, OAuthFlowUrl.REFRESH_URL),
            "password", List.of(OAuthFlowUrl.TOKEN_URL, OAuthFlowUrl.REFRESH_URL),
            "clientCredentials", List.of(OAuthFlowUrl.TOKEN_URL, OAuthFlowUrl.REFRESH_URL),
            "authorizationCode", List.of(OAuthFlowUrl.AUTHORIZATION_URL, OAuthFlowUrl.TOKEN_URL,
                    OAuthFlowUrl.REFRESH_URL),
            DEVICE_AUTHORIZATION, List.of(OAuthFlowUrl.DEVICE_AUTHORIZATION_URL, OAuthFlowUrl.TOKEN_URL,
                    OAuthFlowUrl.REFRESH_URL));

    private final LazyObjectNode node;

    public OAuthFlows(LazyObjectNode node) {
        this.node = node;
    }

    /** The flows a document of the given version can declare, in the order the spec lists them. */
    public static List<String> flowNames(OasVersion version) {
        if (!version.isAtLeast(OasVersion.V3_2)) {
            return FLOW_NAMES;
        }
        return Stream.concat(FLOW_NAMES.stream(), Stream.of(DEVICE_AUTHORIZATION)).toList();
    }

    /** The URLs the named flow defines, or empty for a name the spec does not know. */
    public static List<OAuthFlowUrl> urlsOf(String flowName) {
        return URLS_BY_FLOW.getOrDefault(flowName, List.of());
    }

    /** The flows actually present, in document order. */
    public List<String> names() {
        return JsonNodes.fieldNames(node.peek());
    }

    public OAuthFlow getFlow(String flowName) {
        ObjectNode existing = node.peek();
        return existing != null && existing.get(flowName) instanceof ObjectNode flowNode
                ? new OAuthFlow(flowNode)
                : null;
    }

    public OAuthFlow addFlow(String flowName) {
        return new OAuthFlow(JsonNodes.objectChild(node.create(), flowName));
    }

    public void removeFlow(String flowName) {
        ObjectNode existing = node.peek();
        if (existing != null) {
            existing.remove(flowName);
        }
    }

    /** Whether any flow is declared, i.e. whether discarding the object would lose something. */
    public boolean isEmpty() {
        return names().isEmpty();
    }
}
