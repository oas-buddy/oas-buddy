package no.maddin.oasbuddy.desktop.pane;

import tools.jackson.databind.node.ObjectNode;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import no.maddin.oasbuddy.core.document.DocumentFormat;
import no.maddin.oasbuddy.core.document.OasDocument;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.model.Content;
import no.maddin.oasbuddy.core.model.MediaType;
import org.junit.jupiter.api.Test;
import org.testfx.framework.junit5.ApplicationTest;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * OAS 3.2: a {@code content} entry is inline or a reference to {@code components.mediaTypes},
 * switched with the same Inline / {@code → Name} picker responses and parameters have.
 */
class MediaTypeReferencesTest extends ApplicationTest {

    private static final String SOURCE = "." + ContentEditor.SOURCE_CLASS;

    private final List<String> asked = new ArrayList<>();
    private boolean answer = true;
    private StackPane holder;

    @Override
    public void start(Stage stage) {
        holder = new StackPane();
        stage.setScene(new Scene(holder, 1200, 900));
        stage.show();
    }

    @Test
    void thePickerIsOfferedFrom32AndShownForAReferenceIn31() {
        OasDocument older = document(OasVersion.V3_1);
        content(older).add("application/json");
        show(older);
        assertTrue(lookup(SOURCE).queryAll().isEmpty());

        content(older).referTo("application/json", "PetList");
        show(older);
        assertEquals("→ PetList", String.valueOf(picker().getValue()));
        assertTrue(lookup("." + ContentEditor.SCHEMA_CLASS).queryAll().isEmpty(), "a reference has no form");
    }

    @Test
    void referringAnEmptyMediaTypeDoesNotAsk() {
        OasDocument document = documentWithComponent();
        content(document).add("application/json");
        show(document);

        interact(() -> choose(picker(), "→ PetList"));

        assertEquals(List.of(), asked);
        assertEquals("PetList", content(document).get("application/json").getReferencedMediaTypeName());
        assertTrue(lookup("." + ContentEditor.SCHEMA_CLASS).queryAll().isEmpty(), "the form is gone");
    }

    @Test
    void referringAPopulatedMediaTypeAsksAndDecliningKeepsIt() {
        OasDocument document = documentWithComponent();
        content(document).add("application/json").getSchema().setType("string");
        show(document);
        answer = false;

        interact(() -> choose(picker(), "→ PetList"));

        assertEquals(1, asked.size());
        assertTrue(asked.getFirst().startsWith("Replace the inline application/json media type"), asked::toString);
        MediaType media = content(document).get("application/json");
        assertFalse(media.isReference());
        assertEquals("string", media.findSchema().getType());
        assertEquals("Inline", String.valueOf(picker().getValue()), "the picker went back");
    }

    @Test
    void goingInlineCopiesTheComponent() {
        OasDocument document = documentWithComponent();
        content(document).referTo("application/json", "PetList");
        show(document);

        interact(() -> choose(picker(), "Inline"));

        MediaType media = content(document).get("application/json");
        assertFalse(media.isReference());
        assertEquals("array", media.findSchema().getType());
        assertEquals("Pets", media.getDescription());
        assertEquals(List.of(), asked, "nothing is lost going inline");
    }

    @Test
    void aReferenceThatCannotBeFollowedIsShownAsItIs() {
        OasDocument document = document(OasVersion.V3_2);
        content(document).referTo("application/json", "PetList");
        ((ObjectNode) document.getRoot().at("/components/responses/Ok/content/application~1json"))
                .put("$ref", "other.yaml#/PetList");
        show(document);

        assertEquals("$ref: other.yaml#/PetList", lookup(SOURCE).queryAs(Label.class).getText());
    }

    @Test
    void theComponentEditorHasTheMediaTypeForm() {
        OasDocument document = documentWithComponent();
        Node pane = MediaTypePane.build(document, "PetList", () -> List.of("Pet"), confirmation(), name -> { });
        interact(() -> holder.getChildren().setAll(pane));

        interact(() -> choose(lookup("." + ContentEditor.SCHEMA_CLASS).queryComboBox(), "→ Pet"));

        assertEquals("#/components/schemas/Pet",
                document.getComponents().getMediaTypes().get("PetList").findSchema().getRef());
    }

    private OasDocument documentWithComponent() {
        OasDocument document = document(OasVersion.V3_2);
        MediaType component = document.getComponents().getMediaTypes().add("PetList");
        component.setDescription("Pets");
        component.getSchema().setType("array");
        return document;
    }

    private static OasDocument document(OasVersion version) {
        OasDocument document = OasDocument.newDocument(DocumentFormat.YAML, version);
        document.getComponents().getResponses().addResponse("Ok").setDescription("ok");
        return document;
    }

    private static Content content(OasDocument document) {
        return document.getComponents().getResponses().getResponse("Ok").getContent();
    }

    private void show(OasDocument document) {
        Node pane = ResponsePane.build(document, "Ok", List::of, confirmation(), name -> { });
        interact(() -> holder.getChildren().setAll(pane));
    }

    private RemovalConfirmation confirmation() {
        return (question, details) -> {
            asked.add(question);
            return answer;
        };
    }

    @SuppressWarnings("unchecked")
    private ComboBox<Object> picker() {
        return (ComboBox<Object>) lookup(SOURCE).queryComboBox();
    }

    @SuppressWarnings("unchecked")
    private static void choose(ComboBox<?> picker, String label) {
        ComboBox<Object> box = (ComboBox<Object>) picker;
        box.setValue(box.getItems().stream()
                .filter(item -> label.equals(String.valueOf(item)))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no choice " + label)));
    }
}
