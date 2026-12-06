package no.maddin.oasbuddy.desktop.pane;

import atlantafx.base.theme.Styles;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.model.ComponentReferences;
import no.maddin.oasbuddy.core.model.Discriminator;

import java.util.List;
import java.util.function.Consumer;

/**
 * The {@code discriminator} of a component schema, in a collapsed section that opens when the file
 * has one: the property name (the schema's properties are suggested), the mapping from a property
 * value to a schema, and from OAS 3.2 (or when the file has it) the default mapping.
 *
 * <p>A target field suggests a reference to each component schema and accepts any text: a schema
 * name and a URI are also valid targets. Validation reports a target that is not in the document.
 * Nothing carries an id, because mapped values are user data. Controls carry style classes.
 */
final class DiscriminatorSection {

    static final String SECTION_CLASS = "discriminator-section";
    static final String PROPERTY_CLASS = "discriminator-property";
    static final String MAPPING_ROW_CLASS = "discriminator-mapping";
    static final String VALUE_CLASS = "discriminator-value";
    static final String TARGET_CLASS = "discriminator-target";
    static final String NEW_VALUE_CLASS = "new-discriminator-value";
    static final String NEW_TARGET_CLASS = "new-discriminator-target";
    static final String ADD_CLASS = "add-discriminator-mapping";
    static final String DEFAULT_CLASS = "discriminator-default";

    private static final String SCHEMAS = "schemas";

    private final Discriminator discriminator;
    private final List<String> propertyNames;
    private final List<String> targets;
    private final OasVersion version;

    private DiscriminatorSection(Discriminator discriminator, List<String> propertyNames, List<String> schemaNames,
                                 OasVersion version) {
        this.discriminator = discriminator;
        this.propertyNames = propertyNames;
        this.targets = schemaNames.stream().map(name -> ComponentReferences.ref(SCHEMAS, name)).toList();
        this.version = version;
    }

    static TitledPane build(Discriminator discriminator, List<String> propertyNames, List<String> schemaNames,
                            OasVersion version) {
        TitledPane section;
        if (discriminator.isEditable()) {
            VBox box = new VBox(8);
            new DiscriminatorSection(discriminator, propertyNames, schemaNames, version).fill(box);
            section = new TitledPane("Discriminator", box);
        } else {
            section = new TitledPane("Discriminator", FormFields.notEditable(Discriminator.FIELD, "a"));
        }
        section.getStyleClass().add(SECTION_CLASS);
        section.setExpanded(discriminator.isDeclared());
        return section;
    }

    private void fill(VBox box) {
        Runnable refresh = () -> fill(box);
        GridPane grid = FormFields.grid();
        int row = 0;
        grid.addRow(row++, new Label("Property name"), editableCombo(discriminator.getPropertyName(), propertyNames,
                "petType", PROPERTY_CLASS, discriminator::setPropertyName));
        if (FormFields.offers(version, OasVersion.V3_2, discriminator.getDefaultMapping() != null)) {
            grid.addRow(row, new Label("Default mapping"), editableCombo(discriminator.getDefaultMapping(), targets,
                    "schema for any other value", DEFAULT_CLASS, discriminator::setDefaultMapping));
        }
        box.getChildren().setAll(grid, FormFields.columnHeading("Mapping"));
        for (String value : discriminator.mappingValues()) {
            box.getChildren().add(mappingRow(value, refresh));
        }
        box.getChildren().add(addRow(refresh));
    }

    private Node mappingRow(String value, Runnable refresh) {
        TextField valueField = FormFields.renameField(value, candidate -> {
            if (discriminator.mappingValues().contains(candidate)) {
                return "The value \"" + candidate + "\" is already mapped.";
            }
            discriminator.renameMapping(value, candidate);
            refresh.run();
            return null;
        });
        valueField.getStyleClass().add(VALUE_CLASS);
        ComboBox<String> target = editableCombo(discriminator.getMapping(value), targets, "", TARGET_CLASS,
                text -> discriminator.putMapping(value, text));
        Button remove = new Button("Remove");
        remove.getStyleClass().addAll(Styles.DANGER, Styles.BUTTON_OUTLINED, Styles.SMALL);
        remove.setOnAction(e -> {
            discriminator.removeMapping(value);
            refresh.run();
        });
        HBox row = new HBox(8, valueField, new Label("→"), target, remove);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add(MAPPING_ROW_CLASS);
        return row;
    }

    private Node addRow(Runnable refresh) {
        TextField value = new TextField();
        value.setPromptText("value, e.g. dog");
        value.getStyleClass().add(NEW_VALUE_CLASS);
        ComboBox<String> target = editableCombo(null, targets, "schema", NEW_TARGET_CLASS, text -> { });
        Button add = new Button("Add mapping");
        add.getStyleClass().addAll(Styles.SMALL, ADD_CLASS);
        add.setOnAction(e -> {
            String text = value.getText() == null ? "" : value.getText().strip();
            if (!text.isEmpty() && !discriminator.mappingValues().contains(text)) {
                // an editable combo's typed text reaches its value only on commit; read the editor directly
                discriminator.putMapping(text, target.getEditor().getText());
                refresh.run();
            }
        });
        HBox row = new HBox(8, value, new Label("→"), target, add);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /** An editable combo that writes its text on every change; blank text removes the field. */
    private static ComboBox<String> editableCombo(String initial, List<String> suggestions, String prompt,
                                                 String styleClass, Consumer<String> setter) {
        ComboBox<String> box = new ComboBox<>();
        box.setEditable(true);
        box.getItems().addAll(suggestions);
        box.setPromptText(prompt);
        box.getStyleClass().add(styleClass);
        box.setValue(initial);
        box.getEditor().setText(initial == null ? "" : initial);
        box.getEditor().textProperty().addListener((obs, was, now) -> setter.accept(now));
        return box;
    }
}
