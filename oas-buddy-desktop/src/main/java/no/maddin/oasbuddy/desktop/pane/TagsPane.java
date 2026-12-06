package no.maddin.oasbuddy.desktop.pane;

import static no.maddin.oasbuddy.desktop.pane.FormFields.nullToEmpty;
import no.maddin.oasbuddy.core.document.OasDocument;
import no.maddin.oasbuddy.core.model.Tag;
import no.maddin.oasbuddy.core.model.Tags;
import atlantafx.base.theme.Styles;
import javafx.geometry.HPos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import no.maddin.oasbuddy.core.document.OasVersion;
import javafx.geometry.Pos;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

import java.util.List;
import java.util.function.Consumer;

/**
 * The root {@code tags} list: name plus description, editable, with add/remove. Renaming is
 * deliberately not offered — see {@link Tag}.
 */
public final class TagsPane {

    static final String SUMMARY_CLASS = "tag-summary";
    static final String PARENT_CLASS = "tag-parent";
    static final String KIND_CLASS = "tag-kind";

    private TagsPane() {
    }

    /**
     * @param onStructureChanged run after a tag is added, so the operation pickers pick it up
     * @param onRemoveTag        asked to remove the named tag; the pane only reports the request,
     *                           it never removes anything itself
     */
    public static Node build(OasDocument document, Runnable onStructureChanged, Consumer<String> onRemoveTag) {
        Tags tags = document.getTags();

        GridPane list = FormFields.grid();
        list.setId("tags-list");
        // the name column keeps a minimum width so Description stays readable and Remove stays
        // next to it instead of being pushed to the far edge of a wide window
        ColumnConstraints nameColumn = FormFields.column(HPos.LEFT, Priority.NEVER);
        nameColumn.setMinWidth(160);
        list.getColumnConstraints().addAll(nameColumn,
                FormFields.column(HPos.LEFT, Priority.ALWAYS),
                FormFields.column(HPos.LEFT, Priority.NEVER));
        fillList(tags, list, document.getVersion().orElse(OasVersion.V3_0), onRemoveTag);

        TextField nameField = new TextField();
        nameField.setId("new-tag-name");
        nameField.setPromptText("pets");
        Button addButton = new Button("Add tag");
        addButton.setId("add-tag");
        addButton.getStyleClass().add(Styles.ACCENT);
        addButton.setOnAction(e -> {
            String name = nameField.getText();
            if (name != null && !name.isBlank()) {
                tags.add(name.strip());
                nameField.clear();
                onStructureChanged.run();
            }
        });

        return FormFields.root(FormFields.heading("Tags"), list, new HBox(8, nameField, addButton));
    }

    private static void fillList(Tags tags, GridPane list, OasVersion version, Consumer<String> onRemoveTag) {
        List<Tag> all = tags.all();
        if (all.isEmpty()) {
            Label empty = new Label("No tags yet.");
            empty.getStyleClass().add(Styles.TEXT_MUTED);
            list.add(empty, 0, 0, 3, 1);
            return;
        }

        list.addRow(0, FormFields.columnHeading("Tag"), FormFields.columnHeading(FormFields.DESCRIPTION));

        int row = 1;
        for (Tag tag : all) {
            String name = tag.getName();

            TextField descriptionField = new TextField(nullToEmpty(tag.getDescription()));
            descriptionField.setPromptText(FormFields.DESCRIPTION);
            descriptionField.textProperty().addListener((obs, oldVal, newVal) -> tag.setDescription(newVal));

            Button removeButton = new Button("Remove");
            removeButton.getStyleClass().addAll(Styles.DANGER, Styles.BUTTON_OUTLINED);
            removeButton.setOnAction(e -> onRemoveTag.accept(name));

            list.addRow(row++, new Label(name), descriptionField, removeButton);
            if (FormFields.offers(version, OasVersion.V3_2,
                    tag.getSummary() != null || tag.getParent() != null || tag.getKind() != null)) {
                List<String> others = all.stream().map(Tag::getName).filter(other -> !other.equals(name)).toList();
                list.add(oas32Row(tag, others), 1, row++);
            }
            list.add(ExternalDocsSection.build(tag.getExternalDocs()), 1, row++);
        }
    }

    /** What OAS 3.2 added to a tag: a summary, the tag it is nested under, and what kind of tag it is. */
    private static HBox oas32Row(Tag tag, List<String> otherTags) {
        TextField summary = FormFields.boundTextField(tag.getSummary(), "summary", SUMMARY_CLASS, tag::setSummary);
        HBox.setHgrow(summary, Priority.ALWAYS);
        ComboBox<String> parent = openChoice(tag.getParent(), otherTags, "parent tag", PARENT_CLASS, tag::setParent);
        ComboBox<String> kind = openChoice(tag.getKind(), Tag.KNOWN_KINDS, "kind", KIND_CLASS, tag::setKind);
        HBox row = new HBox(8, new Label("Summary"), summary, new Label("Parent"), parent, new Label("Kind"), kind);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /**
     * An editable combo offering {@code choices} without restricting to them: a parent the list does
     * not declare, or a kind nobody registered, is the validation's to report. Every edit is written,
     * blank removing the key.
     */
    private static ComboBox<String> openChoice(String initial, List<String> choices, String prompt, String styleClass,
                                               Consumer<String> setter) {
        ComboBox<String> box = new ComboBox<>();
        box.setEditable(true);
        box.getItems().setAll(choices);
        box.setPromptText(prompt);
        box.getStyleClass().add(styleClass);
        box.getEditor().setText(nullToEmpty(initial));
        box.getEditor().textProperty().addListener((obs, was, now) ->
                setter.accept(now == null || now.isBlank() ? null : now));
        return box;
    }
}
