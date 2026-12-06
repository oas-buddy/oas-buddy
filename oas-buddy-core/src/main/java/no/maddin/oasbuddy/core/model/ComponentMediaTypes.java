package no.maddin.oasbuddy.core.model;

import no.maddin.oasbuddy.core.document.LazyObjectNode;

/**
 * The named map at {@code components.mediaTypes} (OAS 3.2): media type objects defined once and
 * referenced from a request body's or response's {@code content}.
 */
public final class ComponentMediaTypes extends ComponentSection<MediaType> {

    /** The {@code components} field these live in, as {@link ComponentReferences} names it. */
    public static final String SECTION = "mediaTypes";

    public ComponentMediaTypes(LazyObjectNode node) {
        super(node, MediaType::new);
    }
}
