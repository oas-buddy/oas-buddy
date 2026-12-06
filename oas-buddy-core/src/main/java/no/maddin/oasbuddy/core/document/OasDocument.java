package no.maddin.oasbuddy.core.document;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import no.maddin.oasbuddy.core.model.Components;
import no.maddin.oasbuddy.core.model.ExternalDocs;
import no.maddin.oasbuddy.core.model.Info;
import no.maddin.oasbuddy.core.model.Paths;
import no.maddin.oasbuddy.core.model.SecurityRequirements;
import no.maddin.oasbuddy.core.model.Servers;
import no.maddin.oasbuddy.core.model.Tags;
import no.maddin.oasbuddy.core.model.Webhooks;

import java.util.Optional;

/**
 * Facade over an OpenAPI document tree. The tree (a Jackson {@link ObjectNode}) is the
 * single source of truth; this class and the types in {@code no.maddin.oasbuddy.core.model} only
 * provide typed read/write access to it, so edits always round-trip back to the original
 * key order.
 */
public final class OasDocument {

    public static final String PATHS = "paths";
    public static final String COMPONENTS = "components";
    private static final String OPENAPI = "openapi";

    private final ObjectNode root;
    private DocumentFormat format;

    private OasDocument(ObjectNode root, DocumentFormat format) {
        this.root = root;
        this.format = format;
    }

    private static final String SELF = "$self";

    public static OasDocument wrap(ObjectNode root, DocumentFormat format) {
        return new OasDocument(root, format);
    }

    /** A new OAS 3.0 document. */
    public static OasDocument newDocument(DocumentFormat format) {
        return newDocument(format, OasVersion.V3_0);
    }

    /** A new, minimal document of the given version. */
    public static OasDocument newDocument(DocumentFormat format, OasVersion version) {
        ObjectNode root = JsonNodeFactory.instance.objectNode();
        root.put(version.key(), version.newDocumentVersion());
        ObjectNode info = JsonNodes.objectChild(root, "info");
        info.put("title", "New API");
        info.put("version", "0.1.0");
        JsonNodes.objectChild(root, PATHS);
        return new OasDocument(root, format);
    }

    public ObjectNode getRoot() {
        return root;
    }

    public DocumentFormat getFormat() {
        return format;
    }

    /**
     * The serialization this document is written in. It is set from the file extension on read, and
     * again by {@link DocumentWriter#write(OasDocument, java.nio.file.Path)} when the target path
     * names a format — so saving a JSON document as {@code .yaml} converts it, and every later save
     * to that file keeps writing YAML.
     */
    public void setFormat(DocumentFormat format) {
        this.format = format;
    }

    /**
     * The OAS version this document declares, or empty when it declares none this editor knows.
     * Reading never touches the version key; see {@link OasVersion#detect}.
     */
    public Optional<OasVersion> getVersion() {
        return OasVersion.detect(root);
    }

    /**
     * The document's own URI, the base for its relative references (OAS 3.2). {@code null} when
     * absent.
     */
    public String getSelf() {
        return JsonNodes.text(root, SELF);
    }

    /**
     * Sets {@code $self}; {@code null} removes it. A new one goes right after {@code openapi}, where a
     * 3.2 document puts it, not at the end of the root.
     */
    public void setSelf(String self) {
        if (self == null) {
            root.remove(SELF);
        } else if (root.has(SELF)) {
            root.put(SELF, self);
        } else {
            JsonNodes.setAfter(root, "openapi", SELF, root.textNode(self));
        }
    }

    public String getOpenApiVersion() {
        return JsonNodes.text(root, OPENAPI);
    }

    public void setOpenApiVersion(String version) {
        JsonNodes.setText(root, OPENAPI, version);
    }

    public Info getInfo() {
        return new Info(JsonNodes.objectChild(root, "info"));
    }

    /** The document-level servers. Reading never adds the key; see {@link Servers}. */
    public Servers getServers() {
        return new Servers(root);
    }

    /** The document-wide default security, which operations inherit unless they override it. */
    public SecurityRequirements getSecurity() {
        return new SecurityRequirements(root);
    }

    public ExternalDocs getExternalDocs() {
        return new ExternalDocs(root);
    }

    public Paths getPaths() {
        return new Paths(JsonNodes.objectChild(root, PATHS));
    }

    /** The root {@code tags} array: the tags this document defines. See {@link Tags}. */
    public Tags getTags() {
        return new Tags(root);
    }

    /** OAS 3.1's root {@code webhooks}. Reading never adds the key; see {@link Webhooks}. */
    public Webhooks getWebhooks() {
        return new Webhooks(root);
    }

    /**
     * The components section, resolved lazily: it is added to the document only if something is
     * actually written to it. See {@link LazyObjectNode}.
     */
    public Components getComponents() {
        return new Components(LazyObjectNode.of(root, COMPONENTS));
    }
}
