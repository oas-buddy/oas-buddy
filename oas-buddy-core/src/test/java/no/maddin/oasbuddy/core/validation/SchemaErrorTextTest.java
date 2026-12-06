package no.maddin.oasbuddy.core.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The wording fallbacks, for errors the real schemas rarely or never produce. */
class SchemaErrorTextTest {

    private static final Function<String, Object> NO_SCHEMA = location -> null;

    @Test
    void aNotThatIsNotAPairOfFieldsFallsBackToAPlainNo() throws Exception {
        assertEquals(List.of("This value is not allowed here (at info)"),
                SchemaErrorText.messages(List.of(error("/info", "not", "x#/not")), root("{info: {}}"),
                        location -> Map.of("type", "string")));
    }

    @Test
    void aOneOfWhoseBranchesAreNotSingleFieldsFallsBackToAPlainSentence() throws Exception {
        String expected = "The value matches more than one of the forms allowed here (at info)";
        JsonNode root = root("{info: {}}");
        SchemaError oneOf = error("/info", "oneOf", "x#/oneOf");

        assertEquals(List.of(expected), SchemaErrorText.messages(List.of(oneOf), root,
                location -> List.of(Map.of("required", List.of("a", "b")))));
        assertEquals(List.of(expected), SchemaErrorText.messages(List.of(oneOf), root, NO_SCHEMA));
    }

    @Test
    void anUnknownKeywordKeepsTheValidatorsWording() throws Exception {
        assertEquals(List.of("Should match the pattern (at info → title)"), SchemaErrorText.messages(
                List.of(new SchemaError("/info/title", List.of("pattern"), "x#/pattern", "should match the pattern")),
                root("{info: {title: x}}"), NO_SCHEMA));
    }

    @Test
    void aRootThatIsNotAllowedAtAll() throws Exception {
        assertEquals(List.of("The document is not allowed here"),
                SchemaErrorText.messages(List.of(error("", "false", "x#/false")), root("{}"), NO_SCHEMA));
    }

    @Test
    void anEnumWhoseValuesCannotBeFoundStillSaysWhatIsWrong() throws Exception {
        assertEquals(List.of("An object is not allowed (at info)", "'x' is not allowed (at info → title)"),
                SchemaErrorText.messages(List.of(error("/info", "enum", "x#/enum"), error("/info/title", "enum", "x#/enum")),
                        root("{info: {title: x}}"), NO_SCHEMA));
    }

    @Test
    void locationsTolerateWhatTheDocumentDoesNotHave() throws Exception {
        JsonNode root = root("{list: [a]}");

        assertEquals("list → [x] → y", SchemaErrorText.location("/list/x/y", root));
        assertEquals("a/b", SchemaErrorText.location("/a~1b", root));
    }

    @Test
    void aTypeListReadsAsAlternatives() throws Exception {
        assertEquals(List.of("Expected a value of type string or list, but is 5 (at a)"),
                SchemaErrorText.messages(List.of(new SchemaError("/a", List.of("type"), "x#/type",
                        "the value should be any of [string, array]")), root("{a: 5}"), NO_SCHEMA));
    }

    private static SchemaError error(String instance, String kind, String absolute) {
        return new SchemaError(instance, List.of(kind), absolute, kind + " failed");
    }

    private static JsonNode root(String yaml) throws Exception {
        return new ObjectMapper(new com.fasterxml.jackson.dataformat.yaml.YAMLFactory()).readTree(yaml);
    }
}
