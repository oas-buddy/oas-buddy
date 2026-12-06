package no.maddin.oasbuddy.desktop.pane;

import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.GridPane;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.model.Xml;

import java.util.function.Consumer;

/**
 * The {@code xml} of a schema or a property, in a collapsed section that opens when the file has it.
 *
 * <p>Fields: {@code name}, {@code namespace} and {@code prefix} in each version. Before 3.2 the
 * editor offers the {@code attribute} and {@code wrapped} flags. From 3.2 it offers
 * {@code nodeType}, which replaces the two flags, and it shows a flag only when the file has it,
 * because 3.2 deprecates the flags. A document of a different version shows {@code nodeType} only
 * when the file has it. Fields carry style classes, not ids: each property can show this section.
 */
final class XmlSection {

    static final String SECTION_CLASS = "xml-section";
    static final String NAME_CLASS = "xml-name";
    static final String NAMESPACE_CLASS = "xml-namespace";
    static final String PREFIX_CLASS = "xml-prefix";
    static final String ATTRIBUTE_CLASS = "xml-attribute";
    static final String WRAPPED_CLASS = "xml-wrapped";
    static final String NODE_TYPE_CLASS = "xml-node-type";

    static final String DEFAULT_NODE_TYPE = "Default";

    private XmlSection() {
    }

    static TitledPane build(Xml xml, OasVersion version) {
        TitledPane section;
        if (xml.isEditable()) {
            section = new TitledPane("XML", form(xml, version));
        } else {
            section = new TitledPane("XML", FormFields.notEditable("xml", "an"));
        }
        section.getStyleClass().add(SECTION_CLASS);
        section.setExpanded(xml.isDeclared());
        return section;
    }

    private static GridPane form(Xml xml, OasVersion version) {
        GridPane grid = FormFields.grid();
        int row = 0;
        grid.addRow(row++, new Label("Name"), FormFields.boundTextField(xml.getName(), "element or attribute name",
                NAME_CLASS, xml::setName));
        grid.addRow(row++, new Label("Namespace"), FormFields.boundTextField(xml.getNamespace(),
                "https://example.com/schema", NAMESPACE_CLASS, xml::setNamespace));
        grid.addRow(row++, new Label("Prefix"), FormFields.boundTextField(xml.getPrefix(), "", PREFIX_CLASS,
                xml::setPrefix));
        boolean from32 = version.isAtLeast(OasVersion.V3_2);
        if (from32 || xml.getNodeType() != null) {
            grid.addRow(row++, new Label("Node type"), nodeTypeBox(xml));
        }
        if (!from32 || xml.isAttribute()) {
            grid.addRow(row++, new Label(from32 ? "Attribute (deprecated)" : "Attribute"),
                    flag(xml.isAttribute(), ATTRIBUTE_CLASS, xml::setAttribute));
        }
        if (!from32 || xml.isWrapped()) {
            grid.addRow(row, new Label(from32 ? "Wrapped (deprecated)" : "Wrapped"),
                    flag(xml.isWrapped(), WRAPPED_CLASS, xml::setWrapped));
        }
        return grid;
    }

    /** "Default", then the five values; a written value that is none of them is kept and shown. */
    private static ComboBox<String> nodeTypeBox(Xml xml) {
        ComboBox<String> box = new ComboBox<>();
        box.getStyleClass().add(NODE_TYPE_CLASS);
        box.getItems().add(DEFAULT_NODE_TYPE);
        box.getItems().addAll(Xml.NODE_TYPES);
        String written = xml.getNodeType();
        if (written != null && !box.getItems().contains(written)) {
            box.getItems().add(written);
        }
        box.setValue(written == null ? DEFAULT_NODE_TYPE : written);
        box.valueProperty().addListener((obs, was, now) ->
                xml.setNodeType(now == null || DEFAULT_NODE_TYPE.equals(now) ? null : now));
        return box;
    }

    private static CheckBox flag(boolean initial, String styleClass, Consumer<Boolean> setter) {
        CheckBox box = new CheckBox();
        box.getStyleClass().add(styleClass);
        box.setSelected(initial);
        box.selectedProperty().addListener((obs, was, now) -> setter.accept(now));
        return box;
    }
}
