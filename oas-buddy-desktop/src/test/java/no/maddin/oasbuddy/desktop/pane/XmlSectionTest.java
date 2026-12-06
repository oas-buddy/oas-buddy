package no.maddin.oasbuddy.desktop.pane;

import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import no.maddin.oasbuddy.core.document.DocumentFormat;
import no.maddin.oasbuddy.core.document.DocumentReader;
import no.maddin.oasbuddy.core.document.OasDocument;
import no.maddin.oasbuddy.core.model.Schema;
import no.maddin.oasbuddy.core.model.Xml;
import org.junit.jupiter.api.Test;
import org.testfx.framework.junit5.ApplicationTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The {@code xml} of a schema and of a property, and OAS 3.2's {@code nodeType}. */
class XmlSectionTest extends ApplicationTest {

    private StackPane holder;
    private OasDocument document;

    @Override
    public void start(Stage stage) {
        holder = new StackPane();
        stage.setScene(new Scene(holder, 1400, 1000));
        stage.show();
    }

    @Test
    void in30EveryFieldIsEditableAndNodeTypeIsNotOffered() {
        show("3.0.3", "");
        assertFalse(section().isExpanded(), "nothing to show yet");
        assertTrue(lookup("." + XmlSection.NODE_TYPE_CLASS).queryAll().isEmpty(), "3.2 only");

        interact(() -> {
            text(XmlSection.NAME_CLASS).setText("pet");
            text(XmlSection.NAMESPACE_CLASS).setText("https://example.com/pets");
            text(XmlSection.PREFIX_CLASS).setText("p");
            flag(XmlSection.ATTRIBUTE_CLASS).setSelected(true);
            flag(XmlSection.WRAPPED_CLASS).setSelected(true);
        });

        Xml xml = pet().getXml();
        assertEquals(List.of("pet", "https://example.com/pets", "p"),
                List.of(xml.getName(), xml.getNamespace(), xml.getPrefix()));
        assertTrue(xml.isAttribute());
        assertTrue(xml.isWrapped());

        interact(() -> {
            text(XmlSection.NAME_CLASS).setText("");
            text(XmlSection.NAMESPACE_CLASS).setText("");
            text(XmlSection.PREFIX_CLASS).setText("");
            flag(XmlSection.ATTRIBUTE_CLASS).setSelected(false);
            flag(XmlSection.WRAPPED_CLASS).setSelected(false);
        });
        assertFalse(document.getRoot().at("/components/schemas/Pet").has("xml"), "clearing every field removes xml");
    }

    @Test
    void in32NodeTypeIsOfferedAndTheDeprecatedFlagsAreNot() {
        show("3.2.0", "");
        assertTrue(lookup("." + XmlSection.ATTRIBUTE_CLASS).queryAll().isEmpty(), "deprecated in 3.2");
        assertTrue(lookup("." + XmlSection.WRAPPED_CLASS).queryAll().isEmpty(), "deprecated in 3.2");
        assertEquals(List.of(XmlSection.DEFAULT_NODE_TYPE, "element", "attribute", "text", "cdata", "none"),
                lookup("." + XmlSection.NODE_TYPE_CLASS).queryComboBox().getItems());

        interact(() -> lookup("." + XmlSection.NODE_TYPE_CLASS).queryComboBox().setValue("cdata"));
        assertEquals("cdata", pet().getXml().getNodeType());

        interact(() -> lookup("." + XmlSection.NODE_TYPE_CLASS).queryComboBox()
                .setValue(XmlSection.DEFAULT_NODE_TYPE));
        assertFalse(document.getRoot().at("/components/schemas/Pet").has("xml"));
    }

    /** The form never hides what is in the file. */
    @Test
    void theFileDecidesWhatElseIsShown() {
        show("3.2.0", """
                      xml:
                        wrapped: true
                """);
        assertTrue(section().isExpanded());
        assertTrue(flag(XmlSection.WRAPPED_CLASS).isSelected(), "a deprecated flag in the file is shown");
        assertTrue(lookup("." + XmlSection.ATTRIBUTE_CLASS).queryAll().isEmpty());

        show("3.1.0", """
                      xml:
                        nodeType: text
                """);
        assertEquals("text", lookup("." + XmlSection.NODE_TYPE_CLASS).queryComboBox().getValue(),
                "a 3.1 document shows a nodeType that is in the file");
    }

    @Test
    void aPropertyHasItsOwnSectionInItsDetails() {
        show("3.1.0", "");
        interact(() -> lookup(".toggle-button").queryAllAs(ToggleButton.class).stream()
                .filter(b -> "Details".equals(b.getText())).findFirst().orElseThrow().fire());
        List<TextField> names = lookup("." + XmlSection.NAME_CLASS).queryAllAs(TextField.class).stream().toList();
        assertEquals(2, names.size(), "the schema's own and the property's");

        interact(() -> names.getLast().setText("id-attr"));

        assertEquals("id-attr", pet().getProperty("id").getXml().getName());
        assertFalse(pet().getXml().isDeclared());
    }

    @Test
    void showingTheSectionAddsNothing() {
        show("3.2.0", """
                      xml:
                        name: pet
                        attribute: true
                """);
        var before = document.getRoot().deepCopy();
        interact(() -> lookup(".titled-pane").queryAllAs(TitledPane.class).forEach(p -> p.setExpanded(true)));

        assertEquals(before, document.getRoot());
    }

    private void show(String openapi, String xml) {
        document = DocumentReader.read("""
                openapi: %s
                info: {title: t, version: '1'}
                paths: {}
                components:
                  schemas:
                    Pet:
                      type: object
                      properties:
                        id: {type: integer}
                %s""".formatted(openapi, xml), DocumentFormat.YAML);
        var pane = SchemaPane.build(document, "Pet", (from, to) -> true, name -> { });
        interact(() -> holder.getChildren().setAll(pane));
    }

    private Schema pet() {
        return document.getComponents().getSchemas().getSchema("Pet");
    }

    private TitledPane section() {
        return lookup("." + XmlSection.SECTION_CLASS).queryAs(TitledPane.class);
    }

    private TextField text(String styleClass) {
        return lookup("." + styleClass).queryAs(TextField.class);
    }

    private CheckBox flag(String styleClass) {
        return lookup("." + styleClass).queryAs(CheckBox.class);
    }
}
