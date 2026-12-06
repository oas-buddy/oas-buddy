package no.maddin.oasbuddy.core.model;

import tools.jackson.databind.node.ObjectNode;

/** An {@link OptionalObject} with a {@code url}: {@code externalDocs}, {@code contact}, {@code license}. */
abstract class UrlObject extends OptionalObject {

    UrlObject(ObjectNode parent, String field) {
        super(parent, field);
    }

    public String getUrl() {
        return read("url");
    }

    /** A blank or {@code null} value removes the field. */
    public void setUrl(String url) {
        write("url", url);
    }
}
