package no.maddin.oasbuddy.core.validation;

import no.maddin.oasbuddy.core.document.OasVersion;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Discriminator mapping targets that are not in the document. */
class DiscriminatorCheckTest {

    @ParameterizedTest
    @EnumSource(OasVersion.class)
    void aDanglingLocalReferenceIsAnErrorAndAnUnknownNameAWarning(OasVersion version) {
        List<String> messages = new OasValidator().validate("""
                openapi: %s
                info: {title: t, version: '1'}
                paths: {}
                components:
                  schemas:
                    Dog: {type: object}
                    Pet:
                      oneOf:
                        - $ref: '#/components/schemas/Dog'
                      discriminator:
                        propertyName: petType
                        mapping:
                          dog: '#/components/schemas/Dog'
                          hound: Dog
                          cat: '#/components/schemas/Cat'
                          bird: Bird
                          fish: https://example.com/api.yaml#/components/schemas/Fish
                          snake: ./Snake
                    Owner:
                      type: object
                      properties:
                        discriminator:
                          type: object
                          example:
                            mapping:
                              x: Nothing
                """.formatted(version.newDocumentVersion())).messages().stream()
                .map(m -> m.severity() + ": " + m.message())
                .toList();

        assertEquals(List.of(
                "ERROR: Discriminator mapping refers to #/components/schemas/Cat, which does not resolve"
                        + " (at components.schemas.Pet.discriminator.mapping.cat)",
                "WARNING: Discriminator mapping names \"Bird\", which is not a declared schema"
                        + " (at components.schemas.Pet.discriminator.mapping.bird)"),
                messages);
    }

    @ParameterizedTest
    @EnumSource(value = OasVersion.class, names = "V3_2")
    void aDanglingDefaultMappingIsReported(OasVersion version) {
        List<String> messages = new OasValidator().validate("""
                openapi: %s
                info: {title: t, version: '1'}
                paths: {}
                components:
                  schemas:
                    Pet:
                      type: object
                      discriminator:
                        propertyName: petType
                        defaultMapping: '#/components/schemas/Gone'
                """.formatted(version.newDocumentVersion())).messages().stream()
                .map(ValidationMessage::message)
                .toList();

        assertEquals(List.of("Discriminator mapping refers to #/components/schemas/Gone, which does not resolve"
                + " (at components.schemas.Pet.discriminator.defaultMapping)"), messages);
    }
}
