package no.maddin.oasbuddy.core.document;

import no.maddin.oasbuddy.core.convert.OasConverter;
import no.maddin.oasbuddy.core.model.HttpMethod;
import no.maddin.oasbuddy.core.model.Operation;
import no.maddin.oasbuddy.core.model.Parameter;
import no.maddin.oasbuddy.core.model.PathItem;
import no.maddin.oasbuddy.core.model.SchemaReferences;
import no.maddin.oasbuddy.core.model.Server;
import no.maddin.oasbuddy.core.model.TagUsages;
import no.maddin.oasbuddy.core.validation.OasValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * A hand-edited file may hold an object, an array or a number where a string or a flag belongs.
 * Jackson 3's bare value accessors throw on those where Jackson 2's returned a default (#103), so
 * reading, validating and converting such a document must still work — the editor edits invalid
 * documents.
 */
class WrongTypedValuesTest {

    private static final String DOCUMENT = """
            openapi: %s
            info:
              title: {not: a string}
              version: [1]
            servers:
              - url: 42
            tags:
              - name: {odd: true}
            paths:
              /pets:
                get:
                  tags: [{odd: true}, 7]
                  deprecated: {not: a flag}
                  parameters:
                    - name: [a]
                      in: {not: a location}
                      style: 3
                      schema:
                        type: {not: a type}
                        nullable: yes
                        $ref: {not: a reference}
                  responses:
                    '200':
                      description: 200
                      content:
                        application/json:
                          schema:
                            $ref: 42
            components:
              schemas:
                Pet:
                  type: [string, {odd: true}]
                  minLength: {not: a number}
                  maxLength: 1
              securitySchemes:
                Key:
                  type: {not: a type}
                  in: [header]
            """;

    @ParameterizedTest
    @EnumSource(OasVersion.class)
    void readingValidatingAndConvertingDoNotThrow(OasVersion version) {
        OasDocument document = DocumentReader.read(DOCUMENT.formatted(version.newDocumentVersion()),
                DocumentFormat.YAML);

        assertEquals("", document.getInfo().getTitle(), "an object reads as no text, as in Jackson 2");
        assertEquals("42", document.getServers().all().stream().map(Server::getUrl).findFirst().orElseThrow());
        PathItem pets = document.getPaths().getPathItem("/pets");
        Operation get = pets.getOperation(HttpMethod.GET);
        assertFalse(get.isDeprecated());
        Parameter parameter = get.getParameters().all().getFirst();
        assertEquals("", parameter.getIn());
        parameter.findSchema().isNullable();
        TagUsages.find(document, "pets");
        SchemaReferences.find(document, "Pet");

        assertFalse(new OasValidator().validate(document).messages().isEmpty());
        for (OasVersion target : OasConverter.standard().targets(version)) {
            OasConverter.standard().convert(document, target);
        }
    }

    @Test
    void textAndFlagHelpersFallBackForEveryNodeKind() {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.putObject("object");
        node.putArray("array");
        node.put("number", 3);
        node.putNull("null");
        node.put("string", "x");

        assertEquals(List.of("", "", "3", "x"), List.of(JsonNodes.text(node, "object"), JsonNodes.text(node, "array"),
                JsonNodes.text(node, "number"), JsonNodes.text(node, "string")));
        assertNull(JsonNodes.text(node, "null"));
        assertNull(JsonNodes.text(node, "missing"));
        assertEquals(List.of(false, false, true, false), List.of(JsonNodes.bool(node, "object"),
                JsonNodes.bool(node, "array"), JsonNodes.bool(node, "number"), JsonNodes.bool(node, "string")));
    }
}
