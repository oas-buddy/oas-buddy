package no.maddin.oasbuddy.core.validation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The checks see OAS 3.2's {@code query} operation and the custom methods under {@code additionalOperations}. */
class AdditionalOperationsCheckTest {

    @Test
    void pathParametersTagsAndLinksAreCheckedInQueryAndCustomOperations() {
        String document = """
                openapi: 3.2.0
                info: {title: t, version: '1'}
                paths:
                  /pets/{petId}:
                    query:
                      tags: [nowhere]
                      responses:
                        '200':
                          description: ok
                          links:
                            Copy: {operationId: copyPet}
                    additionalOperations:
                      COPY:
                        operationId: copyPet
                        responses:
                          '200':
                            description: ok
                            links:
                              Missing: {operationId: noSuchOperation}
                """;

        List<String> messages = new OasValidator().validate(document).messages().stream()
                .map(ValidationMessage::message).toList();

        assertEquals(List.of(
                "QUERY /pets/{petId} uses undefined tag \"nowhere\".",
                "Link targets operationId \"noSuchOperation\", which no operation declares"
                        + " (at paths → /pets/{petId} → additionalOperations → COPY → responses → 200 → links → Missing)",
                "Path parameter 'petId' is not declared (at QUERY /pets/{petId})",
                "Path parameter 'petId' is not declared (at COPY /pets/{petId})"),
                messages);
    }
}
