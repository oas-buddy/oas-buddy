package no.maddin.oasbuddy.core.validation;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What the schema validation reports for typical mistakes, in every version it validates. Each case
 * pins one of the rules in {@link SchemaErrors} or one wording in {@link SchemaErrorText}: the raw
 * validator output for these produced up to eight messages each, most of them noise.
 */
class SchemaValidationTest {

    private static final String INFO = "info: {title: T, version: '1'}\n";

    @ParameterizedTest
    @ValueSource(strings = {"3.0.3", "3.1.0", "3.2.0"})
    void aMissingRequiredFieldIsNamed(String version) {
        assertEquals(List.of("Required field 'version' is missing (at info)"),
                messages(version, "info: {title: T}\npaths: {}\n"));
    }

    /** One message, not one per branch of the parameter's oneOf, with every allowed value listed. */
    @ParameterizedTest
    @ValueSource(strings = {"3.0.3", "3.1.0", "3.2.0"})
    void aValueOutsideAnEnumListsWhatIsAllowed(String version) {
        assertEquals(List.of("'body' is not allowed (at GET /a → parameters → [0] → in);"
                        + " expected one of: " + switch (version) {
                            case "3.0.3" -> "query, header, cookie, path";
                            case "3.1.0" -> "query, header, path, cookie";
                            default -> "query, querystring, header, path, cookie";
                        }),
                messages(version, INFO + """
                        paths:
                          /a:
                            get:
                              parameters:
                                - {name: q, in: body, schema: {type: string}}
                              responses: {'200': {description: ok}}
                        """));
    }

    /** "Or a Reference Object" never wins: nobody meant to write a $ref they did not write. */
    @ParameterizedTest
    @ValueSource(strings = {"3.0.3", "3.1.0", "3.2.0"})
    void alternativeRequiredFieldsAreNamedTogether(String version) {
        assertEquals(List.of("One of the fields 'schema' or 'content' is required (at GET /a → parameters → [0])"),
                messages(version, INFO + """
                        paths:
                          /a:
                            get:
                              parameters: [{name: x, in: query}]
                              responses: {'200': {description: ok}}
                        """));
    }

    @ParameterizedTest
    @ValueSource(strings = {"3.0.3", "3.1.0", "3.2.0"})
    void anUnknownFieldIsNotAllowed(String version) {
        assertEquals(List.of("Field 'colour' is not allowed here (at info)"),
                messages(version, "info: {title: T, version: '1', colour: red}\npaths: {}\n"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"3.0.3", "3.1.0", "3.2.0"})
    void anUnknownRootFieldIsNotAllowed(String version) {
        assertEquals(List.of("Field 'info2' is not allowed here (at document root)"),
                messages(version, INFO + "info2: x\npaths: {}\n"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"3.0.3", "3.1.0", "3.2.0"})
    void anExtensionIsAllowedAnywhereItIsAllowed(String version) {
        assertEquals(List.of(), messages(version, INFO + "x-foo: 1\npaths: {}\n"));
    }

    /**
     * In 3.1 and 3.2, unevaluatedProperties also fails for every enclosing object, and for the valid
     * siblings of a field the schema branches on; none of that is shown.
     */
    @ParameterizedTest
    @ValueSource(strings = {"3.0.3", "3.1.0", "3.2.0"})
    void aWrongTypeIsReportedWithoutItsConsequences(String version) {
        assertEquals(List.of("'apikey' is not allowed (at components → securitySchemes → k → type);"
                        + " expected one of: " + (version.startsWith("3.0") ? "apiKey, http, oauth2, openIdConnect"
                        : "apiKey, http, mutualTLS, oauth2, openIdConnect")),
                messages(version, INFO + """
                        paths: {}
                        components:
                          securitySchemes:
                            k: {type: apikey, name: k, in: header}
                        """));
    }

    @ParameterizedTest
    @ValueSource(strings = {"3.0.3", "3.1.0", "3.2.0"})
    void aValueOfTheWrongTypeSaysWhatItIs(String version) {
        assertEquals(List.of("Expected a value of type string, but is 5 (at info → contact → email)",
                        "Expected a value of type list, but is an object (at security)"),
                messages(version, """
                        info: {title: T, version: '1', contact: {email: 5}}
                        security: {a: []}
                        paths: {}
                        """));
    }

    /** The plain 3.1 and 3.2 schemas let a misspelt type through; schema-base does not. */
    @ParameterizedTest
    @ValueSource(strings = {"3.0.3", "3.1.0", "3.2.0"})
    void aSchemaObjectIsCheckedToo(String version) {
        assertEquals(List.of("'strnig' is not allowed (at components → schemas → S → type); expected one of: "
                        + (version.startsWith("3.0") ? "array, boolean, integer, number, object, string"
                        : "array, boolean, integer, null, number, object, string")),
                messages(version, INFO + """
                        paths: {}
                        components:
                          schemas:
                            S: {type: strnig}
                        """));
    }

    @ParameterizedTest
    @ValueSource(strings = {"3.0.3", "3.1.0", "3.2.0"})
    void boundsAndCountsSayWhatTheyNeed(String version) {
        assertEquals(List.of("Must be at least 0, but is -1 (at components → schemas → S → maxLength)",
                        "The entries must be unique (at components → schemas → S → required)"),
                messages(version, INFO + """
                        paths: {}
                        components:
                          schemas:
                            S: {type: object, maxLength: -1, required: [a, a]}
                        """));
    }

    @ParameterizedTest
    @ValueSource(strings = {"3.0.3", "3.1.0", "3.2.0"})
    void anEmptyResponsesObjectNeedsAnEntry(String version) {
        List<String> messages = messages(version, INFO + """
                paths:
                  /a:
                    get:
                      responses: {}
                """);

        assertEquals("Must have at least 1 entries (at GET /a → responses)", messages.getLast());
    }

    /** The two ways the schemas say "mutually exclusive": 3.0's not-required, 3.1's oneOf matching twice. */
    @ParameterizedTest
    @ValueSource(strings = {"3.0.3", "3.1.0", "3.2.0"})
    void mutuallyExclusiveFieldsAreNamed(String version) {
        assertEquals(List.of(version.startsWith("3.0")
                        ? "Fields 'operationId' and 'operationRef' must not be used together"
                                + " (at GET /a → responses → 200 → links → L)"
                        : "Exactly one of the fields 'operationRef' or 'operationId' may be set"
                                + " (at GET /a → responses → 200 → links → L)"),
                messages(version, INFO + """
                        paths:
                          /a:
                            get:
                              operationId: op
                              responses:
                                '200':
                                  description: ok
                                  links:
                                    L: {operationId: op, operationRef: '#/paths/~1a/get'}
                        """));
    }

    private static List<String> messages(String version, String rest) {
        return new OasValidator().validate("openapi: " + version + "\n" + rest).messages().stream()
                .map(ValidationMessage::message)
                .toList();
    }
}
