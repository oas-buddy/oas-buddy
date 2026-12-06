package no.maddin.oasbuddy.desktop.pane;

import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.model.Content;
import no.maddin.oasbuddy.core.model.MediaType;
import no.maddin.oasbuddy.core.model.Schema;
import no.maddin.oasbuddy.core.model.SchemaValues;
import atlantafx.base.theme.Styles;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Supplier;

/**
 * A request body's or response's {@code content}: one section per media type, each with its
 * schema, a single {@code example}, named {@code examples} and its encodings ({@link EncodingEditor}),
 * and a way to add further media types. Replaces the fixed "Schema (application/json)" row the editor had before.
 *
 * <p>Nothing here carries an id: a media type and an example name are user data, and several of
 * these editors can be on screen at once (one per response). Controls carry style classes instead,
 * and tests find a section by its media-type field's text.
 */
final class ContentEditor {

    /** What the add picker suggests; any other media type can be typed. */
    static final List<String> COMMON_MEDIA_TYPES = List.of(
            "application/json", "application/xml", "application/x-www-form-urlencoded",
            "multipart/form-data", "text/plain", "application/octet-stream", "*/*");

    static final String SCHEMA_CLASS = "media-type-schema";
    static final String ITEM_SCHEMA_CLASS = "media-type-item-schema";
    static final String SOURCE_CLASS = "media-type-source";

    private ContentEditor() {
    }

    /**
     * @param confirmation asked before an inline named example is replaced by a reference
     */
    static VBox build(Content content, Supplier<List<String>> schemaNames, ComponentCatalog catalog,
                      RemovalConfirmation confirmation) {
        VBox box = new VBox(8);
        box.getStyleClass().add("content-editor");
        fill(content, schemaNames, catalog, confirmation, box);
        return box;
    }

    private static void fill(Content content, Supplier<List<String>> schemaNames, ComponentCatalog catalog,
                             RemovalConfirmation confirmation, VBox box) {
        box.getChildren().clear();
        Runnable refresh = () -> fill(content, schemaNames, catalog, confirmation, box);

        for (String mediaType : content.mediaTypes()) {
            box.getChildren().add(section(content, mediaType, schemaNames, catalog, confirmation, refresh));
        }
        if (content.mediaTypes().isEmpty()) {
            Label empty = new Label("No content.");
            empty.getStyleClass().add(Styles.TEXT_MUTED);
            box.getChildren().add(empty);
        }

        ComboBox<String> newMediaType = new ComboBox<>();
        newMediaType.getStyleClass().add("new-media-type");
        newMediaType.setEditable(true);
        newMediaType.setPromptText("media type");
        newMediaType.getItems().addAll(COMMON_MEDIA_TYPES.stream()
                .filter(type -> !content.mediaTypes().contains(type)).toList());
        Button addButton = new Button("Add media type");
        addButton.getStyleClass().addAll(Styles.SMALL, "add-media-type");
        addButton.setOnAction(e -> {
            // an editable combo's typed text reaches its value only on commit; read the editor directly
            String typed = newMediaType.getEditor().getText();
            if (typed != null && !typed.isBlank() && !content.mediaTypes().contains(typed.strip())) {
                content.add(typed.strip());
                refresh.run();
            }
        });
        HBox addRow = new HBox(8, newMediaType, addButton);
        addRow.setAlignment(Pos.CENTER_LEFT);
        box.getChildren().add(addRow);
    }

    private static Node section(Content content, String mediaType, Supplier<List<String>> schemaNames,
                                ComponentCatalog catalog, RemovalConfirmation confirmation, Runnable refresh) {
        MediaType media = content.get(mediaType);

        TextField nameField = FormFields.renameField(mediaType, candidate -> {
            if (content.mediaTypes().contains(candidate)) {
                return "\"" + candidate + "\" is already listed.";
            }
            content.rename(mediaType, candidate);
            refresh.run();
            return null;
        });
        nameField.getStyleClass().add("media-type-name");

        Button removeButton = new Button("Remove");
        removeButton.getStyleClass().addAll(Styles.DANGER, Styles.BUTTON_OUTLINED, Styles.SMALL);
        removeButton.setOnAction(e -> {
            content.remove(mediaType);
            refresh.run();
        });
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(8, nameField, spacer, removeButton);
        header.setAlignment(Pos.CENTER_LEFT);
        if (media == null) {
            return notEditableSection(header);
        }

        VBox section = new VBox(8, header);
        if (FormFields.offers(catalog.version(), OasVersion.V3_2, media.isReference())) {
            section.getChildren().add(sourceRow(content, mediaType, media, catalog, confirmation, refresh));
        }
        if (!media.isReference()) {
            section.getChildren().add(form(media, schemaNames, catalog, confirmation, refresh));
        }
        section.getStyleClass().addAll("media-type", Styles.BORDERED);
        section.setStyle("-fx-padding: 8;");
        return section;
    }

