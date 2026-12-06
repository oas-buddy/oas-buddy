package no.maddin.oasbuddy.core.validation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Constraint problems, as the validation panel reports them: ranges that admit no value come from
 * {@code ConstraintCheck}; a value of the wrong kind from the OAS schema.
 */
class ConstraintCheckTest {

    private final OasValidator validator = new OasValidator();

    @Test
    void aLowerBoundAboveItsUpperBoundIsReported() {
        List<String> messages = messages("""
                components:
                  schemas:
                    Name:
                      type: string
                      minLength: 10
                      maxLength: 2
                """);

        assertEquals(List.of("components.schemas.Name: minLength (10) is greater than maxLength (2),"
                + " so no value can satisfy it"), messages);
    }

    @Test
    void valuesOfTheWrongKindAreReported() {
        List<String> messages = messages("""
                components:
                  schemas:
                    Age:
                      type: integer
                      minimum: "0"
                      exclusiveMinimum: 5
                    Tags:
                      type: array
                      items:
                        type: string
                      minItems: -1
                """);

        assertEquals(List.of(
                "Expected a value of type number, but is '0' (at components → schemas → Age → minimum)",
                "Expected a value of type boolean, but is 5 (at components → schemas → Age → exclusiveMinimum)",
                "Must be at least 0, but is -1 (at components → schemas → Tags → minItems)"), messages);
    }

    @Test
    void nestedSchemasAreCheckedWhereverTheyAre() {
        List<String> messages = messages("""
                paths:
                  /pets:
                    get:
                      parameters:
                        - name: limit
                          in: query
                          schema:
                            type: integer
                            minimum: 10
                            maximum: 1
                      responses:
                        '200':
                          description: ok
                          content:
                            application/json:
                              schema:
                                type: array
                                items:
                                  type: object
                                  properties:
                                    name:
                                      type: string
                                      maxLength: -5
                components:
                  schemas:
                    Pet:
                      type: object
                      additionalProperties:
                        type: array
                        items:
                          type: string
                        minItems: 3
                        maxItems: 1
                """);

        assertAll(
                () -> assertEquals(3, messages.size(), () -> "messages: " + messages),
                () -> assertEquals("Must be at least 0, but is -5 (at GET /pets → responses → 200 → content"
                        + " → application/json → schema → items → properties → name → maxLength)", messages.get(0)),
                () -> assertTrue(messages.get(1).startsWith("components.schemas.Pet.additionalProperties: minItems")),
                () -> assertTrue(messages.get(2).startsWith("paths./pets.get.parameters[0].schema: minimum")));
    }

    @Test
    void aPropertyNamedLikeAConstraintIsNotOne() {
        List<String> messages = messages("""
                components:
                  schemas:
                    Rule:
                      type: object
                      properties:
                        minLength:
                          type: integer
                      example:
                        minLength: nonsense
                """);

        assertEquals(List.of(), messages);
    }

    /** In 3.1 the exclusive bounds are numbers, so a boolean is what is wrong. */
    @Test
    void in31TheExclusiveBoundsMustBeNumbers() {
        List<String> messages = messages31("""
                components:
                  schemas:
                    Age:
                      type: integer
                      exclusiveMinimum: 0
                      exclusiveMaximum: true
                """);

        assertEquals(List.of("Expected a value of type number, but is true"
                + " (at components → schemas → Age → exclusiveMaximum)"), messages);
    }

    @Test
    void in31ExclusiveBoundsThatAdmitNoValueAreReported() {
        List<String> messages = messages31("""
                components:
                  schemas:
                    Age:
                      type: integer
                      exclusiveMinimum: 10
                      maximum: 2
                """);

        assertEquals(List.of("components.schemas.Age: exclusiveMinimum (10) is greater than maximum (2),"
                + " so no value can satisfy it"), messages);
    }

    /** Everything that is the same in both versions is checked in 3.1 too, nullable type arrays and all. */
    @Test
    void in31TheOtherConstraintsAreCheckedAsBefore() {
        List<String> messages = messages31("""
                components:
                  schemas:
                    Name:
                      type: [string, 'null']
                      minLength: 10
                      maxLength: 2
                """);

        assertEquals(List.of("components.schemas.Name: minLength (10) is greater than maxLength (2),"
                + " so no value can satisfy it"), messages);
    }

    /** OAS 3.2: a media type's {@code itemSchema} is a schema like {@code schema}. */
    @Test
    void in32AnItemSchemaIsChecked() {
        String document = """
                openapi: 3.2.0
                info:
                  title: t
                  version: '1'
                paths:
                  /pets:
                    get:
                      responses:
                        '200':
                          description: ok
                          content:
                            application/jsonl:
                              itemSchema:
                                type: string
                                minLength: 10
                                maxLength: 2
                """;

        List<String> messages = validator.validate(document).messages().stream()
                .map(ValidationMessage::message).toList();

        assertEquals(List.of("paths./pets.get.responses.200.content.application/jsonl.itemSchema: minLength (10)"
                + " is greater than maxLength (2), so no value can satisfy it"), messages);
    }

    private List<String> messages31(String body) {
        String document = """
                openapi: 3.1.0
                info:
                  title: t
                  version: '1'
                paths: {}
                """ + body;
        return validator.validate(document).messages().stream().map(ValidationMessage::message).toList();
    }

    private List<String> messages(String body) {
        String document = """
                openapi: 3.0.3
                info:
                  title: t
                  version: '1'
                """ + (body.startsWith("paths:") ? "" : "paths: {}\n") + body;
        return validator.validate(document).messages().stream().map(ValidationMessage::message).toList();
    }
}
