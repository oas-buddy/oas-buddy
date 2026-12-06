package no.maddin.oasbuddy.core.model;

import no.maddin.oasbuddy.core.document.DocumentFormat;
import no.maddin.oasbuddy.core.document.DocumentReader;
import no.maddin.oasbuddy.core.document.DocumentWriter;
import no.maddin.oasbuddy.core.document.OasDocument;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** OAS 3.2: a Security Requirement may name its scheme by URI instead of by component name. */
class SecuritySchemeUriTest {

    private static final List<String> DECLARED = List.of("ApiKey", "a/b", "#/components/securitySchemes/ApiKey2");

    @Test
    void aKeyResolvesByNameThenAsALocalUri() {
        assertAll(
                () -> assertEquals("ApiKey", SecuritySchemes.resolve("ApiKey", DECLARED)),
                () -> assertEquals("ApiKey", SecuritySchemes.resolve("#/components/securitySchemes/ApiKey", DECLARED)),
                () -> assertEquals("a/b", SecuritySchemes.resolve("#/components/securitySchemes/a~1b", DECLARED),
                        "a JSON pointer token is unescaped"),
                () -> assertNull(SecuritySchemes.resolve("#/components/securitySchemes/Gone", DECLARED)),
                () -> assertNull(SecuritySchemes.resolve("./ApiKey", DECLARED), "a relative URI is another document"),
                () -> assertNull(SecuritySchemes.resolve("other.yaml#/components/securitySchemes/ApiKey", DECLARED)),
                () -> assertNull(SecuritySchemes.resolve("Unknown", DECLARED)));
    }

    /** The spec's precedence: a key identical to a component name is that component, even if it looks like a URI. */
    @Test
    void aComponentNameWinsOverUriResolution() {
        assertEquals("#/components/securitySchemes/ApiKey2",
                SecuritySchemes.resolve("#/components/securitySchemes/ApiKey2", DECLARED),
                "the component of that literal name, not a scheme named ApiKey2");
    }

    @Test
    void usagesIncludeRequirementsNamingTheSchemeByUriAndSavingChangesNothing() {
        String yaml = """
                openapi: 3.2.0
                info:
                  title: t
                  version: '1'
                security:
                  - '#/components/securitySchemes/OAuth':
                      - read:pets
                paths:
                  /pets:
                    get:
                      security:
                        - OAuth: []
                        - ./OAuth: []
                      responses:
                        '200':
                          description: ok
                components:
                  securitySchemes:
                    OAuth:
                      type: oauth2
                      flows:
                        clientCredentials:
                          tokenUrl: https://example.com/token
                          scopes:
                            read:pets: read
                """;
        OasDocument document = DocumentReader.read(yaml, DocumentFormat.YAML);

        assertEquals(List.of("security → [0]", "paths → /pets → get → security → [0]"),
                SecuritySchemeUsages.find(document, "OAuth"), "./OAuth is another document's scheme");
        assertEquals("OAuth", document.getComponents().getSecuritySchemes()
                .resolve(document.getSecurity().requirements().getFirst().schemeNames().getFirst()));
        assertEquals(List.of("read:pets"),
                document.getSecurity().requirements().getFirst().getScopes("#/components/securitySchemes/OAuth"));
        assertEquals(DocumentReader.read(yaml, DocumentFormat.YAML).getRoot(),
                DocumentReader.read(DocumentWriter.write(document), DocumentFormat.YAML).getRoot(),
                "every key kept as written through a save");
    }
}
