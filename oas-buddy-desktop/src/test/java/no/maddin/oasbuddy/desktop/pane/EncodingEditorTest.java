package no.maddin.oasbuddy.desktop.pane;

import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import no.maddin.oasbuddy.core.document.DocumentFormat;
import no.maddin.oasbuddy.core.document.OasDocument;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.model.Encoding;
import no.maddin.oasbuddy.core.model.EncodingParts;
import no.maddin.oasbuddy.core.model.MediaType;
import org.junit.jupiter.api.Test;
import org.testfx.framework.junit5.ApplicationTest;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A media type's encodings: {@code encoding} in every version, and OAS 3.2's {@code itemEncoding},
 * {@code prefixEncoding} and nested encodings — offered from 3.2, shown wherever the file has them.
 */
class EncodingEditorTest extends ApplicationTest {

    private final List<String> asked = new ArrayList<>();
    private boolean answer = true;
    private StackPane holder;
    private OasDocument document;
    private MediaType media;

    @Override
    public void start(Stage stage) {
        holder = new StackPane();
        stage.setScene(new Scene(holder, 1400, 1000));
        stage.show();
    }

    @Test
    void in30AnEncodingIsAddedForASchemaPropertyAndEdited() {
        show(OasVersion.V3_0);
        TitledPane section = lookup("." + EncodingEditor.SECTION_CLASS).queryAs(TitledPane.class);
        assertFalse(section.isExpanded(), "nothing to show yet");
        assertTrue(lookup("." + EncodingEditor.ADD_ITEM_CLASS).queryAll().isEmpty(), "3.2 only");
        assertTrue(lookup("." + EncodingEditor.ADD_PREFIX_CLASS).queryAll().isEmpty(), "3.2 only");

        ComboBox<String> newName = lookup("." + EncodingEditor.NEW_NAME_CLASS).queryComboBox();
        assertEquals(List.of("photo", "tags"), newName.getItems(), "the schema's properties are suggested");
        interact(() -> {
            newName.getEditor().setText("photo");
            lookup("." + EncodingEditor.ADD_CLASS).queryButton().fire();
        });
        Encoding photo = parts().getEncodings().get("photo");
        interact(() -> {
            lookup("." + EncodingEditor.CONTENT_TYPE_CLASS).queryAs(TextField.class).setText("image/png");
            lookup("." + EncodingEditor.STYLE_CLASS).queryComboBox().setValue("pipeDelimited");
        });
        ComboBox<String> explode = lookup("." + EncodingEditor.EXPLODE_CLASS).queryComboBox();
        assertEquals("Default (false)", explode.getValue(), "explode's default follows the style");
        interact(() -> {
            explode.setValue("true");
            lookup("." + EncodingEditor.ALLOW_RESERVED_CLASS).queryAs(CheckBox.class).setSelected(true);
        });

        assertEquals("image/png", photo.getContentType());
        assertEquals("pipeDelimited", photo.getStyle());
        assertEquals(Boolean.TRUE, photo.getExplode());
        assertTrue(photo.isAllowReserved());
        assertTrue(lookup("." + EncodingEditor.NESTED_CLASS).queryAll().isEmpty(), "nesting is 3.2 only");
    }

    @Test
    void anEncodingIsRenamedInPlace() {
        build(OasVersion.V3_1);
        parts().getEncodings().add("photo");
        parts().getEncodings().add("tags");
        rebuild();

        interact(() -> {
            TextField first = (TextField) lookup("." + EncodingEditor.NAME_CLASS).queryAll().iterator().next();
            first.setText("picture");
            first.fireEvent(new ActionEvent());
        });

        assertEquals(List.of("picture", "tags"), parts().getEncodings().names());
    }

    @Test
    void removingAPopulatedEncodingAsksAndAnEmptyOneDoesNot() {
        build(OasVersion.V3_0);
        parts().getEncodings().add("photo").setContentType("image/png");
        parts().getEncodings().add("tags");
        rebuild();
        answer = false;

        interact(() -> removeButtons().getFirst().fire());
        assertEquals(List.of("Remove the encoding of \"photo\"?"), asked);
        assertEquals(List.of("photo", "tags"), parts().getEncodings().names(), "declined");

        interact(() -> removeButtons().getLast().fire());
        assertEquals(1, asked.size(), "an empty encoding goes without asking");
        assertEquals(List.of("photo"), parts().getEncodings().names());
    }

