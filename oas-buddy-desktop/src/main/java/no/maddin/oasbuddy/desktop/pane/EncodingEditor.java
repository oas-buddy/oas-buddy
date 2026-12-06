package no.maddin.oasbuddy.desktop.pane;

import atlantafx.base.theme.Styles;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.model.Encoding;
import no.maddin.oasbuddy.core.model.EncodingParts;
import no.maddin.oasbuddy.core.model.Encodings;
import no.maddin.oasbuddy.core.model.ParameterStyles;
import no.maddin.oasbuddy.core.model.PrefixEncodings;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * A media type's encodings, in a collapsed "Encoding" section that opens when the file has any:
 * {@code encoding} (property name → Encoding Object) in every version, and from OAS 3.2 — or
 * wherever the file already has them — {@code itemEncoding} and {@code prefixEncoding}. An Encoding
 * Object's form is the same everywhere: content type, style / explode / allow reserved (a query
 * parameter's rules, {@link ParameterStyles}; they apply to form bodies), its headers, and from 3.2
 * a nested section of its own.
 *
 * <p>Nothing carries an id: property names are user data, and several media types (each with its
 * encodings) are on screen at once. Controls carry style classes.
 */
final class EncodingEditor {

    static final String SECTION_CLASS = "encoding-section";
    static final String ROW_CLASS = "encoding-row";
    static final String NAME_CLASS = "encoding-name";
    static final String NEW_NAME_CLASS = "new-encoding-name";
    static final String ADD_CLASS = "add-encoding";
    static final String CONTENT_TYPE_CLASS = "encoding-content-type";
    static final String STYLE_CLASS = "encoding-style";
    static final String EXPLODE_CLASS = "encoding-explode";
    static final String ALLOW_RESERVED_CLASS = "encoding-allow-reserved";
    static final String ITEM_CLASS = "item-encoding";
    static final String ADD_ITEM_CLASS = "add-item-encoding";
    static final String PREFIX_CLASS = "prefix-encoding";
    static final String ADD_PREFIX_CLASS = "add-prefix-encoding";
    static final String NESTED_CLASS = "nested-encoding";

    private static final String REMOVE = "Remove";
    private static final String FORM = "form";

    private final ComponentCatalog catalog;
    private final RemovalConfirmation confirmation;

    private EncodingEditor(ComponentCatalog catalog, RemovalConfirmation confirmation) {
        this.catalog = catalog;
        this.confirmation = confirmation;
    }

    /**
     * @param propertyNames suggested when adding an encoding: the properties of the media type's
     *                      schema, as far as it has any
     */
    static TitledPane section(EncodingParts parts, Supplier<List<String>> propertyNames, ComponentCatalog catalog,
                              RemovalConfirmation confirmation) {
        return new EncodingEditor(catalog, confirmation).sectionFor(parts, propertyNames, "Encoding", SECTION_CLASS);
    }

    private TitledPane sectionFor(EncodingParts parts, Supplier<List<String>> propertyNames, String title,
                                  String styleClass) {
        VBox box = new VBox(8);
        fill(box, parts, propertyNames);
        TitledPane section = new TitledPane(title, box);
        section.getStyleClass().add(styleClass);
        section.setExpanded(parts.hasAny());
        return section;
    }

    private void fill(VBox box, EncodingParts parts, Supplier<List<String>> propertyNames) {
        Runnable refresh = () -> fill(box, parts, propertyNames);
        box.getChildren().setAll(encodings(parts.getEncodings(), propertyNames, refresh));
        OasVersion version = catalog.version();
        Encoding item = parts.findItemEncoding();
        if (FormFields.offers(version, OasVersion.V3_2, item != null)) {
            box.getChildren().add(itemEncoding(parts, item, refresh));
        }
        PrefixEncodings prefix = parts.getPrefixEncodings();
        if (FormFields.offers(version, OasVersion.V3_2, !prefix.all().isEmpty())) {
            box.getChildren().add(prefixEncodings(prefix, refresh));
        }
    }

    private List<Node> encodings(Encodings encodings, Supplier<List<String>> propertyNames, Runnable refresh) {
        List<Node> nodes = new ArrayList<>();
        for (String name : encodings.names()) {
            TextField nameField = FormFields.renameField(name, candidate -> {
                if (encodings.names().contains(candidate)) {
                    return "\"" + candidate + "\" already has an encoding.";
                }
                encodings.rename(name, candidate);
                refresh.run();
                return null;
            });
            nameField.getStyleClass().add(NAME_CLASS);
            Encoding encoding = encodings.get(name);
            Node body = encoding == null ? FormFields.notAnObject() : form(encoding);
            nodes.add(card(ROW_CLASS, nameField, "the encoding of \"" + name + "\"",
                    encoding != null && !encoding.isEmpty(), () -> encodings.remove(name), refresh, body));
        }

        ComboBox<String> newName = new ComboBox<>();
        newName.getStyleClass().add(NEW_NAME_CLASS);
        newName.setEditable(true);
        newName.setPromptText("property");
        newName.getItems().addAll(propertyNames.get().stream().filter(p -> !encodings.names().contains(p)).toList());
        Button add = new Button("Add encoding");
        add.getStyleClass().addAll(Styles.SMALL, ADD_CLASS);
        add.setOnAction(e -> {
            // an editable combo's typed text reaches its value only on commit; read the editor directly
            String typed = newName.getEditor().getText();
            if (typed != null && !typed.isBlank() && !encodings.names().contains(typed.strip())) {
                encodings.add(typed.strip());
                refresh.run();
            }
        });
        HBox addRow = new HBox(8, newName, add);
        addRow.setAlignment(Pos.CENTER_LEFT);
        nodes.add(addRow);
        return nodes;
    }

