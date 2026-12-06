package no.maddin.oasbuddy.desktop.pane;

import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import no.maddin.oasbuddy.core.document.DocumentFormat;
import no.maddin.oasbuddy.core.document.DocumentReader;
import no.maddin.oasbuddy.core.document.OasDocument;
import org.junit.jupiter.api.Test;
import org.testfx.framework.junit5.ApplicationTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * OAS 3.2: a requirement naming its scheme by URI is shown as written, and its scopes are offered
 * from the scheme the URI points at and written back under the same key.
 */
class SecurityRequirementUriTest extends ApplicationTest {

    private static final String KEY = "#/components/securitySchemes/OAuth";

    private OasDocument document;
    private StackPane holder;

    @Override
    public void start(Stage stage) {
        document = DocumentReader.read("""
                openapi: 3.2.0
                info:
                  title: t
                  version: '1'
                security:
                  - '#/components/securitySchemes/OAuth':
                      - read:pets
                paths: {}
                components:
                  securitySchemes:
                    OAuth:
                      type: oauth2
                      flows:
                        clientCredentials:
                          tokenUrl: https://example.com/token
                          scopes:
                            read:pets: read
                            write:pets: write
                """, DocumentFormat.YAML);
        holder = new StackPane();
        stage.setScene(new Scene(holder, 1000, 700));
        stage.show();
        rebuild();
    }

    private void rebuild() {
        holder.getChildren().setAll(SecurityPane.build(document, this::rebuild));
    }

    @Test
    void theKeyIsShownAsWrittenAndItsSchemesScopesAreEditable() {
        assertEquals(KEY, lookup("#security-requirement-0-scheme").queryAs(Label.class).getText());
        List<CheckBox> scopes = lookup("#security-requirement-0-scopes .check-box").queryAllAs(CheckBox.class)
                .stream().toList();
        assertEquals(List.of("read:pets", "write:pets"), scopes.stream().map(CheckBox::getText).toList());
        assertTrue(scopes.getFirst().isSelected());

        interact(() -> scopes.getLast().setSelected(true));

        assertEquals(List.of("read:pets", "write:pets"),
                document.getSecurity().requirements().getFirst().getScopes(KEY));
        assertEquals(List.of(KEY), document.getSecurity().requirements().getFirst().schemeNames(),
                "written under the key as it was, not respelled as a name");
    }
}
