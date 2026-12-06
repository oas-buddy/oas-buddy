package no.maddin.oasbuddy.desktop.pane;

import javafx.event.ActionEvent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import no.maddin.oasbuddy.core.document.DocumentFormat;
import no.maddin.oasbuddy.core.document.DocumentReader;
import no.maddin.oasbuddy.core.document.OasDocument;
import no.maddin.oasbuddy.core.model.Discriminator;
import org.junit.jupiter.api.Test;
import org.testfx.framework.junit5.ApplicationTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A component schema's {@code discriminator}, in every version, and OAS 3.2's {@code defaultMapping}. */
class DiscriminatorSectionTest extends ApplicationTest {

    private static final String DOG = "#/components/schemas/Dog";

    private StackPane holder;
    private OasDocument document;

    @Override
    public void start(Stage stage) {
        holder = new StackPane();
        stage.setScene(new Scene(holder, 1200, 900));
        stage.show();
    }

    @Test
    void in30APropertyNameAndAMappingAreAddedAndEdited() {
        show("3.0.3", "");
        TitledPane section = lookup("." + DiscriminatorSection.SECTION_CLASS).queryAs(TitledPane.class);
        assertFalse(section.isExpanded(), "nothing to show yet");
        assertTrue(lookup("." + DiscriminatorSection.DEFAULT_CLASS).queryAll().isEmpty(), "3.2 only");

        ComboBox<String> property = lookup("." + DiscriminatorSection.PROPERTY_CLASS).queryComboBox();
        assertEquals(List.of("petType", "name"), property.getItems(), "the schema's properties are suggested");
        interact(() -> property.setValue("petType"));
        assertEquals("petType", discriminator().getPropertyName());

        ComboBox<String> newTarget = lookup("." + DiscriminatorSection.NEW_TARGET_CLASS).queryComboBox();
        assertEquals(List.of("#/components/schemas/Pet", DOG), newTarget.getItems());
        interact(() -> {
            lookup("." + DiscriminatorSection.NEW_VALUE_CLASS).queryAs(TextField.class).setText("dog");
            newTarget.getEditor().setText(DOG);
            lookup("." + DiscriminatorSection.ADD_CLASS).queryButton().fire();
        });
        assertEquals(DOG, discriminator().getMapping("dog"));

        interact(() -> lookup("." + DiscriminatorSection.TARGET_CLASS).queryComboBox().getEditor().setText("Dog"));
        assertEquals("Dog", discriminator().getMapping("dog"), "any text is accepted");

        interact(() -> {
            TextField value = lookup("." + DiscriminatorSection.VALUE_CLASS).queryAs(TextField.class);
            value.setText("hound");
            value.fireEvent(new ActionEvent());
        });
        assertEquals(List.of("hound"), discriminator().mappingValues());

        interact(() -> lookup("." + DiscriminatorSection.MAPPING_ROW_CLASS + " .button").queryAs(Button.class).fire());
        assertEquals(List.of(), discriminator().mappingValues());
    }

    @Test
    void in32TheDefaultMappingIsOffered() {
        show("3.2.0", "");
        interact(() -> lookup("." + DiscriminatorSection.DEFAULT_CLASS).queryComboBox().getEditor().setText(DOG));

        assertEquals(DOG, discriminator().getDefaultMapping());
    }

    /** The form never hides what is in the file. */
    @Test
    void in31ADefaultMappingInTheFileIsShownAndTheSectionIsOpen() {
        show("3.1.0", """
                      discriminator:
                        propertyName: petType
                        defaultMapping: Dog
                """);

        assertTrue(lookup("." + DiscriminatorSection.SECTION_CLASS).queryAs(TitledPane.class).isExpanded());
        assertEquals("Dog", lookup("." + DiscriminatorSection.DEFAULT_CLASS).queryComboBox().getEditor().getText());
    }

    @Test
    void showingTheSectionAddsNothing() {
        show("3.2.0", """
                      discriminator:
                        propertyName: petType
                        mapping:
                          dog: '#/components/schemas/Dog'
                """);
        var before = document.getRoot().deepCopy();
        interact(() -> lookup(".titled-pane").queryAllAs(TitledPane.class).forEach(p -> p.setExpanded(true)));

        assertEquals(before, document.getRoot());
    }

    @Test
    void aDiscriminatorThatIsNotAnObjectIsShownNotEdited() {
        show("3.0.3", """
                      discriminator: petType
                """);

        assertTrue(lookup("." + DiscriminatorSection.PROPERTY_CLASS).queryAll().isEmpty());
        assertTrue(lookup("#not-editable").tryQuery().isPresent());
    }

    private void show(String openapi, String discriminator) {
        document = DocumentReader.read("""
                openapi: %s
                info: {title: t, version: '1'}
                paths: {}
                components:
                  schemas:
                    Pet:
                      type: object
                      properties:
                        petType: {type: string}
                        name: {type: string}
                %s    Dog: {type: object}
                """.formatted(openapi, discriminator), DocumentFormat.YAML);
        var pane = SchemaPane.build(document, "Pet", (from, to) -> true, name -> { });
        interact(() -> holder.getChildren().setAll(pane));
    }

    private Discriminator discriminator() {
        return document.getComponents().getSchemas().getSchema("Pet").getDiscriminator();
    }
}
