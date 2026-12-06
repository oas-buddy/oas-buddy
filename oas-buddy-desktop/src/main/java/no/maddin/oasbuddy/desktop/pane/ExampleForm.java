package no.maddin.oasbuddy.desktop.pane;

import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.model.Example;
import no.maddin.oasbuddy.core.model.SchemaValues;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import java.util.function.Supplier;

/**
 * The fields of an inline example, shared by a media type's named examples and the component
 * example editor. No ids: several are on screen at once.
 */
final class ExampleForm {

    private ExampleForm() {
    }

    static TextField summaryField(Example example) {
        return FormFields.boundTextField(example.getSummary(), "summary", null, example::setSummary);
    }

    /**
     * The value, read by the one rule every typed value in this editor follows ({@link SchemaValues}),
     * against the type the surrounding schema has at the moment of entry — {@code null} where there
     * is none to go by (a component example, or a media type whose schema is a reference), which
     * reads any valid JSON as JSON and anything else as a string.
     */
    static TextArea valueArea(Example example, Supplier<String> type) {
        TextArea area = new TextArea(SchemaValues.display(example.getValue()));
        area.getStyleClass().add("example-value");
        area.setPromptText("value — JSON, or plain text");
        area.setPrefRowCount(3);
        area.textProperty().addListener((obs, oldVal, newVal) ->
                example.setValue(SchemaValues.parse(newVal, type.get())));
        return area;
    }

    /**
     * Whether to show the OAS 3.2 value fields: offered from 3.2, shown in any document whose example
     * already has one.
     */
    static boolean showsDataAndSerializedValue(Example example, OasVersion version) {
        return FormFields.offers(version, OasVersion.V3_2,
                example.getDataValue() != null || example.getSerializedValue() != null);
    }

    /** The value as data (OAS 3.2), read by the same rule as {@link #valueArea}. */
    static TextArea dataValueArea(Example example, Supplier<String> type) {
        TextArea area = new TextArea(SchemaValues.display(example.getDataValue()));
        area.getStyleClass().add("example-data-value");
        area.setPromptText("data value — JSON, or plain text");
        area.setPrefRowCount(3);
        area.textProperty().addListener((obs, oldVal, newVal) ->
                example.setDataValue(SchemaValues.parse(newVal, type.get())));
        return area;
    }

    /** The value exactly as sent (OAS 3.2): always text, never parsed. */
    static TextField serializedValueField(Example example) {
        return FormFields.boundTextField(example.getSerializedValue(), "serialized value", "example-serialized-value",
                example::setSerializedValue);
    }

    static TextField externalValueField(Example example) {
        return FormFields.boundTextField(example.getExternalValue(), "https://…", null, example::setExternalValue);
    }
}
