package no.maddin.oasbuddy.core.model;

import no.maddin.oasbuddy.core.document.JsonNodes;
import tools.jackson.databind.node.ObjectNode;

/**
 * An Encoding Object: how one part of a {@code multipart} or {@code application/x-www-form-urlencoded}
 * body is serialized — {@code contentType}, {@code headers}, and for form bodies {@code style},
 * {@code explode} and {@code allowReserved}, whose rules are a query parameter's
 * ({@link ParameterStyles}). From OAS 3.2 an encoding nests the same three encoding fields a media
 * type has ({@link #getEncodingParts()}).
 */
public final class Encoding {

    private static final String STYLE = "style";
    private static final String EXPLODE = "explode";
    private static final String ALLOW_RESERVED = "allowReserved";

    private final ObjectNode node;

    public Encoding(ObjectNode node) {
        this.node = node;
    }

    ObjectNode node() {
        return node;
    }

    /** Whether there is nothing to lose: no field at all. */
    public boolean isEmpty() {
        return node.isEmpty();
    }

    public String getContentType() {
        return JsonNodes.text(node, "contentType");
    }

    /** {@code null} removes it. */
    public void setContentType(String contentType) {
        JsonNodes.setText(node, "contentType", contentType);
    }

    /** The written {@code style}; {@code null} when absent, meaning {@code form}. */
    public String getStyle() {
        return JsonNodes.text(node, STYLE);
    }

    public void setStyle(String style) {
        JsonNodes.setText(node, STYLE, style);
    }

    /** The written {@code explode}; {@code null} when absent, meaning the style's default. */
    public Boolean getExplode() {
        return JsonNodes.bool(node, EXPLODE);
    }

    /** {@code null} removes the key. */
    public void setExplode(Boolean explode) {
        JsonNodes.setBool(node, EXPLODE, explode);
    }

    public boolean isAllowReserved() {
        return Boolean.TRUE.equals(JsonNodes.bool(node, ALLOW_RESERVED));
    }

    /** Only {@code true} is written; false removes the key. */
    public void setAllowReserved(boolean allowReserved) {
        JsonNodes.setBool(node, ALLOW_RESERVED, allowReserved ? Boolean.TRUE : null);
    }

    /** The part's {@code headers}, each inline or a reference to {@code components.headers}. */
    public ResponseHeaders getHeaders() {
        return new ResponseHeaders(node);
    }

    /** OAS 3.2: the nested {@code encoding}, {@code itemEncoding} and {@code prefixEncoding}. */
    public EncodingParts getEncodingParts() {
        return new EncodingParts(node);
    }
}
