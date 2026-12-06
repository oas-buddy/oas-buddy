package no.maddin.oasbuddy.core.model;

import no.maddin.oasbuddy.core.document.OasVersion;

import java.util.List;

/**
 * The single statement of which {@code style} a parameter may use for each {@code in}, what a
 * missing {@code style} means, and what {@code explode} defaults to — the same job {@link Constraint}
 * does for schema keywords. The editor and anything that checks a document both read it.
 *
 * <p>OAS 3.0: path takes {@code matrix}/{@code label}/{@code simple} (default {@code simple}), query
 * takes {@code form}/{@code spaceDelimited}/{@code pipeDelimited}/{@code deepObject} (default
 * {@code form}), header only {@code simple}, cookie only {@code form}. {@code explode} defaults to
 * {@code true} for {@code form} and {@code false} for everything else. {@code allowReserved} and
 * {@code allowEmptyValue} exist only for query parameters.
 *
 * <p>OAS 3.2 adds the cookie style {@code cookie} and allows {@code allowReserved} wherever a
 * parameter uses a schema; {@code allowEmptyValue} stays a query parameter's. It also adds the
 * location {@code querystring}: the whole query string as one parameter, described by
 * {@code content}, so no style applies to it.
 */
public final class ParameterStyles {

    private static final String SIMPLE = "simple";
    private static final String FORM = "form";
    private static final String QUERY = "query";
    private static final String COOKIE = "cookie";

    /** The OAS 3.2 location for the whole query string. */
    public static final String QUERYSTRING = "querystring";

    /** The media type a {@code querystring} parameter's {@code content} starts with: a query string's own. */
    public static final String QUERYSTRING_MEDIA_TYPE = "application/x-www-form-urlencoded";

    private ParameterStyles() {
    }

    /** The locations a parameter may have in a document of the given version, in the editor's order. */
    public static List<String> locations(OasVersion version) {
        return version.isAtLeast(OasVersion.V3_2)
                ? List.of(QUERY, "path", "header", COOKIE, QUERYSTRING)
                : List.of(QUERY, "path", "header", COOKIE);
    }

    /**
     * The styles valid for a location in a document of the given version; empty for a location this
     * class does not know.
     */
    public static List<String> validFor(String in, OasVersion version) {
        if (in == null) {
            return List.of();
        }
        return switch (in) {
            case "path" -> List.of("matrix", "label", SIMPLE);
            case QUERY -> List.of(FORM, "spaceDelimited", "pipeDelimited", "deepObject");
            case "header" -> List.of(SIMPLE);
            case COOKIE -> version.isAtLeast(OasVersion.V3_2) ? List.of(FORM, COOKIE) : List.of(FORM);
            default -> List.of();
        };
    }

    /** What an absent {@code style} means for a location, or {@code null} for an unknown one. */
    public static String defaultFor(String in) {
        List<String> valid = validFor(in, OasVersion.V3_0);
        if (valid.isEmpty()) {
            return null;
        }
        return "path".equals(in) || "header".equals(in) ? SIMPLE : FORM;
    }

    /** What an absent {@code explode} means for a style: {@code true} only for {@code form}. */
    public static boolean defaultExplode(String style) {
        return FORM.equals(style);
    }

    /** Whether a parameter in this location may set {@code allowReserved}: only in the query before 3.2. */
    public static boolean allowsReserved(String in, OasVersion version) {
        return version.isAtLeast(OasVersion.V3_2) ? !validFor(in, version).isEmpty() : QUERY.equals(in);
    }

    /** {@code allowEmptyValue} exists only for query parameters, in every version. */
    public static boolean allowsEmptyValue(String in) {
        return QUERY.equals(in);
    }
}
