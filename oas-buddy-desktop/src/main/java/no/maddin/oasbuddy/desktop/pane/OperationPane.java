package no.maddin.oasbuddy.desktop.pane;

import static no.maddin.oasbuddy.desktop.pane.FormFields.nullToEmpty;
import no.maddin.oasbuddy.core.model.ApiResponse;
import no.maddin.oasbuddy.core.model.Operation;
import no.maddin.oasbuddy.core.model.RequestBody;
import no.maddin.oasbuddy.core.model.Responses;
import no.maddin.oasbuddy.core.model.SecurityRequirements;
import atlantafx.base.theme.Styles;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class OperationPane {

    private static final String INHERIT_MODE = "inherit";
    private static final String PUBLIC_MODE = "public";
    private static final String REQUIRE_MODE = "require";

    private OperationPane() {
    }

    /**
     * @param tagCatalog        the tags this operation's picker may offer, and where a tag typed
     *                          inline is declared
     * @param catalog           the schemes a security override may point at
     * @param components        the component responses and parameters that may be referred to
     *                          instead of defined inline
     * @param confirmation      asked before an inline response or parameter is replaced by a reference
     * @param onRemoveOperation asked to remove this operation; the pane only reports the request
     */
    public static Node build(Operation operation, Supplier<List<String>> schemaNames,
                             TagCatalog tagCatalog, SecuritySchemeCatalog catalog,
                             ComponentCatalog components, RemovalConfirmation confirmation,
                             Runnable onRemoveOperation) {
        GridPane grid = FormFields.grid();
        int row = 0;
        FormFields.textRow(grid, row++, "Operation ID", operation::getOperationId, operation::setOperationId);
        FormFields.textRow(grid, row++, "Summary", operation::getSummary, operation::setSummary);
        FormFields.textAreaRow(grid, row++, FormFields.DESCRIPTION, operation::getDescription, operation::setDescription);
        FormFields.checkBoxRow(grid, row, "Deprecated", operation::isDeprecated, operation::setDeprecated)
                .getStyleClass().add("operation-deprecated");

        VBox tagsBox = new VBox(8);
        buildTags(operation, tagsBox, tagCatalog);

        VBox parametersBox = ParametersEditor.build(operation.getParameters(), components, confirmation,
                "operation-parameters");

        VBox requestBodyBox = new VBox(8);
        buildRequestBody(operation, requestBodyBox, schemaNames, components, confirmation);

        VBox responsesBox = new VBox(8);
        responsesBox.setId("operation-responses");
        refreshResponses(operation, responsesBox, schemaNames, components, confirmation);
        TextField statusCodeField = new TextField();
        statusCodeField.setPromptText("status code, e.g. 200");
        Button addResponseButton = new Button("Add response");
        addResponseButton.getStyleClass().add(Styles.ACCENT);
        addResponseButton.setOnAction(e -> {
            String code = statusCodeField.getText();
            if (code != null && !code.isBlank()) {
                operation.getResponses().addResponse(code.strip());
                statusCodeField.clear();
                refreshResponses(operation, responsesBox, schemaNames, components, confirmation);
            }
        });

        VBox securityBox = new VBox(8);
        buildSecurity(operation, securityBox, catalog);

        VBox callbacksBox = CallbacksEditor.build(operation.getCallbacks(), components, confirmation,
                editor(schemaNames, tagCatalog, catalog, components, confirmation));
        callbacksBox.setId("operation-callbacks");

        return FormFields.root(
                FormFields.headerWithDelete("Operation", "delete-operation", "Delete operation",
                        onRemoveOperation), grid,
                ExternalDocsSection.build(operation.getExternalDocs()),
                FormFields.heading("Tags"), tagsBox,
                FormFields.heading("Parameters"), parametersBox,
                FormFields.heading("Request body"), requestBodyBox,
                FormFields.heading("Responses"), responsesBox, new HBox(8, statusCodeField, addResponseButton),
                FormFields.heading("Security"), securityBox,
                FormFields.heading("Callbacks"), callbacksBox,
                FormFields.heading("Servers"), ServersEditor.override(operation.getServers(), confirmation, "operation",
                        components.version()));
    }

    /**
     * The editor a callback's nested path item uses for its operations: this very pane, with the
     * catalogs the enclosing one was given.
     */
    static OperationEditor editor(Supplier<List<String>> schemaNames, TagCatalog tagCatalog,
                                  SecuritySchemeCatalog catalog, ComponentCatalog components,
                                  RemovalConfirmation confirmation) {
        return (operation, onRemove) -> build(operation, schemaNames, tagCatalog, catalog, components,
                confirmation, onRemove);
    }

    /**
     * The three states the spec distinguishes: no {@code security} key (inherit the document
     * default), an empty array (explicitly public) and a non-empty array (override).
     *
     * <p>Which radio is selected is read from the document on build, but held as the pane's own
     * state afterwards: choosing "Require" declares an empty array, which on its own still reads
     * back as "public", and the radio must not jump away while the user is about to add the first
     * requirement.
     */
    private static void buildSecurity(Operation operation, VBox box, SecuritySchemeCatalog catalog) {
        buildSecurity(operation, box, catalog, securityMode(operation.getSecurity()));
    }

    /** The radio choice that matches what the document says: absent, empty or non-empty. */
    private static String securityMode(SecurityRequirements security) {
        if (!security.isDeclared()) {
            return INHERIT_MODE;
        }
        return security.requirements().isEmpty() ? PUBLIC_MODE : REQUIRE_MODE;
    }

    private static void buildSecurity(Operation operation, VBox box, SecuritySchemeCatalog catalog,
                                      String mode) {
        box.getChildren().clear();
        SecurityRequirements security = operation.getSecurity();

        ToggleGroup group = new ToggleGroup();
        HBox choices = new HBox(12,
                modeRadio(group, INHERIT_MODE, "Inherit document default", mode,
                        security::undeclare, operation, box, catalog),
                modeRadio(group, PUBLIC_MODE, "Public (no security)", mode,
                        security::declarePublic, operation, box, catalog),
                modeRadio(group, REQUIRE_MODE, "Require", mode,
                        () -> { }, operation, box, catalog));
        choices.setAlignment(Pos.CENTER_LEFT);
        box.getChildren().add(choices);

        if (REQUIRE_MODE.equals(mode)) {
            // "Require" with nothing listed is an empty array, which is what public looks like; the
            // array is declared here so adding the first requirement has somewhere to go.
            if (!security.isDeclared()) {
                security.declarePublic();
            }
            box.getChildren().add(SecurityRequirementsPane.build(security, catalog,
                    () -> buildSecurity(operation, box, catalog, REQUIRE_MODE)));
        }
    }

    private static RadioButton modeRadio(ToggleGroup group, String mode, String label, String current,
                                         Runnable apply, Operation operation, VBox box,
                                         SecuritySchemeCatalog catalog) {
        RadioButton radio = new RadioButton(label);
        radio.setId("operation-security-" + mode);
        radio.setToggleGroup(group);
        radio.setSelected(mode.equals(current));
        radio.selectedProperty().addListener((obs, was, now) -> {
            if (now) {
                apply.run();
                buildSecurity(operation, box, catalog, mode);
            }
        });
        return radio;
    }

    /**
     * The tag picker: one checkbox per tag the document defines, plus one per tag the operation
     * already uses that is not defined — shown checked and marked undefined rather than hidden, so
     * the form never disagrees with a loaded file. A tag typed into the field at the bottom is
     * declared at the root and added to the operation in the same action, so tagging stays one step.
     *
     * <p>Toggling rebuilds this box rather than patching it in place: unlike {@link #buildSecurity},
     * where the field being edited would fight a rebuild, a checkbox has no caret to lose, and
     * rebuilding is what makes a newly-undefined checkbox disappear again once it is unticked.
     */
    private static void buildTags(Operation operation, VBox box, TagCatalog tagCatalog) {
        box.getChildren().clear();

        List<String> defined = tagCatalog.tagNames();
        List<String> current = operation.getTags();

        VBox checkBoxes = new VBox(4);
        checkBoxes.setId("operation-tags");
        for (String name : defined) {
            checkBoxes.getChildren().add(
                    tagCheckBox(operation, box, tagCatalog, name, current.contains(name), false));
        }
        for (String name : current) {
            if (!defined.contains(name)) {
                checkBoxes.getChildren().add(tagCheckBox(operation, box, tagCatalog, name, true, true));
            }
        }
        if (checkBoxes.getChildren().isEmpty()) {
            Label empty = new Label("No tags defined yet.");
            empty.getStyleClass().add(Styles.TEXT_MUTED);
            checkBoxes.getChildren().add(empty);
        }

        TextField newTagField = new TextField();
        newTagField.setId("operation-new-tag-name");
        newTagField.setPromptText("New tag");
        Runnable addNewTag = () -> {
            String name = newTagField.getText();
            if (name == null || name.isBlank()) {
                return;
            }
            String trimmed = name.strip();
            tagCatalog.ensureDeclared(trimmed);
            List<String> tags = new ArrayList<>(operation.getTags());
            if (!tags.contains(trimmed)) {
                tags.add(trimmed);
                operation.setTags(tags);
            }
            newTagField.clear();
            buildTags(operation, box, tagCatalog);
        };
        newTagField.setOnAction(e -> addNewTag.run());
        Button addTagButton = new Button("Add tag");
        addTagButton.setId("operation-add-tag");
        addTagButton.getStyleClass().add(Styles.ACCENT);
        addTagButton.setOnAction(e -> addNewTag.run());

        box.getChildren().addAll(checkBoxes, new HBox(8, newTagField, addTagButton));
    }

    /**
     * No id: a tag name routinely appears nowhere else to key off, but the same gotcha that rules
     * out an id built from an OAuth scope name applies here too, so the checkbox's own label is
     * what tests look up by.
     */
    private static CheckBox tagCheckBox(Operation operation, VBox box, TagCatalog tagCatalog,
                                        String name, boolean selected, boolean undefined) {
        CheckBox checkBox = new CheckBox(undefined ? name + " (undefined)" : name);
        checkBox.setSelected(selected);
        if (undefined) {
            checkBox.getStyleClass().add(Styles.WARNING);
        }
        checkBox.selectedProperty().addListener((obs, was, now) -> {
            List<String> tags = new ArrayList<>(operation.getTags());
            if (now) {
                if (!tags.contains(name)) {
                    tags.add(name);
                }
            } else {
                tags.remove(name);
            }
            operation.setTags(tags);
            buildTags(operation, box, tagCatalog);
        });
        return checkBox;
    }

    /**
     * A new request body starts with {@code application/json}: {@code content} is required of a
     * request body, and JSON is what almost every API sends. It can be renamed or removed like any
     * other media type.
     */
    private static void buildRequestBody(Operation operation, VBox box, Supplier<List<String>> schemaNames,
                                         ComponentCatalog components, RemovalConfirmation confirmation) {
        RequestBody existing = operation.getRequestBody();
        if (existing == null) {
            Button addButton = new Button("Add request body");
            addButton.setId("add-request-body");
            addButton.getStyleClass().add(Styles.ACCENT);
            addButton.setOnAction(e -> {
                operation.addRequestBody().getContent().add("application/json");
                buildRequestBody(operation, box, schemaNames, components, confirmation);
            });
            box.getChildren().setAll(addButton);
            return;
        }

        CheckBox requiredBox = new CheckBox("Required");
        requiredBox.setSelected(Boolean.TRUE.equals(existing.isRequired()));
        requiredBox.selectedProperty().addListener((obs, oldVal, newVal) -> existing.setRequired(newVal));

        TextField descriptionField = new TextField(nullToEmpty(existing.getDescription()));
        descriptionField.textProperty().addListener((obs, oldVal, newVal) -> existing.setDescription(newVal));

        HBox row = new HBox(8,
                requiredBox,
                new Label(FormFields.DESCRIPTION), descriptionField);
        row.setAlignment(Pos.CENTER_LEFT);

        VBox content = ContentEditor.build(existing.getContent(), schemaNames, components, confirmation);
        content.getStyleClass().add("request-body-content");
        box.getChildren().setAll(row, content);
    }

    /**
     * One row per status code. Each row's first picker says where the response is defined: inline,
     * or a reference to a component response. Switching to a reference replaces an inline
     * definition, so that asks first when there is something to lose; switching back to inline
     * starts from a copy of what the reference pointed at, so that loses nothing and never asks.
     */
    private static void refreshResponses(Operation operation, VBox box, Supplier<List<String>> schemaNames,
                                         ComponentCatalog responseCatalog, RemovalConfirmation confirmation) {
        box.getChildren().clear();
        Responses responses = operation.getResponses();
        Runnable refresh = () -> refreshResponses(operation, box, schemaNames, responseCatalog, confirmation);
        for (String statusCode : responses.statusCodes()) {
            ApiResponse response = responses.getResponse(statusCode);

            HBox row = new HBox(8, new Label(statusCode));
            row.getStyleClass().add("operation-response");
            row.setAlignment(Pos.CENTER_LEFT);
            VBox card = new VBox(8, row);
            card.getStyleClass().add(Styles.BORDERED);
            card.setStyle("-fx-padding: 8;");

            if (response == null) {
                // not an object at all: shown so the form agrees with the file, removable, not edited
                Label note = new Label("Not a response object; left exactly as it was loaded.");
                note.getStyleClass().addAll(Styles.TEXT_MUTED, Styles.WARNING);
                row.getChildren().add(note);
            } else if (response.isReference() && response.getReferencedResponseName() == null) {
                // a reference this editor cannot follow (another file, another section): shown, not edited
                Label ref = new Label("$ref: " + response.getRef());
                ref.getStyleClass().add(Styles.TEXT_MUTED);
                row.getChildren().add(ref);
            } else {
                row.getChildren().add(sourcePicker(responses, statusCode, response, responseCatalog,
                        confirmation, refresh));
                if (!response.isReference()) {
                    if (ResponseForm.showsSummary(response, responseCatalog.version())) {
                        row.getChildren().addAll(new Label("Summary"), ResponseForm.summaryField(response));
                    }
                    row.getChildren().addAll(new Label(FormFields.DESCRIPTION), ResponseForm.descriptionField(response));
                    card.getChildren().add(
                            ContentEditor.build(response.getContent(), schemaNames, responseCatalog, confirmation));
                    Label headersTitle = new Label("Headers");
                    headersTitle.getStyleClass().addAll(Styles.TEXT_MUTED, Styles.TEXT_SMALL);
                    card.getChildren().addAll(headersTitle,
                            HeadersEditor.build(response.getHeaders(), responseCatalog, confirmation));
                    Label linksTitle = new Label("Links");
                    linksTitle.getStyleClass().addAll(Styles.TEXT_MUTED, Styles.TEXT_SMALL);
                    card.getChildren().addAll(linksTitle,
                            LinksEditor.build(response.getLinks(), responseCatalog, confirmation));
                }
            }

            Button removeButton = new Button("Remove");
            removeButton.getStyleClass().addAll(Styles.DANGER, Styles.BUTTON_OUTLINED);
            removeButton.setOnAction(e -> {
                responses.removeResponse(statusCode);
                refresh.run();
            });
            row.getChildren().add(removeButton);
            box.getChildren().add(card);
        }
    }

    /**
     * No id: a status code is user data, and ids are never built from user data. Tests find the
     * picker by its style class within the row labelled with the status code.
     */
    private static ComboBox<SourceChoice> sourcePicker(Responses responses, String statusCode,
                                                         ApiResponse response, ComponentCatalog responseCatalog,
                                                         RemovalConfirmation confirmation, Runnable refresh) {
        SourceChoice current = response.isReference()
                ? new SourceChoice(response.getReferencedResponseName())
                : SourceChoice.INLINE;
        return SourceChoice.picker("response-source", current, responseCatalog.responseNames(),
                was -> responses.defineInline(statusCode, responseCatalog.response(was)),
                to -> {
                    if (!response.isReference() && !response.isEmpty() && !confirmation.confirm(
                            "Replace the inline " + statusCode + " response with a reference to \"" + to + "\"?",
                            "Its description and content are defined only here, and will be discarded.")) {
                        return false;
                    }
                    responses.referTo(statusCode, to);
                    return true;
                }, refresh);
    }
}
