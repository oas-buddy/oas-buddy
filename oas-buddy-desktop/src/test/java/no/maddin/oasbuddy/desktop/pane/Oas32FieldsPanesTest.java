package no.maddin.oasbuddy.desktop.pane;

import tools.jackson.databind.node.IntNode;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import no.maddin.oasbuddy.core.document.DocumentFormat;
import no.maddin.oasbuddy.core.document.OasDocument;
import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.model.ApiResponse;
import no.maddin.oasbuddy.core.model.Example;
import no.maddin.oasbuddy.core.model.Header;
import no.maddin.oasbuddy.core.model.MediaType;
import no.maddin.oasbuddy.core.model.OAuthFlows;
import no.maddin.oasbuddy.core.model.Parameter;
import no.maddin.oasbuddy.core.model.SecurityScheme;
import no.maddin.oasbuddy.core.model.Server;
import no.maddin.oasbuddy.core.model.Tag;
import org.junit.jupiter.api.Test;
import org.testfx.framework.junit5.ApplicationTest;

import java.util.List;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The fields OAS 3.2 added: offered in a 3.2 document, not offered in a 3.1 one, and shown in a 3.1
 * document that already carries them.
 */
class Oas32FieldsPanesTest extends ApplicationTest {

    private static final RemovalConfirmation YES = (question, details) -> true;
    private static final String ITEM_SCHEMA = "." + ContentEditor.ITEM_SCHEMA_CLASS;

    private StackPane holder;

    @Override
    public void start(Stage stage) {
        holder = new StackPane();
        stage.setScene(new Scene(holder, 1400, 1000));
        stage.show();
    }

    @Test
    void selfIsOfferedFrom32() {
        assertFalse(labels(() -> InfoPane.build(document(OasVersion.V3_1))).contains("Self URI"));

        OasDocument document = document(OasVersion.V3_2);
        show(() -> InfoPane.build(document));
        interact(() -> fieldAfter("Self URI").setText("https://example.com/api"));

        assertEquals("https://example.com/api", document.getSelf());
    }

    @Test
    void aSelfIn31IsShown() {
        OasDocument document = document(OasVersion.V3_1);
        document.setSelf("https://example.com/api");

        show(() -> InfoPane.build(document));

        assertEquals("https://example.com/api", fieldAfter("Self URI").getText());
    }

    @Test
    void responseSummary() {
        OasDocument older = document(OasVersion.V3_1);
        older.getComponents().getResponses().addResponse("Ok");
        show(() -> responsePane(older));
        assertTrue(lookup("." + ResponseForm.SUMMARY_CLASS).queryAll().isEmpty());

        OasDocument document = document(OasVersion.V3_2);
        ApiResponse response = document.getComponents().getResponses().addResponse("Ok");
        show(() -> responsePane(document));
        interact(() -> lookup("." + ResponseForm.SUMMARY_CLASS).queryAs(TextField.class).setText("Fine"));

        assertEquals("Fine", response.getSummary());
    }

    @Test
    void serverName() {
        OasDocument older = document(OasVersion.V3_1);
        older.getServers().add("https://a.example.com");
        show(() -> ServersPane.build(older));
        assertTrue(lookup("." + ServersEditor.NAME_CLASS).queryAll().isEmpty());

        OasDocument document = document(OasVersion.V3_2);
        Server server = document.getServers().add("https://a.example.com");
        show(() -> ServersPane.build(document));
        interact(() -> lookup("." + ServersEditor.NAME_CLASS).queryAs(TextField.class).setText("production"));

        assertEquals("production", server.getName());
    }