    private Node itemEncoding(EncodingParts parts, Encoding item, Runnable refresh) {
        if (item == null) {
            Button add = new Button("Add item encoding");
            add.getStyleClass().addAll(Styles.SMALL, ADD_ITEM_CLASS);
            add.setOnAction(e -> {
                parts.getItemEncoding();
                refresh.run();
            });
            return add;
        }
        return card(ITEM_CLASS, new Label("Item encoding"), "the item encoding", !item.isEmpty(),
                parts::removeItemEncoding, refresh, form(item));
    }

    private Node prefixEncodings(PrefixEncodings prefix, Runnable refresh) {
        VBox box = new VBox(8);
        List<Encoding> all = prefix.all();
        for (int i = 0; i < all.size(); i++) {
            Encoding encoding = all.get(i);
            box.getChildren().add(card(PREFIX_CLASS, new Label("Prefix encoding [" + i + "]"),
                    "prefix encoding [" + i + "]", !encoding.isEmpty(), () -> prefix.remove(encoding), refresh,
                    form(encoding)));
        }
        Button add = new Button("Add prefix encoding");
        add.getStyleClass().addAll(Styles.SMALL, ADD_PREFIX_CLASS);
        add.setOnAction(e -> {
            prefix.add();
            refresh.run();
        });
        box.getChildren().add(add);
        return box;
    }

    /**
     * A titled, bordered block with a Remove button. Removing an encoding asks first only when it
     * has something to lose — an empty one goes silently.
     */
    private Node card(String styleClass, Node title, String what, boolean populated, Runnable remove,
                      Runnable refresh, Node body) {
        Button removeButton = new Button(REMOVE);
        removeButton.getStyleClass().addAll(Styles.DANGER, Styles.BUTTON_OUTLINED, Styles.SMALL);
        removeButton.setOnAction(e -> {
            if (populated && !confirmation.confirm("Remove " + what + "?",
                    "Its content type, serialization and headers are defined only here.")) {
                return;
            }
            remove.run();
            refresh.run();
        });
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(8, title, spacer, removeButton);
        header.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(8, header, body);
        card.getStyleClass().addAll(styleClass, Styles.BORDERED);
        card.setStyle("-fx-padding: 8;");
        return card;
    }

    /** One Encoding Object's fields. */
    private Node form(Encoding encoding) {
        GridPane grid = FormFields.grid();
        int row = 0;
        grid.addRow(row++, new Label("Content type"), FormFields.boundTextField(encoding.getContentType(),
                "e.g. image/png, application/json", CONTENT_TYPE_CLASS, encoding::setContentType));
        ComboBox<String> explode = explodeBox(encoding);
        grid.addRow(row++, new Label("Style"), styleBox(encoding, explode));
        grid.addRow(row++, new Label("Explode"), explode);
        CheckBox reserved = new CheckBox();
        reserved.getStyleClass().add(ALLOW_RESERVED_CLASS);
        reserved.setSelected(encoding.isAllowReserved());
        reserved.selectedProperty().addListener((obs, was, now) -> encoding.setAllowReserved(now));
        grid.addRow(row++, new Label("Allow reserved"), reserved);
        grid.addRow(row++, new Label("Headers"), HeadersEditor.build(encoding.getHeaders(), catalog, confirmation));
        EncodingParts nested = encoding.getEncodingParts();
        if (FormFields.offers(catalog.version(), OasVersion.V3_2, nested.hasAny())) {
            grid.add(sectionFor(nested, List::of, "Nested encoding", NESTED_CLASS), 0, row, 2, 1);
        }
        return grid;
    }

    /** "Default (form)", then a query parameter's styles; a written style that is none of those is kept and marked. */
    private ComboBox<String> styleBox(Encoding encoding, ComboBox<String> explode) {
        String defaultChoice = "Default (" + FORM + ")";
        ComboBox<String> box = new ComboBox<>();
        box.getStyleClass().add(STYLE_CLASS);
        box.getItems().add(defaultChoice);
        box.getItems().addAll(ParameterStyles.validFor("query", catalog.version()));
        String written = encoding.getStyle();
        if (written != null && !box.getItems().contains(written)) {
            box.getItems().add(written);
        }
        box.setValue(written == null ? defaultChoice : written);
        box.valueProperty().addListener((obs, was, now) -> {
            encoding.setStyle(now == null || now.equals(defaultChoice) ? null : now);
            explode.getItems().set(0, explodeDefault(encoding));
            if (encoding.getExplode() == null) {
                explode.setValue(explode.getItems().getFirst());
            }
        });
        return box;
    }

    /** Tri-state: the first choice means the key is absent, and says what that means for the style. */
    private static ComboBox<String> explodeBox(Encoding encoding) {
        ComboBox<String> box = new ComboBox<>();
        box.getStyleClass().add(EXPLODE_CLASS);
        box.getItems().addAll(explodeDefault(encoding), "true", "false");
        Boolean written = encoding.getExplode();
        box.setValue(written == null ? box.getItems().getFirst() : written.toString());
        box.valueProperty().addListener((obs, was, now) -> {
            if (now != null && !now.startsWith("Default")) {
                encoding.setExplode(Boolean.valueOf(now));
            } else if (now != null) {
                encoding.setExplode(null);
            }
        });
        return box;
    }

    private static String explodeDefault(Encoding encoding) {
        String style = encoding.getStyle() == null ? FORM : encoding.getStyle();
        return "Default (" + ParameterStyles.defaultExplode(style) + ")";
    }
}
