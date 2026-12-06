package no.maddin.oasbuddy.core.convert;

import tools.jackson.databind.JsonNode;
import no.maddin.oasbuddy.core.document.DocumentFormat;
import no.maddin.oasbuddy.core.document.DocumentReader;
import no.maddin.oasbuddy.core.document.DocumentWriter;
import no.maddin.oasbuddy.core.document.JsonNodes;
import no.maddin.oasbuddy.core.document.OasDocument;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.validation.OasValidator;
import no.maddin.oasbuddy.core.validation.ValidationMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** OAS 3.2 → 3.1 sets aside what 3.1 cannot hold; 3.1 → 3.2 puts it back. */
class Oas32To31Test {

    private final OasConverter converter = OasConverter.standard();
    private final OasValidator validator = new OasValidator();

    @Test
    void everyVersionCanReachEveryOther() {
        assertEquals(Set.of(OasVersion.V3_1, OasVersion.V3_2), converter.targets(OasVersion.V3_0));
        assertEquals(Set.of(OasVersion.V3_0, OasVersion.V3_2), converter.targets(OasVersion.V3_1));
        assertEquals(Set.of(OasVersion.V3_0, OasVersion.V3_1), converter.targets(OasVersion.V3_2));
    }

    /** Both fixtures are what they claim: valid in their own version, so nothing below rests on a typo. */
    @Test
    void theFixturesAreValidInTheirVersions() throws IOException {
        assertEquals(List.of(), messages(fixture("everything-3.2.yaml")));
        assertEquals(List.of(), messages(fixture("everything-3.2-as-3.1.yaml")));
    }

    /** Every rule at once, compared key order included against the expected 3.1 file. */
    @Test
    void whatOnly32HasIsSetAsideInPlace() throws IOException {
        ConversionResult result = converter.convert(fixture("everything-3.2.yaml"), OasVersion.V3_1);

        assertEquals(inOrder(fixture("everything-3.2-as-3.1.yaml")), inOrder(result.converted()));
        assertEquals(List.of(), messages(result.converted()), "the result is valid 3.1");
    }

    @Test
    void everyLossIsReportedWhereItIsInThe32Document() throws IOException {
        ConversionResult result = converter.convert(fixture("everything-3.2.yaml"), OasVersion.V3_1);

        String ok = "GET /pets → responses → 200 → ";
        String oauth = "components → securitySchemes → OAuth → ";
        assertEquals(List.of(
                "$self",
                "servers → [0] → name",
                "tags → [0] → summary",
                "tags → [1] → parent",
                "tags → [1] → kind",
                "QUERY /pets",
                "/pets → additionalOperations",
                "/pets → parameters → [0]",
                "/pets → parameters → [1] → allowReserved",
                "GET /pets → parameters → [0] → style",
                ok + "summary",
                ok + "headers → X-Next → allowReserved",
                ok + "content → application/jsonl → description",
                ok + "content → application/jsonl → itemSchema",
                ok + "content → multipart/mixed → itemEncoding",
                ok + "content → multipart/mixed → prefixEncoding",
                ok + "content → application/json → $ref",
                "GET /search → parameters → [0]",
                "GET /search → responses → 200 → content → multipart/form-data → encoding → file → encoding",
                "components → mediaTypes",
                "components → parameters → Search",
                "components → examples → Rex → dataValue",
                "components → examples → Rex → serializedValue",
                oauth + "deprecated",
                oauth + "oauth2MetadataUrl",
                oauth + "flows → deviceAuthorization",
                "components → schemas → Pet → discriminator → defaultMapping",
                "components → schemas → Pet → properties → name → xml → nodeType"),
                result.conflicts().stream().map(Conflict::location).toList());
        assertEquals(new Conflict("GET /pets → parameters → [0] → style",
                        "the cookie parameter style cookie does not exist in OAS 3.1",
                        "kept as x-oasbuddy-style; the parameter falls back to style form"),
                result.conflicts().get(9));
    }

    /** A moved reference points at the component's kept place, so the 3.1 document has no dangling one. */
    @Test
    void aReferenceToAQuerystringComponentMovesAndStillResolves() throws IOException {
        JsonNode root = converter.convert(fixture("everything-3.2.yaml"), OasVersion.V3_1).converted().getRoot();

        assertEquals("[]", root.at("/paths/~1search/get/parameters").toString());
        assertEquals("#/components/x-oasbuddy-parameters/Search",
                root.at("/paths/~1search/get/x-oasbuddy-parameters/0/$ref").asString(""));
        assertEquals("querystring", root.at("/components/x-oasbuddy-parameters/Search/in").asString(""));
    }

    /** The acceptance criterion: what 3.2 → 3.1 sets aside, 3.1 → 3.2 restores, key order included. */
    @Test
    void convertingTo31AndBackGivesTheOriginal() throws IOException {
        OasDocument original = fixture("everything-3.2.yaml");

        OasDocument there = converter.convert(original, OasVersion.V3_1).converted();
        ConversionResult back = converter.convert(there, OasVersion.V3_2);

        assertEquals(inOrder(original), inOrder(back.converted()));
        assertTrue(back.isLossless(), () -> back.conflicts().toString());
    }

