package no.maddin.oasbuddy.core.model;

import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import no.maddin.oasbuddy.core.document.DocumentFormat;
import no.maddin.oasbuddy.core.document.DocumentReader;
import no.maddin.oasbuddy.core.document.JsonNodes;
import no.maddin.oasbuddy.core.document.OasDocument;
import no.maddin.oasbuddy.core.document.OasVersion;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The fields OAS 3.2 added to objects the facade already covers: each reads, writes and clears. */
class Oas32FieldsTest {

    private final OasDocument document = DocumentReader.read("""
            openapi: 3.2.0
            info: {title: t, version: '1'}
            paths: {}
            """, DocumentFormat.YAML);

    @Test
    void selfGoesRightAfterOpenapiAndIsRemovedByNull() {
        document.setSelf("https://example.com/api");

        assertEquals(List.of("openapi", "$self", "info", "paths"), JsonNodes.fieldNames(document.getRoot()));
        assertEquals("https://example.com/api", document.getSelf());

        document.setSelf("https://example.com/v2");
        assertEquals(List.of("openapi", "$self", "info", "paths"), JsonNodes.fieldNames(document.getRoot()),
                "changing it keeps its place");

        document.setSelf(null);
        assertNull(document.getSelf());
        assertFalse(document.getRoot().has("$self"));
    }

    @Test
    void responseSummary() {
        ApiResponse response = new ApiResponse(object());

        response.setSummary("Pets");
        assertEquals("Pets", response.getSummary());
        assertFalse(response.isEmpty(), "a summary is something to lose");

        response.setSummary(null);
        assertTrue(response.isEmpty());
    }

    @Test
    void serverName() {
        Server server = new Server(object());

        server.setName("production");
        assertEquals("production", server.getName());

        server.setName(null);
        assertNull(server.getName());
    }

    @Test
    void tagSummaryParentAndKind() {
        ObjectNode node = object();
        Tag tag = new Tag(node);

        tag.setSummary("Cats");
        tag.setParent("pets");
        tag.setKind("nav");
        assertEquals(List.of("Cats", "pets", "nav"), List.of(tag.getSummary(), tag.getParent(), tag.getKind()));
        assertTrue(Tag.KNOWN_KINDS.contains("nav"));

        tag.setSummary(null);
        tag.setParent(null);
        tag.setKind(null);
        assertTrue(node.isEmpty());
    }

    @Test
    void exampleDataAndSerializedValue() {
        ObjectNode node = object();
        Example example = new Example(node);

        example.setDataValue(IntNode.valueOf(5));
        example.setSerializedValue("5");
        assertEquals(IntNode.valueOf(5), example.getDataValue());
        assertEquals("5", example.getSerializedValue());

        example.setDataValue(null);
        example.setSerializedValue(null);
        assertTrue(node.isEmpty());
    }

    @Test
    void mediaTypeDescription() {
        MediaType mediaType = new MediaType(object());

        mediaType.setDescription("One pet per line");
        assertEquals("One pet per line", mediaType.getDescription());

        mediaType.setDescription(null);
        assertNull(mediaType.getDescription());
    }

    @Test
    void headerAllowReservedWritesOnlyTrue() {
        ObjectNode node = object();
        Header header = new Header(node);

        header.setAllowReserved(true);
        assertTrue(header.isAllowReserved());

        header.setAllowReserved(false);
        assertFalse(node.has("allowReserved"));
    }

    @Test
    void securitySchemeDeprecatedAndMetadataUrl() {
        ObjectNode node = object();
        SecurityScheme scheme = new SecurityScheme(node);
        scheme.setType("oauth2");

        scheme.setDeprecated(true);
        scheme.setOauth2MetadataUrl("https://auth.example.com/.well-known/oauth-authorization-server");
        assertTrue(scheme.isDeprecated());
        assertEquals("https://auth.example.com/.well-known/oauth-authorization-server",
                scheme.getOauth2MetadataUrl());

        scheme.setDeprecated(false);
        assertFalse(node.has("deprecated"));

        scheme.setType("http");
        assertNull(scheme.getOauth2MetadataUrl(), "an oauth2 field, dropped with the type like flows");
    }

    @Test
    void theDeviceAuthorizationFlowExistsFrom32() {
        assertEquals(OAuthFlows.FLOW_NAMES, OAuthFlows.flowNames(OasVersion.V3_1));
        assertEquals(List.of("implicit", "password", "clientCredentials", "authorizationCode", "deviceAuthorization"),
                OAuthFlows.flowNames(OasVersion.V3_2));
        assertEquals(List.of(OAuthFlowUrl.DEVICE_AUTHORIZATION_URL, OAuthFlowUrl.TOKEN_URL, OAuthFlowUrl.REFRESH_URL),
                OAuthFlows.urlsOf(OAuthFlows.DEVICE_AUTHORIZATION));

        OAuthFlow flow = new SecurityScheme(object()).getFlows().addFlow(OAuthFlows.DEVICE_AUTHORIZATION);
        assertTrue(flow.isEmpty());
        flow.setUrl(OAuthFlowUrl.DEVICE_AUTHORIZATION_URL, "https://auth.example.com/device");
        assertFalse(flow.isEmpty(), "the device URL counts as something to lose");
    }

    private static ObjectNode object() {
        return JsonNodeFactory.instance.objectNode();
    }
}
