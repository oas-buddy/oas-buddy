package no.maddin.oasbuddy.core.validation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Local references that point at nothing, which a JSON Schema cannot check. Asserts on every message
 * the validator produces, not just this check's, so a duplicate from the schema validation would show
 * up here too.
 */
class ReferenceCheckTest {

    private final OasValidator validator = new OasValidator();

    /** Reported here since swagger-parser, which used to report it, is gone — and only once. */
    @Test
    void aDanglingSchemaReferenceIsReportedOnlyOnce() {
        List<String> messages = messages("""
                paths:
                  /pets:
                    get:
                      responses:
                        '200':
                          description: ok
                          content:
                            application/json:
                              schema:
                                $ref: '#/components/schemas/Pet'
                """);

        assertEquals(1, messages.size(), () -> "expected exactly one message, got " + messages);
    }

    @Test
    void aDanglingResponseReferenceIsReported() {
        List<String> messages = messages("""
                paths:
                  /pets:
                    get:
                      responses:
                        '404':
                          $ref: '#/components/responses/NotFound'
                """);

        assertEquals(List.of("Reference #/components/responses/NotFound does not resolve "
                + "(at paths → /pets → get → responses → 404)"), messages);
    }

    @Test
    void aDanglingHeaderReferenceIsReportedOnce() {
        List<String> messages = messages("""
                paths:
                  /pets:
                    get:
                      responses:
                        '200':
                          description: ok
                          headers:
                            X-Rate:
                              $ref: '#/components/headers/Rate'
                """);

        assertEquals(List.of("Reference #/components/headers/Rate does not resolve "
                + "(at paths → /pets → get → responses → 200 → headers → X-Rate)"), messages);
    }

    @Test
    void aDanglingCallbackAndLinkReferenceAreReported() {
        List<String> messages = messages("""
                paths:
                  /pets:
                    post:
                      callbacks:
                        onEvent:
                          $ref: '#/components/callbacks/Event'
                      responses:
                        '201':
                          description: ok
                          links:
                            Next:
                              $ref: '#/components/links/Next'
                """);

        assertEquals(List.of(
                "Reference #/components/callbacks/Event does not resolve (at paths → /pets → post → callbacks → onEvent)",
                "Reference #/components/links/Next does not resolve "
                        + "(at paths → /pets → post → responses → 201 → links → Next)"), messages);
    }

    @Test
    void aDanglingParameterReferenceIsReportedOnce() {
        List<String> messages = messages("""
                paths:
                  /pets:
                    get:
                      parameters:
                        - $ref: '#/components/parameters/Limit'
                      responses:
                        '200':
                          description: ok
                """);

        assertEquals(1, messages.size(), () -> "expected exactly one message, got " + messages);
    }

    @Test
    void aDanglingExampleReferenceIsReportedOnce() {
        List<String> messages = messages("""
                paths:
                  /pets:
                    get:
                      responses:
                        '200':
                          description: ok
                          content:
                            application/json:
                              examples:
                                cat:
                                  $ref: '#/components/examples/Cat'
                """);

        assertEquals(1, messages.size(), () -> "expected exactly one message, got " + messages);
    }

    @Test
    void aReferenceThatResolvesIsNotReported() {
        assertTrue(messages("""
                paths:
                  /pets:
                    get:
                      responses:
                        '404':
                          $ref: '#/components/responses/NotFound'
                components:
                  responses:
                    NotFound:
                      description: gone
                """).isEmpty());
    }

    @Test
    void aRefKeyInsideExampleDataIsNotAReference() {
        assertTrue(messages("""
                paths: {}
                components:
                  schemas:
                    Link:
                      type: object
                      example:
                        $ref: '#/nowhere'
                      default:
                        $ref: '#/nowhere'
                """).isEmpty());
    }

    @Test
    void anExternalReferenceIsLeftAlone() {
        assertTrue(messages("""
                paths:
                  /pets:
                    get:
                      responses:
                        '404':
                          $ref: 'common.yaml#/components/responses/NotFound'
                """).isEmpty());
    }

    /** OAS 3.2: a {@code content} entry may refer to {@code components.mediaTypes}. */
    @Test
    void aDanglingMediaTypeReferenceIsReportedOnceAndOneThatResolvesIsNot() {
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
                            application/json:
                              $ref: '#/components/mediaTypes/PetList'
                            application/jsonl:
                              $ref: '#/components/mediaTypes/Missing'
                components:
                  mediaTypes:
                    PetList:
                      schema:
                        type: array
                """;

        List<String> messages = validator.validate(document).messages().stream()
                .map(ValidationMessage::message).toList();

        assertEquals(List.of("Reference #/components/mediaTypes/Missing does not resolve"
                + " (at paths → /pets → get → responses → 200 → content → application/jsonl)"), messages);
    }

    private List<String> messages(String body) {
        return validator.validate(document(body)).messages().stream()
                .map(ValidationMessage::message)
                .toList();
    }

    private static String document(String body) {
        return """
                openapi: 3.0.3
                info:
                  title: t
                  version: '1'
                """ + body;
    }
}