    @Test
    void tagSummaryParentAndKind() {
        OasDocument older = document(OasVersion.V3_1);
        older.getTags().add("pets");
        show(() -> TagsPane.build(older, () -> { }, name -> { }));
        assertTrue(lookup("." + TagsPane.KIND_CLASS).queryAll().isEmpty());

        OasDocument document = document(OasVersion.V3_2);
        document.getTags().add("pets");
        Tag cats = document.getTags().add("cats");
        show(() -> TagsPane.build(document, () -> { }, name -> { }));

        @SuppressWarnings("unchecked")
        ComboBox<String> parent = (ComboBox<String>) lookup("." + TagsPane.PARENT_CLASS).nth(1).query();
        assertEquals(List.of("pets"), parent.getItems(), "every other tag is offered as parent");
        interact(() -> {
            lookup("." + TagsPane.SUMMARY_CLASS).nth(1).queryAs(TextField.class).setText("Cats");
            parent.getEditor().setText("pets");
            ((ComboBox<?>) lookup("." + TagsPane.KIND_CLASS).nth(1).query()).getEditor().setText("nav");
        });

        assertEquals(List.of("Cats", "pets", "nav"), List.of(cats.getSummary(), cats.getParent(), cats.getKind()));
    }

    @Test
    void securitySchemeDeprecatedMetadataUrlAndDeviceFlow() {
        OasDocument older = document(OasVersion.V3_1);
        older.getComponents().getSecuritySchemes().addScheme("OAuth").setType("oauth2");
        show(() -> SecuritySchemePane.build(older, "OAuth", YES, name -> { }));
        assertTrue(lookup("#security-scheme-deprecated").queryAll().isEmpty());
        assertTrue(lookup("#security-scheme-oauth2-metadata-url").queryAll().isEmpty());
        assertTrue(lookup("#flow-deviceAuthorization-enabled").queryAll().isEmpty());

        OasDocument document = document(OasVersion.V3_2);
        SecurityScheme scheme = document.getComponents().getSecuritySchemes().addScheme("OAuth");
        scheme.setType("oauth2");
        show(() -> SecuritySchemePane.build(document, "OAuth", YES, name -> { }));
        interact(() -> {
            lookup("#security-scheme-deprecated").queryAs(CheckBox.class).setSelected(true);
            lookup("#security-scheme-oauth2-metadata-url").queryAs(TextField.class).setText("https://auth/meta");
            lookup("#flow-deviceAuthorization-enabled").queryAs(CheckBox.class).setSelected(true);
        });

        assertTrue(scheme.isDeprecated());
        assertEquals("https://auth/meta", scheme.getOauth2MetadataUrl());
        assertTrue(scheme.getFlows().names().contains(OAuthFlows.DEVICE_AUTHORIZATION));
        assertTrue(lookup(hasText("Device authorization URL")).tryQuery().isPresent());
    }

    @Test
    void aDeviceFlowIn31IsShown() {
        OasDocument document = document(OasVersion.V3_1);
        SecurityScheme scheme = document.getComponents().getSecuritySchemes().addScheme("OAuth");
        scheme.setType("oauth2");
        scheme.getFlows().addFlow(OAuthFlows.DEVICE_AUTHORIZATION);

        show(() -> SecuritySchemePane.build(document, "OAuth", YES, name -> { }));

        assertTrue(lookup("#flow-deviceAuthorization-enabled").queryAs(CheckBox.class).isSelected());
    }

    @Test
    void headerAllowReserved() {
        OasDocument older = document(OasVersion.V3_1);
        older.getComponents().getHeaders().addHeader("X-Next");
        show(() -> HeaderPane.build(older, "X-Next", name -> { }));
        assertTrue(lookup("." + HeaderForm.ALLOW_RESERVED_CLASS).queryAll().isEmpty());

        OasDocument document = document(OasVersion.V3_2);
        Header header = document.getComponents().getHeaders().addHeader("X-Next");
        show(() -> HeaderPane.build(document, "X-Next", name -> { }));
        interact(() -> lookup("." + HeaderForm.ALLOW_RESERVED_CLASS).queryAs(CheckBox.class).setSelected(true));

        assertTrue(header.isAllowReserved());
    }

