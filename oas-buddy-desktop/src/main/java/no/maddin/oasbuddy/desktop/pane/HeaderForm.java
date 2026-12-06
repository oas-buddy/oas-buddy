package no.maddin.oasbuddy.desktop.pane;

import static no.maddin.oasbuddy.desktop.pane.FormFields.nullToEmpty;
import javafx.scene.control.CheckBox;
import javafx.scene.control.TextField;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.model.Header;
import no.maddin.oasbuddy.core.model.Schema;

/**
 * The fields of an inline header, shared by a response's header rows and the component header
 * editor, the way {@link ParameterForm} is for parameters. None carries an id: several are on
 * screen at once.
 */
final class HeaderForm {

    static final String ALLOW_RESERVED_CLASS = "header-allow-reserved";

    private HeaderForm() {
    }

    /** {@code allowReserved} exists for headers from OAS 3.2; shown in any document that sets it. */
    static boolean showsAllowReserved(Header header, OasVersion version) {
        return FormFields.offers(version, OasVersion.V3_2, header.isAllowReserved());
    }

    static CheckBox allowReservedBox(Header header) {
        CheckBox box = new CheckBox("Allow reserved");
        box.getStyleClass().add(ALLOW_RESERVED_CLASS);
        box.setSelected(header.isAllowReserved());
        box.selectedProperty().addListener((obs, was, now) -> header.setAllowReserved(now));
        return box;
    }

    static TextField descriptionField(Header header) {
        return FormFields.boundTextField(header.getDescription(), "description", null, header::setDescription);
    }

    static CheckBox requiredBox(Header header) {
        CheckBox box = new CheckBox("Required");
        box.setSelected(Boolean.TRUE.equals(header.isRequired()));
        box.selectedProperty().addListener((obs, oldVal, newVal) -> header.setRequired(newVal ? Boolean.TRUE : null));
        return box;
    }

    /** As {@link ParameterForm#typeField}: a plain setter per keystroke, and showing it adds no {@code schema}. */
    static TextField typeField(Header header) {
        Schema schema = header.findSchema();
        TextField field = new TextField(schema == null ? "" : nullToEmpty(schema.getType()));
        field.setPromptText("type");
        field.textProperty().addListener((obs, oldVal, newVal) -> header.getSchema().setType(newVal));
        return field;
    }
}
