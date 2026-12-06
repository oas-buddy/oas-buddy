package no.maddin.oasbuddy.core.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OasValidatorTest {

    private final OasValidator validator = new OasValidator();

    @Test
    void validFixtureHasNoErrors() throws IOException {
        ValidationResult result = validator.validate(readFixture("petstore.yaml"));
        assertTrue(result.isValid(), () -> "Unexpected messages: " + result.messages());
    }

    /** Array items, property references and additionalProperties, as the schema editor writes them. */
    @Test
    void schemaStructureFixtureHasNoErrors() throws IOException {
        ValidationResult result = validator.validate(readFixture("structured.yaml"));
        assertTrue(result.isValid(), () -> "Unexpected messages: " + result.messages());
    }

    /** Component responses, and operations referring to them instead of defining their own. */
    @Test
    void reusableComponentsFixtureHasNoErrors() throws IOException {
        ValidationResult result = validator.validate(readFixture("reusable.yaml"));
        assertTrue(result.isValid(), () -> "Unexpected messages: " + result.messages());
    }

    @Test
    void invalidFixtureHasErrors() throws IOException {
        ValidationResult result = validator.validate(readFixture("invalid.yaml"));
        assertFalse(result.isValid());
        assertFalse(result.messages().isEmpty());
    }

    @Test
    void contentThatCannotBeParsedIsReportedWithoutThrowing() {
        ValidationResult result = validator.validate("{ a: [unclosed");

        assertFalse(result.isValid());
    }

    /** The checks run in a fixed order, so the panel reads the same every time. */
    @Test
    void messagesFromEachCheckAppearInOrder() {
        ValidationResult result = validator.validate("""
                openapi: 3.0.3
                info: {title: T, version: '1'}
                paths:
                  /a:
                    get:
                      tags: [undeclared]
                      parameters:
                        - $ref: '#/components/parameters/Missing'
                      responses:
                        '200': {description: ok}
                components:
                  schemas:
                    S: {type: string, minLength: 5, maxLength: 1}
                """);

        List<String> text = result.messages().stream().map(ValidationMessage::message).toList();
        int constraint = indexOfContaining(text, "minLength");
        int tag = indexOfContaining(text, "undeclared");
        int reference = indexOfContaining(text, "Missing");
        assertTrue(constraint >= 0 && constraint < tag && tag < reference, text::toString);
    }

    @ParameterizedTest
    @ValueSource(strings = {"petstore-2.0.yaml", "petstore-2.0.json", "petstore-3.1.yaml", "petstore-3.1.json"})
    void validSwagger20AndOas31FixturesHaveNoErrors(String fixture) throws IOException {
        ValidationResult result = validator.validate(readFixture(fixture));
        assertTrue(result.isValid(), () -> "Unexpected messages: " + result.messages());
        assertTrue(result.messages().isEmpty(), () -> "Unexpected messages: " + result.messages());
    }

    /** Validated as what it is, not as a 3.0 document that forgot its openapi key. */
    @Test
    void aSwagger20DocumentIsNotReportedAsMissingTheOpenapiKey() throws IOException {
        List<String> text = messages(validator.validate(readFixture("petstore-2.0.yaml")));

        assertTrue(text.stream().noneMatch(message -> message.contains("openapi")), text::toString);
    }

    /** Swagger 2.0 is import-only and not schema-validated: only the editor's own checks run. */
    @Test
    void aSwagger20DocumentGetsTheEditorsChecksOnly() {
        List<String> text = messages(validator.validate("""
                swagger: '2.0'
                info: {title: T, version: '1'}
                paths:
                  /a:
                    get: {}
                """));

        assertEquals(List.of(), text);
    }

    /** Every dangling reference in a 2.0 document comes from ReferenceCheck, exactly once. */
    @Test
    void danglingSwagger20ReferencesAreEachReportedOnce() {
        List<String> text = messages(validator.validate("""
                swagger: '2.0'
                info: {title: T, version: '1'}
                paths:
                  /a:
                    get:
                      parameters:
                        - $ref: '#/parameters/Missing'
                      responses:
                        '200':
                          description: ok
                          schema: {$ref: '#/definitions/Gone'}
                """));

        assertEquals(2, text.size(), text::toString);
        assertTrue(text.stream().anyMatch(message -> message.contains("#/parameters/Missing")), text::toString);
        assertTrue(text.stream().anyMatch(message -> message.contains("#/definitions/Gone")), text::toString);
    }

    /** In 2.0 a response's examples map media types to raw data: a $ref in there is not a reference. */
    @Test
    void swagger20ResponseExamplesAreData() {
        ValidationResult result = validator.validate("""
                swagger: '2.0'
                info: {title: T, version: '1'}
                paths:
                  /a:
                    get:
                      responses:
                        '200':
                          description: ok
                          examples:
                            application/json: {$ref: '#/nowhere'}
                """);

        assertTrue(result.messages().isEmpty(), () -> "Unexpected messages: " + result.messages());
    }

    /** 2.0 keeps its reusable schemas under definitions, so constraints are checked there. */
    @Test
    void constraintsInSwagger20DefinitionsAreChecked() {
        List<String> text = messages(validator.validate("""
                swagger: '2.0'
                info: {title: T, version: '1'}
                paths: {}
                definitions:
                  Name:
                    type: object
                    properties:
                      schema: {type: string, minLength: 5, maxLength: 1}
                """));

        assertEquals(List.of("definitions.Name.properties.schema: minLength (5) is greater than maxLength (1),"
                + " so no value can satisfy it"), text);
    }

    @Test
    void undefinedTagsInASwagger20DocumentAreWarnings() {
        ValidationResult result = validator.validate("""
                swagger: '2.0'
                info: {title: T, version: '1'}
                paths:
                  /a:
                    get:
                      tags: [undeclared]
                      responses: {'200': {description: ok}}
                """);

        assertTrue(result.isValid());
        assertEquals(List.of(ValidationSeverity.WARNING),
                result.messages().stream().map(ValidationMessage::severity).toList());
    }

    @Test
    void theSchemaAndTheChecksReportWhatTheyFindInAnOas31Document() {
        List<String> text = messages(validator.validate("""
                openapi: 3.1.0
                info: {title: T}
                paths:
                  /a:
                    get:
                      parameters: [{name: x, in: bogus, schema: {type: string}}]
                      responses:
                        '200': {$ref: '#/components/responses/Missing'}
                """));

        assertEquals(List.of(
                "Required field 'version' is missing (at info)",
                "'bogus' is not allowed (at GET /a → parameters → [0] → in); expected one of: query, header, path, cookie",
                "Reference #/components/responses/Missing does not resolve (at paths → /a → get → responses → 200)"),
                text);
    }

    /** OpenAPI 3.2 is validated against its own schema, not passed as valid. */
    @Test
    void anOas32DocumentIsValidatedAgainstItsOwnSchema() {
        List<String> text = messages(validator.validate("""
                openapi: 3.2.0
                info: {title: T}
                paths: {}
                """));

        assertEquals(List.of("Required field 'version' is missing (at info)"), text);
    }

    /** What only 3.2 has — query, querystring, additionalOperations, $self, tag kind — is valid there. */
    @Test
    void oas32OnlyFieldsAreValidIn32() {
        ValidationResult result = validator.validate("""
                openapi: 3.2.0
                $self: https://example.com/api.yaml
                info: {title: T, version: '1'}
                tags:
                  - {name: pets, summary: Pets, kind: nav}
                  - {name: cats, parent: pets}
                paths:
                  /search:
                    query:
                      parameters:
                        - name: filter
                          in: querystring
                          content:
                            application/x-www-form-urlencoded:
                              schema: {type: object}
                      responses:
                        '200': {description: ok}
                    additionalOperations:
                      PURGE:
                        responses:
                          '204': {description: gone}
                """);

        assertTrue(result.messages().isEmpty(), () -> "Unexpected messages: " + result.messages());
    }

    @Test
    void anUnsupportedVersionIsReportedAndTheDocumentCheckedAs30() {
        List<String> text = messages(validator.validate("""
                openapi: 3.3.0
                info: {title: T}
                paths: {}
                """));

        assertEquals(List.of(
                "OpenAPI version '3.3.0' is not supported: OAS Buddy validates 3.0, 3.1 and 3.2,"
                        + " so the document is checked as 3.0",
                "Required field 'version' is missing (at info)"), text);
    }

    @Test
    void aMissingOpenapiKeyIsReportedOnce() {
        List<String> text = messages(validator.validate("""
                info: {title: T, version: '1'}
                paths: {}
                """));

        assertEquals(List.of("Required field 'openapi' is missing (at document root)"), text);
    }

    @Test
    void contentThatCannotBeReadSaysWhereItStopped() {
        List<String> text = messages(validator.validate("openapi: 3.0.3\ninfo: [unclosed\n"));

        assertEquals(1, text.size(), text::toString);
        assertTrue(text.getFirst().startsWith("The document cannot be read: "), text::toString);
        assertTrue(text.getFirst().contains("(line "), text::toString);
    }

    @Test
    void aDocumentThatIsNotAnObjectIsReported() {
        List<String> text = messages(validator.validate("- just\n- a list\n"));

        assertEquals(List.of("The document is not an OpenAPI description: it must be a YAML or JSON object"), text);
    }

    private static List<String> messages(ValidationResult result) {
        return result.messages().stream().map(ValidationMessage::message).toList();
    }

    private static int indexOfContaining(List<String> messages, String fragment) {
        for (int i = 0; i < messages.size(); i++) {
            if (messages.get(i).contains(fragment)) {
                return i;
            }
        }
        return -1;
    }

    private static String readFixture(String name) throws IOException {
        try (InputStream is = OasValidatorTest.class.getResourceAsStream("/fixtures/" + name)) {
            if (is == null) {
                throw new IOException("Fixture not found: " + name);
            }
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
