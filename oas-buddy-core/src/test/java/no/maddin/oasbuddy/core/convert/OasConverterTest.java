package no.maddin.oasbuddy.core.convert;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import no.maddin.oasbuddy.core.document.DocumentFormat;
import no.maddin.oasbuddy.core.document.DocumentReader;
import no.maddin.oasbuddy.core.document.JsonNodes;
import no.maddin.oasbuddy.core.document.OasDocument;
import no.maddin.oasbuddy.core.document.OasVersion;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OasConverterTest {

    private static final String DOC_3_0 = """
            openapi: 3.0.3
            info:
              title: Pets
              version: 1.0.0
            paths:
              /pets:
                get:
                  summary: List pets
                  responses:
                    '200':
                      description: ok
            components:
              schemas:
                Pet:
                  type: object
            """;

    /** 3.0 → 3.1: renames {@code summary} to {@code title} in place and reports one conflict. */
    private static final ConversionStep RENAMING_3_0_TO_3_1 = new FakeStep(OasVersion.V3_0, OasVersion.V3_1) {
        @Override
        public List<Conflict> apply(ObjectNode root) {
            root.put("openapi", "3.1.0");
            if (!(root.at("/paths/~1pets/get") instanceof ObjectNode operation)) {
                return List.of();
            }
            JsonNodes.renameField(operation, "summary", "title");
            return List.of(Conflict.at(List.of("paths", "/pets", "get", "summary"), "renamed", "kept as title"));
        }
    };

    private static final ConversionStep PLAIN_3_1_TO_3_0 = new FakeStep(OasVersion.V3_1, OasVersion.V3_0) {
        @Override
        public List<Conflict> apply(ObjectNode root) {
            root.put("openapi", "3.0.3");
            return List.of();
        }
    };

    private static final ConversionStep PLAIN_3_1_TO_3_2 = new FakeStep(OasVersion.V3_1, OasVersion.V3_2) {
        @Override
        public List<Conflict> apply(ObjectNode root) {
            root.put("openapi", "3.2.0");
            return List.of(Conflict.at(List.of(), "bumped", "nothing lost"));
        }
    };

    private final OasConverter converter =
            new OasConverter(List.of(RENAMING_3_0_TO_3_1, PLAIN_3_1_TO_3_0));

    @Test
    void theOriginalDocumentIsNeverTouched() {
        OasDocument original = read(DOC_3_0);
        JsonNode before = original.getRoot().deepCopy();

        ConversionResult result = converter.convert(original, OasVersion.V3_1);

        assertEquals(before, original.getRoot());
        assertNotSame(original.getRoot(), result.converted().getRoot());
        assertEquals(OasVersion.V3_1, result.converted().getVersion().orElseThrow());
    }

    @Test
    void keyOrderIsPreservedThroughAConversion() {
        OasDocument converted = converter.convert(read(DOC_3_0), OasVersion.V3_1).converted();

        assertEquals(List.of("openapi", "info", "paths", "components"), JsonNodes.fieldNames(converted.getRoot()));
        assertEquals(List.of("title", "responses"),
                JsonNodes.fieldNames(converted.getRoot().at("/paths/~1pets/get")));
    }

    @Test
    void theConvertedDocumentKeepsTheOriginalsFormat() {
        OasDocument json = DocumentReader.read("{\"openapi\": \"3.0.3\", \"info\": {}, \"paths\": {}}",
                DocumentFormat.JSON);

        assertEquals(DocumentFormat.JSON, converter.convert(json, OasVersion.V3_1).converted().getFormat());
    }

    @Test
    void stepsAreChainedToReachAVersionNoSingleStepGoesTo() {
        List<OasVersion> ran = new ArrayList<>();
        OasConverter recording = new OasConverter(List.of(
                recording(PLAIN_3_1_TO_3_2, ran), recording(RENAMING_3_0_TO_3_1, ran)));

        ConversionResult result = recording.convert(read(DOC_3_0), OasVersion.V3_2);

        assertEquals(List.of(OasVersion.V3_0, OasVersion.V3_1), ran);
        assertEquals(OasVersion.V3_2, result.converted().getVersion().orElseThrow());
        assertEquals(List.of(
                new Conflict("GET /pets → summary", "renamed", "kept as title"),
                new Conflict("document root", "bumped", "nothing lost")), result.conflicts(),
                "every step's conflicts, in the order the steps ran");
    }

    @Test
    void aStepsConflictsAreReportedWithTheirLocation() {
        ConversionResult result = converter.convert(read(DOC_3_0), OasVersion.V3_1);

        assertEquals(List.of(new Conflict("GET /pets → summary", "renamed", "kept as title")), result.conflicts());
        assertFalse(result.isLossless());
    }

    @Test
    void aLosslessConversionReportsNoConflicts() {
        OasDocument v31 = converter.convert(read(DOC_3_0), OasVersion.V3_1).converted();

        ConversionResult back = converter.convert(v31, OasVersion.V3_0);

        assertTrue(back.isLossless());
    }

    @Test
    void convertingToTheSameVersionReturnsAnUnchangedCopy() {
        OasDocument original = read(DOC_3_0);

        ConversionResult result = converter.convert(original, OasVersion.V3_0);

        assertEquals(original.getRoot(), result.converted().getRoot());
        assertNotSame(original.getRoot(), result.converted().getRoot());
        assertTrue(result.isLossless());
    }

    @Test
    void aDocumentWithoutAKnownVersionIsRefused() {
        OasDocument unknown = read("openapi: 3.3.0\ninfo: {}\npaths: {}\n");

        assertThrows(IllegalArgumentException.class, () -> converter.convert(unknown, OasVersion.V3_1));
    }

    @Test
    void aMissingStepMeansNoRoute() {
        OasConverter onlyBack = new OasConverter(List.of(PLAIN_3_1_TO_3_0));

        assertThrows(IllegalArgumentException.class, () -> onlyBack.convert(read(DOC_3_0), OasVersion.V3_1));
    }

    @Test
    void aStepThatForgetsToChangeTheVersionIsABugAndTheOriginalSurvivesIt() {
        OasConverter broken = new OasConverter(List.of(new FakeStep(OasVersion.V3_0, OasVersion.V3_1) {
            @Override
            public List<Conflict> apply(ObjectNode root) {
                root.remove("components");
                return List.of();
            }
        }));
        OasDocument original = read(DOC_3_0);
        JsonNode before = original.getRoot().deepCopy();

        assertThrows(IllegalStateException.class, () -> broken.convert(original, OasVersion.V3_1));
        assertEquals(before, original.getRoot());
    }

    @Test
    void stepsMustChangeTheVersionAndMayNotOverlap() {
        assertThrows(IllegalArgumentException.class,
                () -> new OasConverter(List.of(new FakeStep(OasVersion.V3_0, OasVersion.V3_0))));
        assertThrows(IllegalArgumentException.class, () -> new OasConverter(List.of(
                RENAMING_3_0_TO_3_1, new FakeStep(OasVersion.V3_0, OasVersion.V3_1))));
    }

    @Test
    void targetsListsEveryReachableVersion() {
        assertEquals(Set.of(OasVersion.V3_1), converter.targets(OasVersion.V3_0));
        assertEquals(Set.of(OasVersion.V3_0), converter.targets(OasVersion.V3_1));
        assertEquals(Set.of(), new OasConverter(List.of()).targets(OasVersion.V3_0));
    }

    private static OasDocument read(String yaml) {
        return DocumentReader.read(yaml, DocumentFormat.YAML);
    }

    private static ConversionStep recording(ConversionStep step, List<OasVersion> ran) {
        return new FakeStep(step.from(), step.to()) {
            @Override
            public List<Conflict> apply(ObjectNode root) {
                ran.add(step.from());
                return step.apply(root);
            }
        };
    }

    private static class FakeStep implements ConversionStep {
        private final OasVersion from;
        private final OasVersion to;

        FakeStep(OasVersion from, OasVersion to) {
            this.from = from;
            this.to = to;
        }

        @Override
        public OasVersion from() {
            return from;
        }

        @Override
        public OasVersion to() {
            return to;
        }

        @Override
        public List<Conflict> apply(ObjectNode root) {
            return List.of();
        }
    }
}
