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

/** A schema's {@code xml}, and OAS 3.2's {@code nodeType}. */
class XmlTest {

    @Test
    void aReadAddsNothing() {
        ObjectNode schema = JsonNodeFactory.instance.objectNode();
        Xml xml = new Schema(schema).getXml();

        assertAll(
                () -> assertNull(xml.getName()),
                () -> assertNull(xml.getNodeType()),
                () -> assertFalse(xml.isAttribute()),
                () -> assertFalse(xml.isWrapped()),
                () -> assertFalse(xml.isDeclared()),
                () -> assertTrue(schema.isEmpty()));
    }

    @Test
    void writingAddsTheObjectInOrderAndClearingTheLastFieldRemovesIt() {
        ObjectNode schema = JsonNodeFactory.instance.objectNode();
        Xml xml = new Schema(schema).getXml();

        xml.setName("pet");
        xml.setNamespace("https://example.com/pets");
        xml.setPrefix("p");
        xml.setAttribute(true);
        xml.setWrapped(true);
        xml.setNodeType("element");

        assertEquals(List.of("name", "namespace", "prefix", "attribute", "wrapped", "nodeType"),
                List.copyOf(schema.get("xml").propertyNames()));
        assertTrue(schema.get("xml").get("attribute").isBoolean(), "written as a boolean");

        xml.setName(" ");
        xml.setNamespace(null);
        xml.setPrefix(null);
        xml.setAttribute(false);
        xml.setWrapped(false);
        assertTrue(schema.has("xml"), "nodeType is still there");
        xml.setNodeType(null);
        assertTrue(schema.isEmpty(), "no xml: {} husk");
    }

    @Test
    void anXmlThatIsNotAnObjectIsNotRewritten() {
        ObjectNode schema = JsonNodeFactory.instance.objectNode();
        schema.put("xml", "pet");
        Xml xml = new Schema(schema).getXml();

        xml.setName("other");
        xml.setWrapped(true);

        assertFalse(xml.isEditable());
        assertEquals("pet", schema.get("xml").asString(""));
    }
}
