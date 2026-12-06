package no.maddin.oasbuddy.core.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OasVersionTest {

    @ParameterizedTest
    @CsvSource({
            "petstore.yaml,     YAML, V3_0",
            "petstore.json,     JSON, V3_0",
            "petstore-3.1.yaml, YAML, V3_1",
            "petstore-3.1.json, JSON, V3_1",
    })
    void eachFixtureIsDetectedAsItsVersion(String fixture, DocumentFormat format, OasVersion expected)
            throws IOException {
        assertEquals(Optional.of(expected), loadFixture(fixture, format).getVersion());
    }

    @ParameterizedTest
    @CsvSource({
            "openapi: 3.0.0,      V3_0",
            "openapi: 3.0.3,      V3_0",
            "openapi: 3.0.4,      V3_0",
            "openapi: 3.1.0,      V3_1",
            "openapi: 3.1.1,      V3_1",
            "openapi: 3.2.0,      V3_2",
    })
    void theVersionKeyDecides(String yaml, OasVersion expected) {
        assertEquals(Optional.of(expected), detect(yaml));
    }

    /** Hand-written YAML often leaves the version unquoted, so it is read as a number. */
    @ParameterizedTest
    @CsvSource({
            "openapi: 3.0, V3_0",
            "openapi: 3.1, V3_1",
            "openapi: 3.2, V3_2",
    })
    void aVersionWrittenAsANumberIsStillRecognized(String yaml, OasVersion expected) {
        assertEquals(Optional.of(expected), detect(yaml));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "info: {title: t}",
            "openapi: 3.3.0",
            "openapi: 4.0.0",
            "openapi: 2.0",
            "openapi: 3.10.0",
            "openapi: 3.0x",
            "openapi: {a: b}",
            "openapi: ~",
    })
    void anUnknownOrMissingVersionIsDetectedAsNothing(String yaml) {
        assertEquals(Optional.empty(), detect(yaml));
    }

    @Test
    void newDocumentsDeclareTheVersionTheyWereCreatedFor() {
        assertEquals("3.0.3", OasDocument.newDocument(DocumentFormat.YAML).getOpenApiVersion());
        assertEquals("3.0.3",
                OasDocument.newDocument(DocumentFormat.YAML, OasVersion.V3_0).getOpenApiVersion());
        OasDocument v31 = OasDocument.newDocument(DocumentFormat.JSON, OasVersion.V3_1);
        assertEquals("3.1.0", v31.getOpenApiVersion());
        assertEquals(Optional.of(OasVersion.V3_1), v31.getVersion());
        OasDocument v32 = OasDocument.newDocument(DocumentFormat.YAML, OasVersion.V3_2);
        assertEquals("3.2.0", v32.getOpenApiVersion());
        assertEquals(Optional.of(OasVersion.V3_2), v32.getVersion());
    }

    /** What 3.1 introduced stays in 3.2: the version checks ask "at least", not "exactly". */
    @Test
    void isAtLeastFollowsTheOrderOfTheVersions() {
        assertTrue(OasVersion.V3_2.isAtLeast(OasVersion.V3_1));
        assertTrue(OasVersion.V3_1.isAtLeast(OasVersion.V3_1));
        assertTrue(OasVersion.V3_1.isAtLeast(OasVersion.V3_0));
        assertFalse(OasVersion.V3_0.isAtLeast(OasVersion.V3_1));
        assertFalse(OasVersion.V3_1.isAtLeast(OasVersion.V3_2));
    }

    @Test
    void labelsNameTheVersion() {
        assertEquals(List.of("OpenAPI 3.0", "OpenAPI 3.1", "OpenAPI 3.2"),
                Arrays.stream(OasVersion.values()).map(OasVersion::label).toList());
    }

    /** OAS Buddy 3 does not open Swagger 2.0; the message points at OAS Buddy 2.x, which converts it. */
    @ParameterizedTest
    @CsvSource({
            "petstore-2.0.yaml, YAML",
            "petstore-2.0.json, JSON",
    })
    void aSwagger20DocumentIsRefusedOnRead(String fixture, DocumentFormat format) {
        UnsupportedDocumentException refused =
                assertThrows(UnsupportedDocumentException.class, () -> loadFixture(fixture, format));

        assertEquals(OasVersion.SWAGGER_20_NOT_SUPPORTED, refused.getMessage());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "swagger: '2.0'                | true",
            "swagger: 2.0                  | true",
            "swagger: '1.2'                | true",
            "openapi: 3.0.3                | false",
            "{swagger: '2.0', openapi: 3.0.3} | false",
            "info: {title: t}              | false",
    })
    void anySwaggerKeyWithoutAnOpenapiKeyIsSwagger(String yaml, boolean expected) throws IOException {
        JsonNode root = new ObjectMapper(new YAMLFactory()).readTree(yaml);

        assertEquals(expected, OasVersion.isSwagger20(root));
    }

    /**
     * Detecting reads the version key as it is; an unquoted number is not rewritten as text (tree
     * equality tells a number from a string, so it is enough).
     */
    @ParameterizedTest
    @CsvSource({
            "petstore-3.1.yaml, YAML",
            "petstore-3.1.json, JSON",
    })
    void detectingTheVersionNeverChangesTheDocument(String fixture, DocumentFormat format) throws IOException {
        OasDocument document = loadFixture(fixture, format);
        ObjectNode before = document.getRoot().deepCopy();

        document.getVersion();

        assertEquals(before, document.getRoot());
    }

    @Test
    void anUnquotedVersionNumberIsLeftAsANumber() {
        OasDocument document = DocumentReader.read("openapi: 3.0\ninfo: {title: t, version: '1'}\n",
                DocumentFormat.YAML);

        document.getVersion();

        assertEquals(true, document.getRoot().get("openapi").isNumber());
    }

    private static Optional<OasVersion> detect(String yaml) {
        return OasVersion.detect(DocumentReader.read(yaml, DocumentFormat.YAML).getRoot());
    }

    private static OasDocument loadFixture(String name, DocumentFormat format) throws IOException {
        try (InputStream is = OasVersionTest.class.getResourceAsStream("/fixtures/" + name)) {
            if (is == null) {
                throw new IOException("Fixture not found: " + name);
            }
            return DocumentReader.read(new String(is.readAllBytes(), StandardCharsets.UTF_8), format);
        }
    }
}