    /** 3.2 only adds to 3.1: going up loses nothing, and coming back down restores the document. */
    @ParameterizedTest
    @CsvSource({
            "everything-3.1.yaml,     YAML",
            "nullable-bounds-3.1.yaml, YAML",
            "petstore-3.1.yaml,       YAML",
            "petstore-3.1.json,       JSON",
    })
    void a31DocumentGoesTo32WithoutLossAndBackUnchanged(String name, DocumentFormat format) throws IOException {
        OasDocument original = fixture(name, format);

        ConversionResult there = converter.convert(original, OasVersion.V3_2);
        ConversionResult back = converter.convert(there.converted(), OasVersion.V3_1);

        assertTrue(there.isLossless(), () -> there.conflicts().toString());
        assertEquals("3.2.0", there.converted().getOpenApiVersion());
        assertEquals(inOrder(original), inOrder(back.converted()));
    }

    /** No step goes from 3.0 to 3.2 directly: the converter chains 3.0 → 3.1 → 3.2 and back. */
    @ParameterizedTest
    @CsvSource({
            "round-trip.yaml, YAML",
            "petstore.json,   JSON",
            "reusable.yaml,   YAML",
            "secured.yaml,    YAML",
            "structured.json, JSON",
    })
    void a30DocumentIsChainedTo32AndBack(String name, DocumentFormat format) throws IOException {
        OasDocument original = fixture(name, format);

        OasDocument there = converter.convert(original, OasVersion.V3_2).converted();
        ConversionResult back = converter.convert(there, OasVersion.V3_0);

        assertEquals("3.2.0", there.getOpenApiVersion());
        assertEquals(inOrder(original), inOrder(back.converted()));
    }

    /** Converting 3.2 to 3.0 reports what each of the two steps could not carry, in the order they ran. */
    @Test
    void conflictsOfBothStepsAreReportedWhen32GoesTo30() throws IOException {
        OasDocument document = DocumentReader.read("""
                openapi: 3.2.0
                info: {title: t, version: '1', summary: Short}
                servers:
                  - url: https://example.com
                    name: production
                paths: {}
                """, DocumentFormat.YAML);

        ConversionResult result = converter.convert(document, OasVersion.V3_0);

        assertEquals(List.of("servers → [0] → name", "info → summary"),
                result.conflicts().stream().map(Conflict::location).toList());
        assertEquals("3.0.3", result.converted().getOpenApiVersion());
    }

    /**
     * A component moved to another map has no position to go back to: unlike a parameter list entry,
     * a querystring component comes back at the end of {@code components.parameters}.
     */
    @Test
    void aQuerystringComponentComesBackAtTheEndOfItsSection() {
        OasDocument document = DocumentReader.read("""
                openapi: 3.2.0
                info: {title: t, version: '1'}
                paths: {}
                components:
                  parameters:
                    Search:
                      name: q
                      in: querystring
                      content: {application/x-www-form-urlencoded: {schema: {type: object}}}
                    Page: {name: page, in: query, schema: {type: integer}}
                """, DocumentFormat.YAML);

        OasDocument there = converter.convert(document, OasVersion.V3_1).converted();
        OasDocument back = converter.convert(there, OasVersion.V3_2).converted();

        assertEquals(List.of("Page", "Search"),
                JsonNodes.fieldNames(back.getRoot().at("/components/parameters")));
        assertEquals(List.of("parameters"), JsonNodes.fieldNames(back.getRoot().at("/components")));
    }

    /** What the restore cannot place — a name taken meanwhile, an index that is no number — is not lost. */
    @Test
    void whatCannotGoBackWhereItWasIsKeptOrAppended() {
        OasDocument document = DocumentReader.read("""
                openapi: 3.1.0
                info: {title: t, version: '1'}
                paths:
                  /a:
                    parameters:
                      - {name: a, in: query, schema: {type: string}}
                    x-oasbuddy-parameters:
                      later: {name: b, in: querystring, content: {text/plain: {schema: {type: string}}}}
                components:
                  parameters:
                    Search: {name: q, in: query, schema: {type: string}}
                  x-oasbuddy-parameters:
                    Search: {name: q, in: querystring, content: {text/plain: {schema: {type: string}}}}
                """, DocumentFormat.YAML);

        JsonNode root = converter.convert(document, OasVersion.V3_2).converted().getRoot();

        assertEquals(List.of("a", "b"), root.at("/paths/~1a/parameters").findValuesAsString("name"));
        assertEquals("query", root.at("/components/parameters/Search/in").asString(""), "never overwritten");
        assertEquals("querystring", root.at("/components/x-oasbuddy-parameters/Search/in").asString(""));
    }

    private List<String> messages(OasDocument document) {
        return validator.validate(document).messages().stream().map(ValidationMessage::message).toList();
    }

    /** JSON text keeps key order, which tree equality ignores. */
    private static String inOrder(OasDocument document) {
        return DocumentWriter.write(OasDocument.wrap(document.getRoot(), DocumentFormat.JSON));
    }

    private static OasDocument fixture(String name) throws IOException {
        return fixture(name, DocumentFormat.YAML);
    }

    private static OasDocument fixture(String name, DocumentFormat format) throws IOException {
        try (InputStream is = Oas32To31Test.class.getResourceAsStream("/fixtures/" + name)) {
            if (is == null) {
                throw new IOException("Fixture not found: " + name);
            }
            return DocumentReader.read(new String(is.readAllBytes(), StandardCharsets.UTF_8), format);
        }
    }
}
