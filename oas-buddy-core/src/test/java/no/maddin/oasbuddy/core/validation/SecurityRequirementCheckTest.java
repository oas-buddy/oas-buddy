package no.maddin.oasbuddy.core.validation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A Security Requirement naming a scheme the document does not declare, by name or (OAS 3.2) by URI. */
class SecurityRequirementCheckTest {

    @Test
    void aDanglingLocalUriIsAnErrorAndAnUndeclaredNameAWarning() {
        List<String> messages = messages("""
                security:
                  - ApiKey: []
                  - '#/components/securitySchemes/ApiKey': []
                  - '#/components/securitySchemes/Gone': []
                  - Typo: []
                  - ./elsewhere: []
                  - https://example.com/api.yaml#/components/securitySchemes/Remote: []
                paths:
                  /pets:
                    get:
                      security:
                        - Missing: []
                      responses:
                        '200':
                          description: ok
                    additionalOperations:
                      COPY:
                        security:
                          - '#/components/securitySchemes/Gone': []
                        callbacks:
                          onCopied:
                            '{$request.body#/url}':
                              post:
                                security:
                                  - Nested: []
                                responses:
                                  '200':
                                    description: ok
                        responses:
                          '200':
                            description: ok
                components:
                  securitySchemes:
                    ApiKey:
                      type: apiKey
                      name: key
                      in: header
                  schemas:
                    Policy:
                      type: object
                      properties:
                        security:
                          type: array
                          example:
                            - NotAScheme: []
                """);

        assertEquals(List.of(
                "Error: Security requirement refers to #/components/securitySchemes/Gone, which does not resolve"
                        + " (at security → [2])",
                "Warning: Security requirement names \"Typo\", which is not a declared security scheme"
                        + " (at security → [3])",
                "Warning: Security requirement names \"Missing\", which is not a declared security scheme"
                        + " (at GET /pets → security → [0])",
                "Error: Security requirement refers to #/components/securitySchemes/Gone, which does not resolve"
                        + " (at COPY /pets → security → [0])",
                "Warning: Security requirement names \"Nested\", which is not a declared security scheme"
                        + " (at COPY /pets → callbacks → onCopied → {$request.body#/url} → post → security → [0])"),
                messages);
    }

    @Test
    void a30DocumentIsCheckedToo() {
        List<String> messages = new OasValidator().validate("""
                openapi: 3.0.3
                info: {title: t, version: '1'}
                security:
                  - Typo: []
                paths: {}
                """).messages().stream().map(ValidationMessage::message).toList();

        assertEquals(List.of("Security requirement names \"Typo\", which is not a declared security scheme"
                + " (at security → [0])"), messages);
    }

    private static List<String> messages(String body) {
        return new OasValidator().validate("""
                openapi: 3.2.0
                info:
                  title: t
                  version: '1'
                """ + body).messages().stream()
                .map(m -> (m.severity() == ValidationSeverity.ERROR ? "Error: " : "Warning: ") + m.message())
                .toList();
    }
}
