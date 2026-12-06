package no.maddin.oasbuddy.core.model;

import tools.jackson.databind.node.ObjectNode;

import java.util.List;

/**
 * The {@code content} map of a request body or response: media type → {@link MediaType}, in
 * document order. From OAS 3.2 an entry may be a reference to {@code components.mediaTypes}
 * ({@link #referTo} / {@link #defineInline}, in place).
 *
 * <p>Takes the parent and reads lazily, so showing a response never grows a {@code content} it did
 * not have. Removing the last media type takes the {@code content} key out with it rather than
 * leaving a {@code content: {}} husk: for a response that is exactly the valid, content-less form
 * (a {@code 204}, say). A request body without {@code content} is not valid OAS 3.0 — {@code content}
 * is required there — and that is deliberately left for validation to report rather than kept as
 * an empty object that only looks more valid.
 */
public final class Content extends ReferableObjects<MediaType> {

    public Content(ObjectNode parent) {
        super(parent, "content", ComponentMediaTypes.SECTION, MediaType::new, MediaType::node);
    }

    /** Every media type, in document order; the same as {@link #names()}. */
    public List<String> mediaTypes() {
        return names();
    }
}
