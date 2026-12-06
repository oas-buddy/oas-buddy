package no.maddin.oasbuddy.core.validation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Undefined and duplicate tags, which the OAS schema does not flag on its own. A loaded document using an
 * undefined tag is not rewritten (see {@code core.model.Tags}), so this is where it is reported
 * instead — as a warning, not an error: OAS does not require a tag an operation uses to be declared
 * at the root, unlike a duplicate root name, which really is a spec violation.
 */
class TagCheckTest {

    private final OasValidator validator = new OasValidator();

    @Test
    void anOperationTaggedWithSomethingUndefinedIsReported() {
        List<String> messages = messages("""
                tags:
                  - name: pets
                paths:
                  /pets:
                    get:
                      tags: [pets, ghost]
                      responses:
                        '200':
                          description: ok
                """);

        assertEquals(List.of("GET /pets uses undefined tag \"ghost\"."), messages);
    }

    @Test
    void aDefinedTagIsNotReported() {
        List<String> messages = messages("""
                tags:
                  - name: pets
                paths:
                  /pets:
                    get:
                      tags: [pets]
                      responses:
                        '200':
                          description: ok
                """);

        assertEquals(List.of(), messages);
    }

    @Test
    void anOperationWithNoTagsIsNotReported() {
        List<String> messages = messages("""
                paths:
                  /pets:
                    get:
                      responses:
                        '200':
                          description: ok
                """);

        assertEquals(List.of(), messages);
    }

    /**
     * A duplicate name is a real spec violation, so it is an error — reported once, by name, and not
     * again by the 3.0 schema's {@code uniqueItems}, which would only catch identical entries anyway.
     */
    @Test
    void aDuplicateTagNameInTheRootListIsReportedOnceAsAnError() {
        var result = validator.validate(document("""
                tags:
                  - name: pets
                  - name: pets
                  - name: pets
                paths: {}
                """));

        assertEquals(List.of(new ValidationMessage(ValidationSeverity.ERROR,
                "Tag \"pets\" is declared more than once (at tags)")), result.messages());
    }

    /** The 3.1 schema does not check it at all; two entries differing elsewhere are still duplicates. */
    @Test
    void aDuplicateTagNameIsReportedIn31Too() {
        var result = validator.validate("""
                openapi: 3.1.0
                info: {title: T, version: '1'}
                tags:
                  - name: pets
                  - {name: pets, description: again}
                paths: {}
                """);

        assertEquals(List.of(new ValidationMessage(ValidationSeverity.ERROR,
                "Tag \"pets\" is declared more than once (at tags)")), result.messages());
    }

    /**
     * A warning, not an error: it must reach {@code MainApp}'s validation panel (which shows both),
     * but it must not make an otherwise-valid document read as invalid.
     */
    @Test
    void undefinedTagsAreReportedAsWarningsRatherThanErrors() {
        var result = validator.validate(document("""
                paths:
                  /pets:
                    get:
                      tags: [ghost]
                      responses:
                        '200':
                          description: ok
                """));

        assertTrue(result.messages().stream()
                .anyMatch(m -> m.severity() == ValidationSeverity.WARNING
                        && m.message().contains("undefined tag")));
        assertTrue(result.isValid(), "an undefined tag is a warning, not an error");
    }

    private List<String> messages(String body) {
        return validator.validate(document(body)).messages().stream()
                .filter(m -> m.message().contains("tag"))
                .map(ValidationMessage::message)
                .toList();
    }

    private static String document(String body) {
        return """
                openapi: 3.0.3
                info:
                  title: t
                  version: '1'
                """ + (body.contains("paths:") ? "" : "paths: {}\n") + body;
    }
}
