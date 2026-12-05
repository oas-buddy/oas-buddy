package no.maddin.oasbuddy.desktop;

import javafx.scene.Node;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TreeView;
import javafx.scene.input.MouseButton;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.testfx.framework.junit5.ApplicationTest;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The outline beside the editor can be made wider or narrower by dragging the divider (#123), and
 * resizing the window only changes the editor.
 */
class MainAppLayoutTest extends ApplicationTest {

    /** Room for the divider's own width and rounding to whole pixels. */
    private static final double TOLERANCE = 8;

    private Stage stage;

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        new MainApp().start(stage);
        // xvfb-run's screen is 640x480, so the centred 1100x750 window starts partly off-screen,
        // divider included, where the mouse cannot reach it.
        stage.setX(0);
        stage.setY(0);
    }

    @Test
    void aNewWindowStartsWithTheDefaultOutlineWidth() {
        assertEquals(MainApp.OUTLINE_WIDTH, outline().getWidth(), TOLERANCE);
    }

    @Test
    void draggingTheDividerWidensTheOutline() {
        double before = outline().getWidth();

        drag(divider(), 150);

        assertEquals(before + 150, outline().getWidth(), TOLERANCE);
    }

    @Test
    void resizingTheWindowResizesOnlyTheEditor() {
        double outlineBefore = outline().getWidth();
        double windowBefore = stage.getWidth();

        interact(() -> stage.setWidth(windowBefore + 300));

        assertAll(
                () -> assertEquals(outlineBefore, outline().getWidth(), TOLERANCE),
                () -> assertTrue(split().getWidth() > windowBefore + 250, "the window did not grow"));
    }

    @Test
    void theDividerCannotHideTheOutline() {
        drag(divider(), -1000);

        assertEquals(MainApp.OUTLINE_MIN_WIDTH, outline().getWidth(), TOLERANCE);
    }

    private void drag(Node handle, double dx) {
        drag(handle, MouseButton.PRIMARY).moveBy(dx / 2, 0).moveBy(dx / 2, 0).release(MouseButton.PRIMARY);
    }

    private SplitPane split() {
        return lookup("#outline-split").queryAs(SplitPane.class);
    }

    private Node divider() {
        return lookup("#outline-split > .split-pane-divider").query();
    }

    private TreeView<?> outline() {
        return lookup(".tree-view").queryAs(TreeView.class);
    }
}
