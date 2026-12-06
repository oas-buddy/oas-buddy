package no.maddin.oasbuddy.desktop.pane;

import static no.maddin.oasbuddy.desktop.pane.FormFields.nullToEmpty;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.model.Parameter;
import no.maddin.oasbuddy.core.model.ParameterStyles;
import no.maddin.oasbuddy.core.model.Schema;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.geometry.Pos;
import javafx.scene.layout.StackPane;

/**
 * The fields of an inline parameter, shared by the operation and path parameter rows and the
 * component parameter editor, so they cannot drift apart. None carries an id: several are on
 * screen at once, and the tests find them by type within their row.
 */
final class ParameterForm {

    private ParameterForm() {
    }

    static TextField nameField(Parameter parameter) {
        TextField field = new TextField(nullToEmpty(parameter.getName()));
        field.textProperty().addListener((obs, oldVal, newVal) -> parameter.setName(newVal));
        return field;
    }

    /**
     * The locations the version has ({@code querystring} from 3.2), plus the parameter's own if it is
     * none of those, so the form never disagrees with the file.
     *
     * @param version   decides what is offered and what the new location drops ({@link Parameter#changeIn})
     * @param onChanged run after the new location is written, e.g. to rebuild what depends on it
     */
    static ComboBox<String> inBox(Parameter parameter, OasVersion version, Runnable onChanged) {
        ComboBox<String> box = new ComboBox<>();
        box.getItems().addAll(ParameterStyles.locations(version));
        if (parameter.getIn() != null && !box.getItems().contains(parameter.getIn())) {
            box.getItems().add(parameter.getIn());
        }
        box.setValue(parameter.getIn());
        box.valueProperty().addListener((obs, oldVal, newVal) -> {
            parameter.changeIn(newVal, version);
            onChanged.run();
        });
        return box;
    }

    static CheckBox requiredBox(Parameter parameter) {
        CheckBox box = new CheckBox("Required");
        box.setSelected(Boolean.TRUE.equals(parameter.isRequired()));
        box.selectedProperty().addListener((obs, oldVal, newVal) -> parameter.setRequired(newVal));
        return box;
    }

    /**
     * Where {@link #typeControl} goes, so it can be replaced when the location changes (moving to
     * {@code querystring} turns the schema into {@code content}); see {@link #refreshType}.
     */
    static StackPane typeCell(Parameter parameter) {
        StackPane cell = new StackPane();
        cell.setAlignment(Pos.CENTER_LEFT);
        refreshType(cell, parameter);
        return cell;
    }

    static void refreshType(StackPane cell, Parameter parameter) {
        cell.getChildren().setAll(typeControl(parameter));
    }

    /**
     * The type field, or for a parameter that uses {@code content} instead of {@code schema} the
     * media types it lists (edited in the Serialization section): typing a type there would add a
     * {@code schema} beside the {@code content}, which the spec does not allow.
     */
    static javafx.scene.Node typeControl(Parameter parameter) {
        if (parameter.hasContent()) {
            javafx.scene.control.Label note = new javafx.scene.control.Label("content: "
                    + String.join(", ", parameter.getContent().mediaTypes()));
            note.getStyleClass().add("text-muted");
            return note;
        }
        return typeField(parameter);
    }

    /**
     * A plain setter per keystroke, deliberately: see {@code Schema.setType}. Reads without
     * creating, so showing a parameter without a schema does not add an empty one.
     */
    static TextField typeField(Parameter parameter) {
        Schema schema = parameter.findSchema();
        TextField field = new TextField(schema == null ? "" : nullToEmpty(schema.getType()));
        field.setPromptText("type");
        field.textProperty().addListener((obs, oldVal, newVal) -> parameter.getSchema().setType(newVal));
        return field;
    }
}
