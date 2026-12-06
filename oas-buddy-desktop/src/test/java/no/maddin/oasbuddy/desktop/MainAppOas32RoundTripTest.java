package no.maddin.oasbuddy.desktop;

import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.stage.Stage;
import no.maddin.oasbuddy.core.document.DocumentFormat;
import no.maddin.oasbuddy.core.document.DocumentReader;
import no.maddin.oasbuddy.core.document.DocumentWriter;
import no.maddin.oasbuddy.core.document.FormatOptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testfx.framework.junit5.ApplicationTest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A 3.2 document using what the editor has no form for yet (#130–#133) opens, shows every editor,
 * and saves back unchanged — the promise the README makes about those features.
 */
class MainAppOas32RoundTripTest extends ApplicationTest {

    /** Core's fixture, read from the source tree: it holds every 3.2 feature, the unsupported ones included. */
    private static final Path FIXTURE = Path.of("../oas-buddy-core/src/test/resources/fixtures/everything-3.2.yaml");

    @TempDir
    Path dir;

    private MainApp app;

    @Override
    public void start(Stage stage) {
        app = new MainApp();
        app.start(stage);
        // never the developer's own stored preferences
        app.setFormatPreferences(FormatOptions.DEFAULTS);
    }

    @Test
    void showingEveryEditorAndSavingChangesNothing() throws IOException {
        String original = Files.readString(FIXTURE);
        // what the writer makes of the untouched document: any difference after saving is a change
        // the editor made, not a formatting choice
        String expected = DocumentWriter.write(DocumentReader.read(original, DocumentFormat.YAML));
        Path file = dir.resolve("api.yaml");
        Files.writeString(file, original);

        interact(() -> app.open(file));
        List<TreeItem<?>> nodes = everyNode();
        for (TreeItem<?> node : nodes) {
            interact(() -> outline().getSelectionModel().select(cast(node)));
        }
        interact(() -> fileItem("Save").fire());

        assertTrue(nodes.size() > 20, () -> "the outline was expected to reach every section, got " + nodes.size());
        assertEquals(expected, Files.readString(file));
    }

    @SuppressWarnings("unchecked")
    private static <T> TreeItem<T> cast(TreeItem<?> item) {
        return (TreeItem<T>) item;
    }

    private TreeView<?> outline() {
        return lookup(".tree-view").queryAs(TreeView.class);
    }

    private List<TreeItem<?>> everyNode() {
        List<TreeItem<?>> nodes = new ArrayList<>();
        collect(outline().getRoot(), nodes);
        return nodes;
    }

    private static void collect(TreeItem<?> item, List<TreeItem<?>> nodes) {
        nodes.add(item);
        item.getChildren().forEach(child -> collect(child, nodes));
    }

    private MenuItem fileItem(String text) {
        MenuBar menuBar = lookup(".menu-bar").queryAs(MenuBar.class);
        Menu fileMenu = menuBar.getMenus().stream()
                .filter(menu -> "File".equals(menu.getText()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no File menu"));
        return fileMenu.getItems().stream()
                .filter(item -> text.equals(item.getText()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no " + text + " item"));
    }
}
