package no.maddin.oasbuddy.desktop.pane;

import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import no.maddin.oasbuddy.core.document.DocumentFormat;
import no.maddin.oasbuddy.core.document.OasDocument;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.model.HttpMethod;
import no.maddin.oasbuddy.core.model.OperationMethod;
import no.maddin.oasbuddy.core.model.PathItem;
import org.junit.jupiter.api.Test;
import org.testfx.framework.junit5.ApplicationTest;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** OAS 3.2's {@code QUERY} method and custom methods ({@code additionalOperations}) on a path. */
class PathItemPaneOas32Test extends ApplicationTest {

    private final List<OperationMethod> removals = new ArrayList<>();
    private StackPane holder;
    private OasDocument document;
    private PathItem pets;

    @Override
    public void start(Stage stage) {
        holder = new StackPane();
        stage.setScene(new Scene(holder, 1200, 900));
        stage.show();
    }

    @Test
    void queryAndCustomMethodsAreOfferedFrom32() {
        show(OasVersion.V3_1);
        assertFalse(methodButtons().contains("+ QUERY"), methodButtons()::toString);
        assertTrue(lookup("." + PathItemPane.NEW_CUSTOM_METHOD_CLASS).queryAll().isEmpty());

        show(OasVersion.V3_2);
        assertTrue(methodButtons().contains("+ QUERY"), methodButtons()::toString);
        interact(() -> button("+ QUERY").fire());
        assertTrue(pets.getOperations().containsKey(HttpMethod.QUERY));
    }

    @Test
    void aCustomMethodIsAddedListedAndRemovedLikeAnyOperation() {
        show(OasVersion.V3_2);

        interact(() -> {
            lookup("." + PathItemPane.NEW_CUSTOM_METHOD_CLASS).queryAs(TextField.class).setText("COPY");
            lookup("." + PathItemPane.ADD_CUSTOM_METHOD_CLASS).queryButton().fire();
        });
        assertEquals(List.of("COPY"), pets.getAdditionalOperations().names());

        rebuild();
        assertEquals(List.of("GET", "COPY"), GridPanes.entries(operations()));
        interact(() -> GridPanes.buttonInRowOf(operations(), "COPY").fire());
        assertEquals(List.of(OperationMethod.additional("COPY")), removals);
    }

    @Test
    void aStandardNameIsRefusedWithAReason() {
        show(OasVersion.V3_2);

        interact(() -> {
            TextField name = lookup("." + PathItemPane.NEW_CUSTOM_METHOD_CLASS).queryAs(TextField.class);
            name.setText("post");
            name.fireEvent(new ActionEvent());
        });

        assertTrue(pets.getAdditionalOperations().names().isEmpty());
        assertEquals("post is a standard method; add it with its own button.",
                lookup("." + PathItemPane.CUSTOM_METHOD_ERROR_CLASS).queryAs(Label.class).getText());
    }

    @Test
    void aCustomMethodIsRenamedInPlace() {
        document = OasDocument.newDocument(DocumentFormat.YAML, OasVersion.V3_2);
        pets = document.getPaths().addPath("/pets");
        pets.getAdditionalOperations().add("COPY");
        pets.getAdditionalOperations().add("LINK");
        rebuild();

        interact(() -> {
            TextField copy = (TextField) lookup("." + PathItemPane.CUSTOM_METHOD_CLASS).queryAll().iterator().next();
            copy.setText("MOVE");
            copy.fireEvent(new ActionEvent());
        });

        assertEquals(List.of("MOVE", "LINK"), pets.getAdditionalOperations().names());
    }

    /** The form never hides what is in the file: a 3.1 document's custom methods are shown and editable. */
    @Test
    void customMethodsIn31AreShown() {
        document = OasDocument.newDocument(DocumentFormat.YAML, OasVersion.V3_1);
        pets = document.getPaths().addPath("/pets");
        pets.getAdditionalOperations().add("COPY");
        rebuild();

        assertEquals(List.of("COPY"), GridPanes.entries(operations()));
        assertEquals(1, lookup("." + PathItemPane.CUSTOM_METHOD_CLASS).queryAll().size());
        assertFalse(methodButtons().contains("+ QUERY"));
    }

    private void show(OasVersion version) {
        document = OasDocument.newDocument(DocumentFormat.YAML, version);
        pets = document.getPaths().addPath("/pets");
        pets.addOperation(HttpMethod.GET);
        rebuild();
    }

    private void rebuild() {
        Node pane = PathItemPane.build(document, "/pets", this::rebuildLater, (from, to) -> true,
                (question, details) -> true, () -> { }, removals::add);
        interact(() -> holder.getChildren().setAll(pane));
    }

    /** What the outline refresh would do: build the pane again (already on the FX thread). */
    private void rebuildLater() {
        Node pane = PathItemPane.build(document, "/pets", this::rebuildLater, (from, to) -> true,
                (question, details) -> true, () -> { }, removals::add);
        holder.getChildren().setAll(pane);
    }

    private GridPane operations() {
        return lookup("#path-operations").queryAs(GridPane.class);
    }

    private List<String> methodButtons() {
        return lookup(".button").queryAllAs(Button.class).stream().map(Button::getText)
                .filter(text -> text.startsWith("+ ")).toList();
    }

    private Button button(String text) {
        return lookup(".button").queryAllAs(Button.class).stream()
                .filter(b -> text.equals(b.getText())).findFirst()
                .orElseThrow(() -> new AssertionError("no button " + text));
    }
}
