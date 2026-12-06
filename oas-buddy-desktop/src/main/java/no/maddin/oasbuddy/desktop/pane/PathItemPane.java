package no.maddin.oasbuddy.desktop.pane;

import no.maddin.oasbuddy.core.document.OasDocument;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.model.AdditionalOperations;
import no.maddin.oasbuddy.core.model.HttpMethod;
import no.maddin.oasbuddy.core.model.OperationMethod;
import no.maddin.oasbuddy.core.model.Operation;
import no.maddin.oasbuddy.core.model.PathItem;
import atlantafx.base.theme.Styles;
import javafx.geometry.HPos;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Consumer;

public final class PathItemPane {

    static final String OPERATION_CLASS = "nested-operation";
    static final String ADD_OPERATION_CLASS = "add-nested-operation";
    static final String CUSTOM_METHOD_CLASS = "custom-method-name";
    static final String NEW_CUSTOM_METHOD_CLASS = "new-custom-method";
    static final String ADD_CUSTOM_METHOD_CLASS = "add-custom-method";
    static final String CUSTOM_METHOD_ERROR_CLASS = "custom-method-error";

    private PathItemPane() {
    }

    /**
     * @param onStructureChanged  run after an operation is added (or a custom one renamed), so the
     *                            outline picks it up
     * @param onRenamePath        asked to rename this path to a new, not-yet-used one; returns
     *                            whether the rename went ahead. The pane only reports the request,
     *                            it never renames anything itself.
     * @param confirmation        asked before an inline path parameter is replaced by a reference
     * @param onRemovePath        asked to remove this whole path
     * @param onRemoveOperation   asked to remove one of its operations; like the other panes this
     *                            one only reports the request, it never removes anything itself
     */
    public static Node build(OasDocument document, String path, Runnable onStructureChanged,
                             BiPredicate<String, String> onRenamePath,
                             RemovalConfirmation confirmation, Runnable onRemovePath,
                             Consumer<OperationMethod> onRemoveOperation) {
        PathItem pathItem = document.getPaths().getPathItem(path);

        TextField nameField = FormFields.renameField(path, () -> document.getPaths().pathNames(),
                "A path named \"%s\" already exists.", candidate -> onRenamePath.test(path, candidate));
        nameField.setId("path-name");
        if (pathItem == null) {
            return FormFields.root(
                    FormFields.headerWithRenameAndDelete("Path", nameField, "delete-path", "Delete path", onRemovePath),
                    FormFields.notEditable(path, "a path item"));
        }

        ComponentCatalog catalog = ComponentCatalog.of(document);
        List<Node> fields = fields(pathItem, catalog, confirmation);

        GridPane operations = FormFields.grid();
        operations.setId("path-operations");
        ColumnConstraints operationColumn = FormFields.column(HPos.LEFT, Priority.NEVER);
        operationColumn.setMinWidth(260);
        operations.getColumnConstraints().addAll(operationColumn, FormFields.column(HPos.LEFT, Priority.NEVER));
        fillOperations(pathItem, operations, onRemoveOperation);

        FlowPane methodButtons = methodButtons(pathItem, catalog.version(), null, onStructureChanged);

        Label addOperationLabel = new Label("Add operation");
        addOperationLabel.getStyleClass().add(Styles.TEXT_MUTED);

        List<Node> sections = new ArrayList<>();
        sections.add(FormFields.headerWithRenameAndDelete("Path", nameField, "delete-path", "Delete path", onRemovePath));
        sections.addAll(fields);
        sections.addAll(List.of(FormFields.heading("Operations"), operations, addOperationLabel, methodButtons));
        sections.addAll(customMethods(pathItem, catalog.version(), onStructureChanged));
        return FormFields.root(sections.toArray(Node[]::new));
    }

    /**
     * A path item that lives inside another node — a callback's expression — rather than under
     * {@code paths}: the same summary, description, parameters and servers as a top-level path, and
     * its operations edited in place with {@code operationEditor} instead of as outline children.
     *
     * @param onChanged        run after an operation is added or removed, so the caller rebuilds this view
     * @param operationEditor  builds the editor for one of its operations
     */
    static Node embedded(PathItem pathItem, ComponentCatalog catalog, RemovalConfirmation confirmation,
                         OperationEditor operationEditor, Runnable onChanged) {
        List<Node> sections = new ArrayList<>(fields(pathItem, catalog, confirmation));
        sections.add(FormFields.heading("Operations"));
        for (var entry : pathItem.allOperations().entrySet()) {
            OperationMethod method = entry.getKey();
            Operation operation = entry.getValue();
            Node editor = operationEditor.create(operation, () -> {
                if (confirmation.confirm("Remove " + method.label() + "?", PathRemoval.describe(operation))) {
                    pathItem.removeOperation(method);
                    onChanged.run();
                }
            });
            TitledPane pane = new TitledPane(PathRemoval.label(method, operation), editor);
            pane.getStyleClass().add(OPERATION_CLASS);
            pane.setExpanded(false);
            sections.add(pane);
        }
        if (pathItem.allOperations().isEmpty()) {
            Label empty = new Label("No operations yet.");
            empty.getStyleClass().add(Styles.TEXT_MUTED);
            sections.add(empty);
        }
        sections.add(methodButtons(pathItem, catalog.version(), ADD_OPERATION_CLASS, onChanged));
        sections.addAll(customMethods(pathItem, catalog.version(), onChanged));
        return new VBox(8, sections.toArray(Node[]::new));
    }

