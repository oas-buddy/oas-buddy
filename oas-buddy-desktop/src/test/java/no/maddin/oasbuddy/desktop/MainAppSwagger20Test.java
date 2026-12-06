package no.maddin.oasbuddy.desktop;

import javafx.stage.Stage;
import no.maddin.oasbuddy.core.document.OasDocument;
import no.maddin.oasbuddy.core.document.OasVersion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testfx.framework.junit5.ApplicationTest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * OAS Buddy 3 does not open Swagger 2.0. Opening such a file says so — and how to convert it with
 * OAS Buddy 2.x — and leaves whatever document was open as it was.
 */
class MainAppSwagger20Test extends ApplicationTest {

    private static final String SWAGGER = """
            swagger: '2.0'
            info:
              title: Legacy pets
              version: 1.0.0
            paths: {}
            """;

    @TempDir
    Path tempDir;

    private MainApp app;
    private Stage stage;
    private final List<String> errors = new ArrayList<>();

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        app = new MainApp();
        app.start(stage);
        app.setErrorDisplay((header, message) -> errors.add(header + ": " + message));
    }

    @Test
    void openingASwagger20FileSaysItIsNotSupportedAndKeepsTheOpenDocument() throws IOException {
        OasDocument before = app.getDocument();
        String title = stage.getTitle();
        Path file = tempDir.resolve("legacy.yaml");
        Files.writeString(file, SWAGGER);

        interact(() -> app.open(file));

        assertEquals(List.of("Could not open file: " + OasVersion.SWAGGER_20_NOT_SUPPORTED), errors);
        assertSame(before, app.getDocument());
        assertEquals(title, stage.getTitle());
        assertEquals(SWAGGER, Files.readString(file), "the file is untouched");
    }
}
