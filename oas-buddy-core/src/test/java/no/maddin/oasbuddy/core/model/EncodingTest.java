package no.maddin.oasbuddy.core.model;

import no.maddin.oasbuddy.core.document.DocumentFormat;
import no.maddin.oasbuddy.core.document.DocumentReader;
import no.maddin.oasbuddy.core.document.OasDocument;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A media type's {@code encoding} (every version) and OAS 3.2's {@code itemEncoding} and {@code prefixEncoding}. */
class EncodingTest {

    @Test
    void readsAnEncodingMapWithEveryField() {
        OasDocument document = DocumentReader.read("""
                openapi: 3.0.3
                info: {title: t, version: '1'}
                paths:
                  /pets:
                    post:
                      requestBody:
                        content:
                          application/x-www-form-urlencoded:
                            encoding:
                              tags:
                                contentType: text/plain
                                style: pipeDelimited
                                explode: false
                                allowReserved: true
                                headers:
                                  X-Rate:
                                    schema: {type: integer}
                      responses:
                        '200': {description: ok}
                """, DocumentFormat.YAML);
        Encoding tags = document.getPaths().getPathItem("/pets").getOperation(HttpMethod.POST).getRequestBody()
                .getContent().get("application/x-www-form-urlencoded").getEncodingParts().getEncodings().get("tags");

        assertAll(
                () -> assertEquals("text/plain", tags.getContentType()),
                () -> assertEquals("pipeDelimited", tags.getStyle()),
                () -> assertEquals(Boolean.FALSE, tags.getExplode()),
                () -> assertTrue(tags.isAllowReserved()),
                () -> assertEquals(List.of("X-Rate"), tags.getHeaders().names()));
    }

    @Test
    void readingAddsNothingAndClearingRemovesTheKeys() {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        EncodingParts parts = new MediaType(node).getEncodingParts();

        assertAll(
                () -> assertFalse(parts.hasAny()),
                () -> assertEquals(List.of(), parts.getEncodings().names()),
                () -> assertNull(parts.findItemEncoding()),
                () -> assertEquals(List.of(), parts.getPrefixEncodings().all()),
                () -> assertTrue(node.isEmpty(), "reading adds nothing"));

        Encoding photo = parts.getEncodings().add("photo");
        photo.setContentType("image/png");
        photo.setStyle("form");
        photo.setExplode(true);
        photo.setAllowReserved(true);
        photo.setContentType(null);
        photo.setStyle(null);
        photo.setExplode(null);
        photo.setAllowReserved(false);
        assertTrue(photo.isEmpty(), "every field removed again");

        parts.getEncodings().remove("photo");
        assertTrue(node.isEmpty(), "no encoding: {} husk");
    }

    @Test
    void itemEncodingIsCreatedOnWriteAndReplacesANonObjectInPlace() {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("itemEncoding", "nonsense");
        node.putObject("schema");
        EncodingParts parts = new MediaType(node).getEncodingParts();

        assertNull(parts.findItemEncoding());
        parts.getItemEncoding().setContentType("application/json");

        assertEquals(List.of("itemEncoding", "schema"), List.copyOf(node.propertyNames()));
        assertEquals("application/json", parts.findItemEncoding().getContentType());
        parts.removeItemEncoding();
        assertFalse(node.has("itemEncoding"));
    }

    @Test
    void prefixEncodingsAreAddedInOrderAndRemovedByIdentity() {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        PrefixEncodings prefix = new MediaType(node).getEncodingParts().getPrefixEncodings();

        Encoding first = prefix.add();
        first.setContentType("application/json");
        Encoding second = prefix.add();
        second.setContentType("application/json");
        node.withArray("prefixEncoding").insert(1, "not an object");

        assertEquals(2, prefix.all().size(), "a non-object element is skipped");
        prefix.remove(prefix.all().get(1));
        assertEquals(List.of(first.getContentType()), prefix.all().stream().map(Encoding::getContentType).toList());
        assertEquals(2, node.get("prefixEncoding").size(), "the odd element stays where it was");

        node.withArray("prefixEncoding").remove(1);
        prefix.remove(prefix.all().getFirst());
        assertFalse(node.has("prefixEncoding"), "no prefixEncoding: [] husk");
    }

    /** OAS 3.2: an encoding nests the same three fields. */
    @Test
    void anEncodingNestsEncodingParts() {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        Encoding outer = new MediaType(node).getEncodingParts().getEncodings().add("parts");

        outer.getEncodingParts().getItemEncoding().setContentType("text/plain");
        outer.getEncodingParts().getEncodings().add("inner").setStyle("form");

        assertEquals("text/plain",
                node.get("encoding").get("parts").get("itemEncoding").get("contentType").asString(""));
        assertTrue(outer.getEncodingParts().hasAny());
    }
}