    /** "+ GET" and friends for every method the version has ({@code QUERY} from 3.2) that the path lacks. */
    private static FlowPane methodButtons(PathItem pathItem, OasVersion version, String styleClass,
                                          Runnable onChanged) {
        FlowPane methodButtons = new FlowPane(8, 8);
        var existing = pathItem.getOperations().keySet();
        for (HttpMethod method : HttpMethod.offeredIn(version)) {
            if (!existing.contains(method)) {
                Button addButton = new Button("+ " + method.name());
                addButton.getStyleClass().addAll(Styles.SMALL, Styles.BUTTON_OUTLINED);
                if (styleClass != null) {
                    addButton.getStyleClass().add(styleClass);
                }
                addButton.setOnAction(e -> {
                    pathItem.addOperation(method);
                    onChanged.run();
                });
                methodButtons.getChildren().add(addButton);
            }
        }
        return methodButtons;
    }

    /**
     * OAS 3.2's {@code additionalOperations}: each custom method renamed in place, and a new one added
     * by name. Offered from 3.2, and shown in any document that already has one. A custom method is
     * removed like any other operation, so there is no Remove here. No control carries an id: the
     * names are user data, and an embedded path item can be on screen beside another.
     */
    private static List<Node> customMethods(PathItem pathItem, OasVersion version, Runnable onChanged) {
        AdditionalOperations additional = pathItem.getAdditionalOperations();
        if (!FormFields.offers(version, OasVersion.V3_2, !additional.names().isEmpty())) {
            return List.of();
        }
        VBox rows = new VBox(8);
        for (String name : additional.names()) {
            TextField field = FormFields.renameField(name, candidate -> {
                String refusal = additional.refusal(candidate);
                if (refusal != null) {
                    return refusal;
                }
                additional.rename(name, candidate);
                onChanged.run();
                return null;
            });
            field.getStyleClass().add(CUSTOM_METHOD_CLASS);
            rows.getChildren().add(field);
        }

        TextField newName = new TextField();
        newName.getStyleClass().add(NEW_CUSTOM_METHOD_CLASS);
        newName.setPromptText("COPY");
        Label error = new Label();
        error.getStyleClass().addAll(Styles.DANGER, CUSTOM_METHOD_ERROR_CLASS);
        Button add = new Button("Add custom method");
        add.getStyleClass().addAll(Styles.SMALL, ADD_CUSTOM_METHOD_CLASS);
        Runnable adding = () -> {
            String refusal = additional.refusal(newName.getText());
            if (refusal != null) {
                error.setText(refusal);
                return;
            }
            additional.add(newName.getText());
            onChanged.run();
        };
        add.setOnAction(e -> adding.run());
        newName.setOnAction(e -> adding.run());
        HBox addRow = new HBox(8, newName, add, error);
        addRow.setAlignment(Pos.CENTER_LEFT);

        Label note = new Label("Methods the fixed fields do not cover (additionalOperations).");
        note.getStyleClass().add(Styles.TEXT_MUTED);
        return List.of(FormFields.heading("Custom methods"), note, rows, addRow);
    }

    /** Summary, description, parameters and servers: what a path item has whether or not it sits under {@code paths}. */
    private static List<Node> fields(PathItem pathItem, ComponentCatalog catalog, RemovalConfirmation confirmation) {
        GridPane grid = FormFields.grid();
        int row = 0;
        FormFields.textRow(grid, row++, "Summary", pathItem::getSummary, pathItem::setSummary);
        FormFields.textAreaRow(grid, row, FormFields.DESCRIPTION, pathItem::getDescription, pathItem::setDescription);

        // declared once here, these apply to every operation on the path
        VBox parameters = ParametersEditor.build(pathItem.getParameters(), catalog,
                confirmation, "path-parameters");
        Label parametersNote = new Label("Apply to every operation on this path.");
        parametersNote.getStyleClass().add(Styles.TEXT_MUTED);

        return List.of(grid,
                FormFields.heading("Parameters"), parametersNote, parameters,
                FormFields.heading("Servers"), ServersEditor.override(pathItem.getServers(), confirmation, "path",
                        catalog.version()));
    }

    private static void fillOperations(PathItem pathItem, GridPane operations,
                                       Consumer<OperationMethod> onRemoveOperation) {
        Map<OperationMethod, Operation> existing = pathItem.allOperations();
        if (existing.isEmpty()) {
            Label empty = new Label("No operations yet.");
            empty.getStyleClass().add(Styles.TEXT_MUTED);
            operations.add(empty, 0, 0, 2, 1);
            return;
        }

        operations.addRow(0, FormFields.columnHeading("Operation"));

        int row = 1;
        for (var entry : existing.entrySet()) {
            OperationMethod method = entry.getKey();
            Button removeButton = new Button("Remove");
            removeButton.getStyleClass().addAll(Styles.DANGER, Styles.BUTTON_OUTLINED);
            removeButton.setOnAction(e -> onRemoveOperation.accept(method));
            operations.addRow(row++, new Label(PathRemoval.label(method, entry.getValue())), removeButton);
        }
    }
}
