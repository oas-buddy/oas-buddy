package no.maddin.oasbuddy.core.model;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import no.maddin.oasbuddy.core.document.DocumentFormat;
import no.maddin.oasbuddy.core.document.DocumentReader;
import no.maddin.oasbuddy.core.document.DocumentWriter;
import no.maddin.oasbuddy.core.document.OasDocument;
import no.maddin.oasbuddy.core.document.OasVersion;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParameterSerializationTest {

    private final ObjectNode node = JsonNodeFactory.instance.objectNode();
    private final Parameter parameter = new Parameter(node);

    @Test
    void theSpecStatesWhichStylesEachLocationAllowsAndTheirDefaults() {
        assertEquals(List.of("matrix", "label", "simple"), ParameterStyles.validFor("path", OasVersion.V3_0));
        assertEquals(List.of("form", "spaceDelimited", "pipeDelimited", "deepObject"),
                ParameterStyles.validFor("query", OasVersion.V3_0));
        assertEquals(List.of("simple"), ParameterStyles.validFor("header", OasVersion.V3_0));
        assertEquals(List.of("form"), ParameterStyles.validFor("cookie", OasVersion.V3_0));
        assertTrue(ParameterStyles.validFor("nowhere", OasVersion.V3_0).isEmpty());

        assertEquals("simple", ParameterStyles.defaultFor("path"));
        assertEquals("form", ParameterStyles.defaultFor("query"));
        assertEquals("simple", ParameterStyles.defaultFor("header"));
        assertEquals("form", ParameterStyles.defaultFor("cookie"));
        assertNull(ParameterStyles.defaultFor("nowhere"));

        assertTrue(ParameterStyles.defaultExplode("form"));
        assertFalse(ParameterStyles.defaultExplode("simple"));
        assertFalse(ParameterStyles.defaultExplode("deepObject"));
    }

    @Test
    void changingInDropsAStyleTheNewLocationDoesNotAllow() {
        parameter.setIn("query");
        parameter.setStyle("deepObject");

        parameter.changeIn("path", OasVersion.V3_0);
        assertNull(parameter.getStyle());

        parameter.setStyle("matrix");
        parameter.changeIn("path", OasVersion.V3_0);
        assertEquals("matrix", parameter.getStyle(), "still valid, kept");
    }

    @Test
    void changingAwayFromQueryDropsAllowReservedAndAllowEmptyValue() {
        parameter.setIn("query");
        parameter.setAllowReserved(true);
        parameter.setAllowEmptyValue(true);

        parameter.changeIn("header", OasVersion.V3_1);

        assertFalse(node.has("allowReserved"));
        assertFalse(node.has("allowEmptyValue"));
    }

    /** OAS 3.2 allows allowReserved in every location; allowEmptyValue stays a query parameter's. */
    @Test
    void in32ChangingAwayFromQueryKeepsAllowReserved() {
        parameter.setIn("query");
        parameter.setAllowReserved(true);
        parameter.setAllowEmptyValue(true);

        parameter.changeIn("header", OasVersion.V3_2);

        assertTrue(parameter.isAllowReserved());
        assertFalse(node.has("allowEmptyValue"));
        assertTrue(ParameterStyles.allowsReserved("cookie", OasVersion.V3_2));
        assertFalse(ParameterStyles.allowsReserved("cookie", OasVersion.V3_1));
        assertFalse(ParameterStyles.allowsReserved("nowhere", OasVersion.V3_2));
    }

    /** The cookie style exists from 3.2 on; leaving cookie drops it as any style the location lacks. */
    @Test
    void theCookieStyleIsValidFrom32() {
        assertEquals(List.of("form", "cookie"), ParameterStyles.validFor("cookie", OasVersion.V3_2));
        parameter.setIn("cookie");
        parameter.setStyle("cookie");

        parameter.changeIn("cookie", OasVersion.V3_2);
        assertEquals("cookie", parameter.getStyle(), "still valid in 3.2, kept");

        parameter.changeIn("query", OasVersion.V3_2);
        assertNull(parameter.getStyle());
    }

    @Test
    void setInSetsOnlyTheLocation() {
        parameter.setIn("query");
        parameter.setStyle("deepObject");
        parameter.setAllowEmptyValue(true);

        parameter.setIn("path");

        assertEquals("deepObject", parameter.getStyle());
        assertTrue(node.has("allowEmptyValue"));
    }

    @Test
    void anUnknownLocationTouchesNothing() {
        parameter.setIn("query");
        parameter.setStyle("form");
        parameter.setAllowReserved(true);

        parameter.changeIn("typo", OasVersion.V3_0);

        assertEquals("form", parameter.getStyle());
        assertTrue(parameter.isAllowReserved());
    }

    @Test
    void explodeIsTriStateAndFlagsWriteOnlyTrue() {
        assertNull(parameter.getExplode());
        parameter.setExplode(false);
        assertEquals(Boolean.FALSE, parameter.getExplode());
        parameter.setExplode(null);
        assertFalse(node.has("explode"));

        parameter.setDeprecated(true);
        assertTrue(parameter.isDeprecated());
        parameter.setDeprecated(false);
        assertFalse(node.has("deprecated"));
    }

    @Test
    void readingAddsNothing() {
        parameter.isDeprecated();
        parameter.getExamples().names();
        parameter.hasContent();

        assertTrue(node.isEmpty());
    }

    @Test
    void aParameterUsingContentIsRecognisedAndItsContentReadable() {
        OasDocument document = DocumentReader.read("""
                {"openapi":"3.0.3","paths":{"/a":{"get":{"parameters":[
                  {"name":"filter","in":"query","content":{"application/json":{"schema":{"type":"object"}}}}]}}}}
                """, DocumentFormat.JSON);

        Parameter filter = document.getPaths().getPathItem("/a").getOperation(HttpMethod.GET)
                .getParameters().all().get(0);

        assertTrue(filter.hasContent());
        assertEquals(List.of("application/json"), filter.getContent().mediaTypes());
    }

    @Test
    void serializationDetailRoundTripsThroughYamlAndJson() {
        for (DocumentFormat format : DocumentFormat.values()) {
            OasDocument document = OasDocument.newDocument(format);
            Parameter tags = document.getPaths().addPath("/a").addOperation(HttpMethod.GET)
                    .getParameters().add("tags", "query");
            tags.setStyle("pipeDelimited");
            tags.setExplode(false);
            tags.setAllowReserved(true);
            tags.setDeprecated(true);
            tags.setExample(JsonNodeFactory.instance.textNode("a|b"));
            tags.getExamples().add("two").setSummary("Two tags");

            OasDocument reloaded = DocumentReader.read(DocumentWriter.write(document), format);

            assertEquals(document.getRoot(), reloaded.getRoot());
        }
    }
}
