package no.maddin.oasbuddy.core.validation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Path template variables every operation must declare as a {@code path} parameter. */
class PathParameterCheckTest {

    @Test
    void anUndeclaredVariableIsReportedPerOperation() {
        assertEquals(List.of(
                "Path parameter 'id' is not declared (at GET /pets/{id})",
                "Path parameter 'id' is not declared (at DELETE /pets/{id})"), messages("""
                paths:
                  /pets/{id}:
                    get:
                      responses: {'200': {description: ok}}
                    delete:
                      responses: {'204': {description: gone}}
                """));
    }

    @Test
    void aParameterOnThePathItemCoversEveryOperation() {
        assertEquals(List.of(), messages("""
                paths:
                  /pets/{id}:
                    parameters:
                      - {name: id, in: path, required: true, schema: {type: string}}
                    get:
                      responses: {'200': {description: ok}}
                """));
    }

    @Test
    void aParameterOnTheOperationCoversThatOperationOnly() {
        assertEquals(List.of("Path parameter 'id' is not declared (at DELETE /pets/{id})"), messages("""
                paths:
                  /pets/{id}:
                    get:
                      parameters:
                        - {name: id, in: path, required: true, schema: {type: string}}
                      responses: {'200': {description: ok}}
                    delete:
                      responses: {'204': {description: gone}}
                """));
    }

    @Test
    void aReferencedParameterCounts() {
        assertEquals(List.of(), messages("""
                paths:
                  /pets/{id}:
                    get:
                      parameters:
                        - $ref: '#/components/parameters/Id'
                      responses: {'200': {description: ok}}
                components:
                  parameters:
                    Id: {name: id, in: path, required: true, schema: {type: string}}
                """));
    }

    /** A query parameter of the same name is not the path parameter. */
    @Test
    void aParameterInAnotherLocationDoesNotCount() {
        assertEquals(List.of("Path parameter 'id' is not declared (at GET /pets/{id})"), messages("""
                paths:
                  /pets/{id}:
                    get:
                      parameters:
                        - {name: id, in: query, schema: {type: string}}
                      responses: {'200': {description: ok}}
                """));
    }

    /** What a dangling reference declares is unknown; ReferenceCheck reports the reference itself. */
    @Test
    void aDanglingReferenceIsNotAlsoReportedAsAnUndeclaredVariable() {
        assertEquals(List.of("Reference #/components/parameters/Gone does not resolve"
                + " (at paths → /pets/{id} → get → parameters → [0])"), messages("""
                paths:
                  /pets/{id}:
                    get:
                      parameters:
                        - $ref: '#/components/parameters/Gone'
                      responses: {'200': {description: ok}}
                """));
    }

    @Test
    void anExternalReferenceIsNotFollowed() {
        assertEquals(List.of(), messages("""
                paths:
                  /pets/{id}:
                    get:
                      parameters:
                        - $ref: 'common.yaml#/parameters/Id'
                      responses: {'200': {description: ok}}
                """));
    }

    @Test
    void aPathWithoutVariablesOrOperationsIsFine() {
        assertEquals(List.of(), messages("""
                paths:
                  /pets: {}
                  /pets/{id}:
                    summary: no operations yet
                """));
    }

    private static List<String> messages(String rest) {
        return new OasValidator().validate("openapi: 3.0.3\ninfo: {title: T, version: '1'}\n" + rest)
                .messages().stream()
                .map(ValidationMessage::message)
                .toList();
    }
}
