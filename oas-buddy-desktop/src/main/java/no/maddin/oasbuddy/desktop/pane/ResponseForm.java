package no.maddin.oasbuddy.desktop.pane;

import no.maddin.oasbuddy.core.document.OasVersion;
import no.maddin.oasbuddy.core.model.ApiResponse;
import javafx.scene.control.TextField;

import java.util.Optional;

/**
 * The description field of an inline response, shared by an operation's response rows and the
 * component response editor; the content below it is a {@link ContentEditor} in both.
 */
final class ResponseForm {

    private static final System.Logger LOG = System.getLogger(ResponseForm.class.getName());

    private ResponseForm() {
    }

    /**
     * Writes whatever is typed, an empty string included: {@code description} is the one field
     * OAS requires of a response, so clearing it must not remove the key.
     */
    @SuppressWarnings("unused")
    static TextField descriptionField(ApiResponse response) {
        if (response == null) {
            LOG.log(System.Logger.Level.WARNING, "Response is null");
            return new TextField("");
        }
        String description = Optional.of(response)
                .map(ApiResponse::getDescription)
                .orElse("");
        TextField field = new TextField(description);
        field.textProperty().addListener((obs, oldVal, newVal) -> response.setDescription(newVal));
        return field;
    }

    /** Style class of the summary field, for tests. */
    static final String SUMMARY_CLASS = "response-summary";

    /**
     * Whether to show the summary field: offered from OAS 3.2, shown in any document that has one.
     */
    static boolean showsSummary(ApiResponse response, OasVersion version) {
        return FormFields.offers(version, OasVersion.V3_2, response.getSummary() != null);
    }

    /** The response's short summary (OAS 3.2); clearing it removes the key. */
    static TextField summaryField(ApiResponse response) {
        return FormFields.boundTextField(response.getSummary(), "A short summary", SUMMARY_CLASS,
                response::setSummary);
    }
}