    /**
     * The fields of an inline media type: description (3.2), schema, item schema (3.2), example and
     * named examples. Shared with the component editor {@link MediaTypePane}.
     *
     * @param refresh rebuilds whatever holds the form, after a change to its named examples
     */
    static GridPane form(MediaType media, Supplier<List<String>> schemaNames, ComponentCatalog catalog,
                         RemovalConfirmation confirmation, Runnable refresh) {
        GridPane grid = FormFields.grid();
        int row = 0;
        if (FormFields.offers(catalog.version(), OasVersion.V3_2, media.getDescription() != null)) {
            grid.addRow(row++, new Label(FormFields.DESCRIPTION), FormFields.boundTextField(media.getDescription(),
                    "what this representation is", "media-type-description", media::setDescription));
        }
        grid.addRow(row++, new Label("Schema"), schemaPicker(SCHEMA_CLASS, schemaNames, media.findSchema(),
                media::getSchema, media::removeSchema));
        if (FormFields.offers(catalog.version(), OasVersion.V3_2, media.findItemSchema() != null)) {
            grid.addRow(row++, new Label("Item schema"), schemaPicker(ITEM_SCHEMA_CLASS, schemaNames,
                    media.findItemSchema(), media::getItemSchema, media::removeItemSchema));
        }
        grid.addRow(row++, new Label("Example"), exampleField(media));
        grid.addRow(row++, new Label("Examples"),
                ExamplesEditor.build(media.getExamples(), () -> typeOf(media), catalog, confirmation, refresh));
        grid.add(EncodingEditor.section(media.getEncodingParts(), () -> propertyNames(media), catalog, confirmation),
                0, row, 2, 1);
        return grid;
    }

    /**
     * Inline or {@code → Name} of {@code components.mediaTypes} (OAS 3.2), switched in place. A
     * reference this editor cannot follow (external, or to another section) is shown as its raw
     * {@code $ref}, read-only.
     */
    private static Node sourceRow(Content content, String mediaType, MediaType media, ComponentCatalog catalog,
                                  RemovalConfirmation confirmation, Runnable refresh) {
        Label label = new Label("Defined");
        if (media.isReference() && media.getReferencedMediaTypeName() == null) {
            Label raw = new Label("$ref: " + media.getRef());
            raw.getStyleClass().add(SOURCE_CLASS);
            return new HBox(8, label, raw);
        }
        SourceChoice current = media.isReference()
                ? new SourceChoice(media.getReferencedMediaTypeName())
                : SourceChoice.INLINE;
        ComboBox<SourceChoice> picker = SourceChoice.picker(SOURCE_CLASS, current, catalog.mediaTypeNames(),
                was -> content.defineInline(mediaType, catalog.mediaType(was)),
                to -> {
                    if (!media.isReference() && !media.isEmpty() && !confirmation.confirm(
                            "Replace the inline " + mediaType + " media type with a reference to \"" + to + "\"?",
                            "Its schema and examples are defined only here, and will be discarded.")) {
                        return false;
                    }
                    content.referTo(mediaType, to);
                    return true;
                }, refresh);
        HBox row = new HBox(8, label, picker);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /** A media type whose value is not an object: named and removable, otherwise left as loaded. */
    private static Node notEditableSection(HBox header) {
        Label note = new Label("Not a media type object; left exactly as it was loaded.");
        note.getStyleClass().addAll(Styles.TEXT_MUTED, Styles.WARNING);
        VBox section = new VBox(8, header, note);
        section.getStyleClass().addAll("media-type", Styles.BORDERED);
        section.setStyle("-fx-padding: 8;");
        return section;
    }

    /**
     * The same one-choice picker a schema property has: a JSON type or {@code → Name}. Used for the
     * media type's {@code schema} and its 3.2 {@code itemSchema} (the schema each item of a stream
     * such as {@code application/jsonl} follows). Starts from what is there without creating it, so a
     * media type without one shows an empty picker rather than growing one; choosing nothing removes it.
     */
    private static ComboBox<TypeChoice> schemaPicker(String styleClass, Supplier<List<String>> schemaNames,
                                                     Schema existing, Supplier<Schema> create, Runnable remove) {
        ComboBox<TypeChoice> picker = new ComboBox<>();
        picker.getStyleClass().add(styleClass);
        picker.getItems().addAll(TypeChoice.choices(SchemaPane.TYPES, schemaNames.get()));
        picker.setValue(existing == null ? null : TypeChoice.of(existing));
        picker.valueProperty().addListener((obs, was, now) -> {
            if (now == null) {
                remove.run();
            } else {
                now.applyTo(create.get());
            }
        });
        return picker;
    }

    private static TextField exampleField(MediaType media) {
        TextField field = new TextField(SchemaValues.display(media.getExample()));
        field.getStyleClass().add("media-type-example");
        field.setPromptText("typed as the schema's type");
        field.textProperty().addListener((obs, oldVal, newVal) ->
                media.setExample(SchemaValues.parse(newVal, typeOf(media))));
        return field;
    }

    /** The schema's own properties, suggested as encoding keys; none when it is a reference or has none. */
    private static List<String> propertyNames(MediaType media) {
        Schema schema = media.findSchema();
        return schema == null ? List.of() : schema.propertyNames();
    }

    /** The type example values are read as: the schema's, or the item schema's when there is no schema. */
    static String typeOf(MediaType media) {
        Schema schema = media.findSchema();
        if (schema == null) {
            schema = media.findItemSchema();
        }
        return schema == null ? null : schema.getType();
    }
}
