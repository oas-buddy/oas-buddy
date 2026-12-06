package no.maddin.oasbuddy.core.model;

import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A schema's {@code discriminator}: {@code propertyName}, {@code mapping} and (OAS 3.2) {@code defaultMapping}. */
class DiscriminatorTest {

    private static final String DOG = "#/components/schemas/Dog";

    @Test
    void aReadAddsNothing() {
        ObjectNode schema = JsonNodeFactory.instance.objectNode();
        Discriminator discriminator = new Schema(schema).getDiscriminator();

        assertAll(
                () -> assertNull(discriminator.getPropertyName()),
                () -> assertNull(discriminator.getDefaultMapping()),
                () -> assertEquals(List.of(), discriminator.mappingValues()),
                () -> assertNull(discriminator.getMapping("dog")),
                () -> assertFalse(discriminator.isDeclared()),
                () -> assertTrue(schema.isEmpty()));
    }

    @Test
    void writingAddsTheObjectAndClearingTheLastFieldRemovesIt() {
        ObjectNode schema = JsonNodeFactory.instance.objectNode();
        Discriminator discriminator = new Schema(schema).getDiscriminator();

        discriminator.setPropertyName("petType");
        discriminator.putMapping("dog", DOG);
        discriminator.putMapping("cat", "Cat");
        discriminator.setDefaultMapping("Pet");

        assertEquals("petType", discriminator.getPropertyName());
        assertEquals(List.of("dog", "cat"), discriminator.mappingValues());
        assertEquals(DOG, discriminator.getMapping("dog"));
        assertEquals("Pet", discriminator.getDefaultMapping());

        discriminator.putMapping("dog", "Dog");
        assertEquals(List.of("dog", "cat"), discriminator.mappingValues(), "a changed target keeps its position");
        assertTrue(discriminator.renameMapping("dog", "hound"));
        assertEquals(List.of("hound", "cat"), discriminator.mappingValues(), "renamed in place");
        assertFalse(discriminator.renameMapping("hound", "cat"), "a collision is refused");

        discriminator.removeMapping("hound");
        discriminator.removeMapping("cat");
        assertFalse(schema.get("discriminator").has("mapping"), "no mapping: {} husk");
        discriminator.setDefaultMapping(" ");
        discriminator.setPropertyName(null);
        assertTrue(schema.isEmpty(), "no discriminator: {} husk");
    }

    @Test
    void aDiscriminatorThatIsNotAnObjectIsNotRewritten() {
        ObjectNode schema = JsonNodeFactory.instance.objectNode();
        schema.put("discriminator", "petType");
        Discriminator discriminator = new Schema(schema).getDiscriminator();

        discriminator.setPropertyName("kind");
        discriminator.putMapping("dog", DOG);

        assertFalse(discriminator.isEditable());
        assertTrue(discriminator.isDeclared());
        assertEquals("petType", schema.get("discriminator").asString(""));
    }
}
