package no.maddin.oasbuddy.desktop.pane;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import no.maddin.oasbuddy.core.document.OasDocument;
import no.maddin.oasbuddy.core.model.MediaType;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * One media type under {@code components.mediaTypes} (OAS 3.2): the same form an inline media type
 * has in a request body or response. One that is itself a {@code $ref} is shown as such, not edited.
 */
public final class MediaTypePane {

    private MediaTypePane() {
    }

    /**
     * @param onRemove asked to remove this media type; the pane only reports the request
     */
    public static Node build(OasDocument document, String name, Supplier<List<String>> schemaNames,
                             RemovalConfirmation confirmation, Consumer<String> onRemove) {
        return ComponentItemPane.build(ComponentKinds.MEDIA_TYPES, document, name, onRemove, media -> {
            if (media.isReference()) {
                return List.of(new Label("$ref: " + media.getRef()));
            }
            VBox holder = new VBox();
            fill(holder, media, schemaNames, ComponentCatalog.of(document), confirmation);
            return List.of(holder);
        });
    }

    private static void fill(VBox holder, MediaType media, Supplier<List<String>> schemaNames,
                             ComponentCatalog catalog, RemovalConfirmation confirmation) {
        holder.getChildren().setAll(ContentEditor.form(media, schemaNames, catalog, confirmation,
                () -> fill(holder, media, schemaNames, catalog, confirmation)));
    }
}
