package no.maddin.oasbuddy.core.model;

import tools.jackson.databind.node.ObjectNode;

import java.util.List;

/**
 * The {@code xml} of a Schema Object: {@code name}, {@code namespace}, {@code prefix}, the flags
 * {@code attribute} and {@code wrapped}, and from OAS 3.2 {@code nodeType}, which replaces the
 * two flags (3.2 deprecates them).
 *
 * <p>A read never adds the key, and clearing the last field removes it, as for {@code externalDocs}.
 */
public final class Xml extends OptionalObject {

    /** The values OAS 3.2 gives {@code nodeType}. */
    public static final List<String> NODE_TYPES = List.of("element", "attribute", "text", "cdata", "none");

    public Xml(ObjectNode parent) {
        super(parent, "xml");
    }

    public String getName() {
        return read("name");
    }

    public void setName(String name) {
        write("name", name);
    }

    public String getNamespace() {
        return read("namespace");
    }

    public void setNamespace(String namespace) {
        write("namespace", namespace);
    }

    public String getPrefix() {
        return read("prefix");
    }

    public void setPrefix(String prefix) {
        write("prefix", prefix);
    }

    public boolean isAttribute() {
        return readFlag("attribute");
    }

    public void setAttribute(boolean attribute) {
        writeFlag("attribute", attribute);
    }

    public boolean isWrapped() {
        return readFlag("wrapped");
    }

    public void setWrapped(boolean wrapped) {
        writeFlag("wrapped", wrapped);
    }

    /** OAS 3.2. {@code null} when absent. */
    public String getNodeType() {
        return read("nodeType");
    }

    public void setNodeType(String nodeType) {
        write("nodeType", nodeType);
    }
}
