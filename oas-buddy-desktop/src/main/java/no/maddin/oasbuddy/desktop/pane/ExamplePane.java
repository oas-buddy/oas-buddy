package no.maddin.oasbuddy.desktop.pane;

import no.maddin.oasbuddy.core.document.OasDocument;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import java.util.List;
import java.util.function.Consumer;

/**
 * One example under {@code components.examples}. Its value has no schema to be typed against —
 * it may be used under several — so it is read as JSON when it is valid JSON, and as text otherwise.
 */
public final class ExamplePane {

    private ExamplePane() {
    }

    /**
     * @param onRemoveExample asked to remove this example; the pane only reports the request, it
     *                        never removes anything itself
     */
    public static Node build(OasDocument document, String exampleName, Consumer<String> onRemoveExample) {
        return ComponentItemPane.build(ComponentKinds.EXAMPLES, document, exampleName, onRemoveExample, example -> {
            GridPane grid = FormFields.grid();
            int row = 0;
            TextField summary = ExampleForm.summaryField(example);
            summary.setId("example-summary");
            grid.addRow(row++, new Label("Summary"), summary);
            FormFields.textAreaRow(grid, row++, FormFields.DESCRIPTION, example::getDescription, example::setDescription);
            TextArea value = ExampleForm.valueArea(example, () -> null);
            value.setId("example-value");
            value.setPrefRowCount(6);
            grid.addRow(row++, new Label("Value"), value);
            if (ExampleForm.showsDataAndSerializedValue(example, ComponentCatalog.of(document).version())) {
                TextArea dataValue = ExampleForm.dataValueArea(example, () -> null);
                dataValue.setPrefRowCount(6);
                grid.addRow(row++, new Label("Data value"), dataValue);
                grid.addRow(row++, new Label("Serialized value"), ExampleForm.serializedValueField(example));
            }
            TextField external = ExampleForm.externalValueField(example);
            external.setId("example-external-value");
            grid.addRow(row, new Label("External value"), external);
            return List.of(grid);
        });
    }
}
