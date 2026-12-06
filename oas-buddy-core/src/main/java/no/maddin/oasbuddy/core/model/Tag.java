package no.maddin.oasbuddy.core.model;

import com.fasterxml.jackson.databind.node.ObjectNode;
import no.maddin.oasbuddy.core.document.JsonNodes;

import java.util.List;

/**
 * One entry in the root {@code tags} array.
 *
 * <p>Only {@code name}, {@code description}, {@code externalDocs} and (OAS 3.2) {@code summary},
 * {@code parent} and {@code kind} are editable for now; any
 * {@code x-} extension is left untouched, the same bargain {@code SecurityScheme.setType} makes for
 * fields it cannot edit. There is deliberately no {@code setName}: renaming a tag would need to walk
 * every operation that names it, which is out of scope for now — {@link Tags#remove} and
 * {@link TagUsages} are enough to let a user delete and recreate one instead.
 */
public final class Tag {

    private final ObjectNode node;

    /**
     * The tag kinds the OpenAPI Initiative registers (nav, badge, audience). Any other text is
     * allowed too, so the editor offers these without restricting to them.
     */
    public static final List<String> KNOWN_KINDS = List.of("nav", "badge", "audience");

    public Tag(ObjectNode node) {
        this.node = node;
    }

    public ExternalDocs getExternalDocs() {
        return new ExternalDocs(node);
    }

    public String getName() {
        return JsonNodes.text(node, "name");
    }

    public String getDescription() {
        return JsonNodes.text(node, "description");
    }

    public void setDescription(String description) {
        JsonNodes.setText(node, "description", description);
    }

    /** A short summary (OAS 3.2); {@code null} removes it. */
    public String getSummary() {
        return JsonNodes.text(node, "summary");
    }

    public void setSummary(String summary) {
        JsonNodes.setText(node, "summary", summary);
    }

    /**
     * The name of the tag this one is nested under (OAS 3.2). Not checked against the declared tags
     * here: an unknown parent is the validation's to report.
     */
    public String getParent() {
        return JsonNodes.text(node, "parent");
    }

    public void setParent(String parent) {
        JsonNodes.setText(node, "parent", parent);
    }

    /** What the tag is for (OAS 3.2): free text, with {@link #KNOWN_KINDS} registered. */
    public String getKind() {
        return JsonNodes.text(node, "kind");
    }

    public void setKind(String kind) {
        JsonNodes.setText(node, "kind", kind);
    }
}