    @Test
    void exampleDataAndSerializedValue() {
        OasDocument older = document(OasVersion.V3_1);
        older.getComponents().getExamples().addExample("Rex");
        show(() -> ExamplePane.build(older, "Rex", name -> { }));
        assertTrue(lookup(".example-data-value").queryAll().isEmpty());

        OasDocument document = document(OasVersion.V3_2);
        Example example = document.getComponents().getExamples().addExample("Rex");
        show(() -> ExamplePane.build(document, "Rex", name -> { }));
        interact(() -> {
            lookup(".example-data-value").queryAs(TextArea.class).setText("5");
            lookup(".example-serialized-value").queryAs(TextField.class).setText("five");
        });

        assertEquals(IntNode.valueOf(5), example.getDataValue());
        assertEquals("five", example.getSerializedValue());
    }

    @Test
    void mediaTypeDescription() {
        OasDocument older = document(OasVersion.V3_1);
        older.getComponents().getResponses().addResponse("Ok").getContent().add("application/json");
        show(() -> responsePane(older));
        assertTrue(lookup(".media-type-description").queryAll().isEmpty());

        OasDocument document = document(OasVersion.V3_2);
        ApiResponse response = document.getComponents().getResponses().addResponse("Ok");
        response.getContent().add("application/json");
        show(() -> responsePane(document));
        interact(() -> lookup(".media-type-description").queryAs(TextField.class).setText("A pet"));

        assertEquals("A pet", response.getContent().get("application/json").getDescription());
    }

    @Test
    void itemSchemaIsOfferedFrom32AndRemovedByChoosingNothing() {
        OasDocument older = document(OasVersion.V3_1);
        older.getComponents().getResponses().addResponse("Ok").getContent().add("application/jsonl");
        show(() -> responsePane(older));
        assertTrue(lookup(ITEM_SCHEMA).queryAll().isEmpty());

        OasDocument document = document(OasVersion.V3_2);
        MediaType media = document.getComponents().getResponses().addResponse("Ok").getContent()
                .add("application/jsonl");
        show(() -> responsePane(document));
        assertNull(media.findItemSchema(), "showing the picker adds nothing");

        interact(() -> choose(lookup(ITEM_SCHEMA).queryComboBox(), "object"));
        assertEquals("object", media.findItemSchema().getType());
        assertNull(media.findSchema(), "the item schema is not the schema");

        interact(() -> lookup(ITEM_SCHEMA).queryComboBox().setValue(null));
        assertNull(media.findItemSchema());
    }

    @Test
    void anItemSchemaIn31IsShown() {
        OasDocument older = document(OasVersion.V3_1);
        older.getComponents().getResponses().addResponse("Ok").getContent().add("application/jsonl")
                .getItemSchema().setType("string");
        show(() -> responsePane(older));

        assertEquals("string", String.valueOf(lookup(ITEM_SCHEMA).queryComboBox().getValue()));
    }

    /** Without a {@code schema}, an example is read as the item schema's type. */
    @Test
    void anExampleIsTypedAsTheItemSchemaWhenThereIsNoSchema() {
        OasDocument document = document(OasVersion.V3_2);
        MediaType media = document.getComponents().getResponses().addResponse("Ok").getContent()
                .add("application/jsonl");
        media.getItemSchema().setType("integer");
        show(() -> responsePane(document));

        interact(() -> lookup(".media-type-example").queryAs(TextField.class).setText("5"));

        assertEquals(IntNode.valueOf(5), media.getExample());
    }

    @Test
    void theCookieStyleAndAllowReservedOutsideTheQueryFrom32() {
        OasDocument older = document(OasVersion.V3_1);
        older.getComponents().getParameters().addParameter("Session", "session", "cookie");
        show(() -> ParameterPane.build(older, "Session", YES, name -> { }));
        assertFalse(styles().contains("cookie"));
        assertTrue(lookup("." + ParameterSerialization.ALLOW_RESERVED_CLASS).queryAll().isEmpty());

        OasDocument document = document(OasVersion.V3_2);
        Parameter parameter = document.getComponents().getParameters().addParameter("Session", "session", "cookie");
        show(() -> ParameterPane.build(document, "Session", YES, name -> { }));
        assertTrue(styles().contains("cookie"), styles()::toString);
        interact(() -> lookup("." + ParameterSerialization.ALLOW_RESERVED_CLASS).queryAs(CheckBox.class)
                .setSelected(true));

        assertTrue(parameter.isAllowReserved());
    }

