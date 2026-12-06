package no.maddin.oasbuddy.core.document;

/**
 * A document that reads fine as YAML or JSON but is of a kind this editor does not open — a
 * Swagger 2.0 document (see {@link OasVersion#isSwagger20}). The message says what to do instead.
 */
public class UnsupportedDocumentException extends RuntimeException {

    public UnsupportedDocumentException(String message) {
        super(message);
    }
}
