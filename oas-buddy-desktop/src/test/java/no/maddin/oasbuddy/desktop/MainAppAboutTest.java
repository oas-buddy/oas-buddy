package no.maddin.oasbuddy.desktop;

import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.testfx.framework.junit5.ApplicationTest;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The Help menu's wiring. Actually showing the dialog is not exercised here — it is modal, and
 * TestFX cannot dismiss it — so the menu item is checked against an injected action, the same way
 * {@link MainAppRemovalTest} injects its confirmation. The dialog's own contents are covered by
 * {@code AboutDialogTest}.
 */
class MainAppAboutTest extends ApplicationTest {

    private MainApp app;

    @Override
    public void start(Stage stage) {
        app = new MainApp();
        app.start(stage);
    }

    @Test
    void theHelpMenuOffersAboutAndItOpensTheDialog() {
        List<String> opened = new ArrayList<>();
        app.setAboutAction(() -> opened.add("about"));

        MenuItem about = menuItem("Help", "About OAS Buddy");
        interact(about::fire);

        assertEquals(List.of("about"), opened);
    }

    /**
     * The test classpath is filtered from the reactor's {@code -SNAPSHOT} version, which was never
     * tagged, so the menu opens the list of all releases.
     */
    @Test
    void theHelpMenuOffersTheReleaseNotes() {
        List<String> opened = new ArrayList<>();
        app.setLinkOpener(opened::add);

        MenuItem releaseNotes = menuItem("Help", "Release Notes");
        interact(releaseNotes::fire);

        assertEquals(List.of(AppInfo.load().releaseNotesUrl()), opened);
        assertEquals("https://github.com/oas-buddy/oas-buddy/releases", opened.getFirst());
    }

    /**
     * Never let a test reach the real link opener: HostServices exists even for an application
     * JavaFX did not launch, and it opens the url in the developer's running browser.
     */
    @Test
    void aLinkIsHandedToTheLinkOpener() {
        List<String> opened = new ArrayList<>();
        app.setLinkOpener(opened::add);

        interact(() -> app.browse("https://example.com/readme"));

        assertEquals(List.of("https://example.com/readme"), opened);
    }

    @Test
    void openingALinkIsANoOpWhenTheDesktopCannotOpenIt() {
        app.setLinkOpener(url -> {
            throw new IllegalStateException("no handler for " + url);
        });

        assertDoesNotThrow(() -> interact(() -> app.browse("https://example.com/readme")));
    }

    private MenuItem menuItem(String menuName, String itemName) {
        MenuBar menuBar = lookup(".menu-bar").queryAs(MenuBar.class);
        Menu menu = menuBar.getMenus().stream()
                .filter(candidate -> menuName.equals(candidate.getText()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no " + menuName + " menu"));
        return menu.getItems().stream()
                .filter(item -> itemName.equals(item.getText()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no " + itemName + " item in " + menuName));
    }
}
