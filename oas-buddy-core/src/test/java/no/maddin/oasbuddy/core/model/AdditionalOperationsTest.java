package no.maddin.oasbuddy.core.model;

import no.maddin.oasbuddy.core.document.DocumentFormat;
import no.maddin.oasbuddy.core.document.DocumentReader;
import no.maddin.oasbuddy.core.document.OasDocument;
import no.maddin.oasbuddy.core.document.OasVersion;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** OAS 3.2's {@code QUERY} method and custom methods under {@code additionalOperations}. */
class AdditionalOperationsTest {

    private static final String DOCUMENT = """
            openapi: 3.2.0
            info: {title: t, version: '1'}
            paths:
              /pets:
                additionalOperations:
                  COPY:
                    operationId: copyPets
                    tags: [pets]
                    responses: {'200': {description: ok}}
                  odd: ~
                query:
                  operationId: queryPets
                  tags: [pets]
                  responses: {'200': {description: ok}}
                get:
                  operationId: listPets
                  responses: {'200': {description: ok}}
            """;

    @Test
    void queryIsOfferedFrom32AndStandardNamesAreRecognisedInAnyCase() {
        assertAll(
                () -> assertFalse(HttpMethod.offeredIn(OasVersion.V3_1).contains(HttpMethod.QUERY)),
                () -> assertEquals(HttpMethod.QUERY, HttpMethod.offeredIn(OasVersion.V3_2).getLast()),
                () -> assertTrue(HttpMethod.isStandard("Query")),
                () -> assertTrue(HttpMethod.isStandard("get")),
                () -> assertFalse(HttpMethod.isStandard("COPY")));
    }

    @Test
    void allOperationsListsTheFixedFieldsThenTheCustomOnesSkippingNonObjects() {
        PathItem pets = document().getPaths().getPathItem("/pets");

        assertEquals(List.of("GET", "QUERY", "COPY"),
                pets.allOperations().keySet().stream().map(OperationMethod::label).toList());
        assertEquals(List.of("COPY", "odd"), pets.getAdditionalOperations().names(), "names() hides nothing");
    }

    @Test
    void findersSeeQueryAndCustomOperations() {
        OasDocument document = document();

        assertAll(
                () -> assertEquals(List.of("QUERY /pets", "COPY /pets"), TagUsages.find(document, "pets")),
                () -> assertEquals(List.of("listPets", "queryPets", "copyPets"), OperationIds.all(document)));
    }

    @Test
    void aStandardNameIsRefusedInAnyCaseAndACollisionToo() {
        AdditionalOperations additional = document().getPaths().getPathItem("/pets").getAdditionalOperations();

        assertAll(
                () -> assertNull(additional.add("get")),
                () -> assertNull(additional.add("Query")),
                () -> assertNull(additional.add(" ")),
                () -> assertNotNull(additional.refusal("COPY"), "already there"),
                () -> assertFalse(additional.rename("COPY", "post")),
                () -> assertFalse(additional.rename("COPY", "odd")),
                () -> assertEquals(List.of("COPY", "odd"), additional.names()));
    }

    @Test
    void addingRenamingAndRemovingKeepOrderAndLeaveNoHusk() {
        OasDocument document = OasDocument.newDocument(DocumentFormat.YAML, OasVersion.V3_2);
        PathItem item = document.getPaths().addPath("/files");
        AdditionalOperations additional = item.getAdditionalOperations();
        assertTrue(additional.names().isEmpty());
        assertFalse(document.getRoot().get("paths").get("/files").has(AdditionalOperations.FIELD),
                "reading adds nothing");

        additional.add("COPY");
        additional.add("LINK");
        assertTrue(additional.rename("COPY", "MOVE"));
        assertEquals(List.of("MOVE", "LINK"), additional.names(), "renamed in place");

        item.removeOperation(OperationMethod.additional("MOVE"));
        item.removeOperation(OperationMethod.additional("LINK"));
        assertFalse(document.getRoot().get("paths").get("/files").has(AdditionalOperations.FIELD));
    }

    private static OasDocument document() {
        return DocumentReader.read(DOCUMENT, DocumentFormat.YAML);
    }
}