    @Test
    void in32ItemAndPrefixEncodingsAreAddedAndAnEncodingNests() {
        show(OasVersion.V3_2);

        interact(() -> lookup("." + EncodingEditor.ADD_ITEM_CLASS).queryButton().fire());
        assertTrue(parts().findItemEncoding() != null);
        interact(() -> lookup("." + EncodingEditor.CONTENT_TYPE_CLASS).queryAs(TextField.class).setText("text/plain"));
        assertEquals("text/plain", parts().findItemEncoding().getContentType());

        // the item encoding's own (nested) section has the same buttons; the media type's come last
        interact(() -> last(EncodingEditor.ADD_PREFIX_CLASS).fire());
        interact(() -> last(EncodingEditor.ADD_PREFIX_CLASS).fire());
        assertEquals(2, parts().getPrefixEncodings().all().size());
        assertEquals(2, lookup("." + EncodingEditor.PREFIX_CLASS).queryAll().size());

        TitledPane nested = lookup("." + EncodingEditor.NESTED_CLASS).queryAllAs(TitledPane.class).iterator().next();
        interact(() -> nested.setExpanded(true));
        interact(() -> ((javafx.scene.control.Button) nested.lookup("." + EncodingEditor.ADD_ITEM_CLASS)).fire());
        assertTrue(parts().findItemEncoding().getEncodingParts().findItemEncoding() != null,
                "the item encoding got an item encoding of its own");
    }

    /** The form never hides what is in the file: a 3.1 document's item and prefix encodings are shown. */
    @Test
    void in31ItemAndPrefixEncodingsInTheFileAreShown() {
        build(OasVersion.V3_1);
        parts().getItemEncoding().setContentType("application/json");
        parts().getPrefixEncodings().add();
        rebuild();

        assertTrue(lookup("." + EncodingEditor.SECTION_CLASS).queryAs(TitledPane.class).isExpanded());
        assertEquals(1, lookup("." + EncodingEditor.ITEM_CLASS).queryAll().size());
        assertEquals(1, lookup("." + EncodingEditor.PREFIX_CLASS).queryAll().size());
    }

    @Test
    void showingTheEditorAddsNothing() {
        build(OasVersion.V3_2);
        parts().getEncodings().add("photo").setStyle("form");
        var before = document.getRoot().deepCopy();
        rebuild();
        interact(() -> lookup(".titled-pane").queryAllAs(TitledPane.class).forEach(p -> p.setExpanded(true)));

        assertEquals(before, document.getRoot());
        assertNull(parts().findItemEncoding());
    }

    private void show(OasVersion version) {
        build(version);
        rebuild();
    }

    private void build(OasVersion version) {
        document = OasDocument.newDocument(DocumentFormat.YAML, version);
        media = document.getComponents().getResponses().addResponse("Ok").getContent().add("multipart/form-data");
        media.getSchema().changeTypeTo("object");
        media.getSchema().addProperty("photo");
        media.getSchema().addProperty("tags");
    }

    private EncodingParts parts() {
        return media.getEncodingParts();
    }

    private void rebuild() {
        Node pane = ResponsePane.build(document, "Ok", List::of, (question, details) -> {
            asked.add(question);
            return answer;
        }, name -> { });
        interact(() -> holder.getChildren().setAll(pane));
    }

    private javafx.scene.control.Button last(String styleClass) {
        List<javafx.scene.control.Button> buttons = lookup("." + styleClass)
                .queryAllAs(javafx.scene.control.Button.class).stream().toList();
        return buttons.getLast();
    }

    private List<javafx.scene.control.Button> removeButtons() {
        return lookup("." + EncodingEditor.ROW_CLASS).queryAll().stream()
                .map(row -> row.lookupAll(".button").stream()
                        .map(javafx.scene.control.Button.class::cast)
                        .filter(b -> "Remove".equals(b.getText())).findFirst().orElseThrow())
                .toList();
    }
}