    @SuppressWarnings("unchecked")
    private static void choose(ComboBox<?> picker, String label) {
        ComboBox<Object> box = (ComboBox<Object>) picker;
        box.setValue(box.getItems().stream()
                .filter(item -> label.equals(String.valueOf(item)))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no choice " + label)));
    }

    @Test
    void querystringIsOfferedFrom32AndTurnsTheSchemaIntoContent() {
        OasDocument older = document(OasVersion.V3_1);
        older.getComponents().getParameters().addParameter("Filter", "filter", "query");
        show(() -> ParameterPane.build(older, "Filter", YES, name -> { }));
        assertFalse(locations().contains("querystring"), locations()::toString);

        OasDocument document = document(OasVersion.V3_2);
        Parameter parameter = document.getComponents().getParameters().addParameter("Filter", "filter", "query");
        parameter.getSchema().setType("object");
        parameter.setStyle("deepObject");
        show(() -> ParameterPane.build(document, "Filter", YES, name -> { }));
        assertTrue(locations().contains("querystring"), locations()::toString);

        interact(() -> locationBox().setValue("querystring"));

        assertEquals("object", parameter.getContent().get("application/x-www-form-urlencoded").findSchema().getType());
        assertNull(parameter.getStyle());
        assertTrue(lookup("." + ParameterSerialization.STYLE_CLASS).queryAll().isEmpty(), "no style for content");
        assertEquals(1, lookup("." + ParameterSerialization.CONTENT_CLASS).queryAll().size());
        assertTrue(lookup(".label").queryAll().stream()
                        .anyMatch(hasText("content: application/x-www-form-urlencoded")),
                "the type cell names the content instead of offering a type");
    }

    /** The form never disagrees with the file: a 3.1 document's querystring parameter shows its location. */
    @Test
    void aQuerystringParameterIn31ShowsItsLocation() {
        OasDocument older = document(OasVersion.V3_1);
        older.getComponents().getParameters().addParameter("Query", "q", "querystring")
                .getContent().add("application/x-www-form-urlencoded");
        show(() -> ParameterPane.build(older, "Query", YES, name -> { }));

        assertEquals("querystring", locationBox().getValue());
    }

    @SuppressWarnings("unchecked")
    private ComboBox<String> locationBox() {
        return (ComboBox<String>) lookup(".combo-box").queryAll().stream()
                .map(n -> (ComboBox<?>) n)
                .filter(c -> c.getItems().contains("path"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no location picker"));
    }

    private List<String> locations() {
        return locationBox().getItems();
    }

    private List<String> styles() {
        return lookup("." + ParameterSerialization.STYLE_CLASS).queryComboBox().getItems().stream()
                .map(Object::toString).toList();
    }

    private static Node responsePane(OasDocument document) {
        return ResponsePane.build(document, "Ok", List::of, YES, name -> { });
    }

    private static OasDocument document(OasVersion version) {
        return OasDocument.newDocument(DocumentFormat.YAML, version);
    }

    private void show(Supplier<Node> pane) {
        Node node = pane.get();
        interact(() -> holder.getChildren().setAll(node));
    }

    private List<String> labels(Supplier<Node> pane) {
        show(pane);
        return lookup(".label").queryAll().stream().map(node -> ((Label) node).getText()).toList();
    }

    private TextField fieldAfter(String labelText) {
        Label label = lookup(".label").queryAll().stream()
                .map(Label.class::cast)
                .filter(candidate -> labelText.equals(candidate.getText()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no " + labelText + " row"));
        return (TextField) GridPanes.cellInRowOf((GridPane) label.getParent(), labelText, 1);
    }

    private static java.util.function.Predicate<Node> hasText(String text) {
        return node -> node instanceof Label label && text.equals(label.getText());
    }
}
