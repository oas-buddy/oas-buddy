package no.maddin.oasbuddy.core.model;

import no.maddin.oasbuddy.core.document.LazyObjectNode;

import java.util.Collection;

/** The named map at {@code components.securitySchemes}. */
public final class SecuritySchemes extends ComponentSection<SecurityScheme> {

    /** The {@code components} field these live in, as {@link ComponentReferences} names it. */
    public static final String SECTION = "securitySchemes";

    public SecuritySchemes(LazyObjectNode node) {
        super(node, SecurityScheme::new);
    }

    public SecurityScheme getScheme(String name) {
        return get(name);
    }

    public SecurityScheme addScheme(String name) {
        return add(name);
    }

    public void removeScheme(String name) {
        remove(name);
    }

    /** {@link #resolve(String, Collection)} against this document's schemes. */
    public String resolve(String requirementKey) {
        return resolve(requirementKey, names());
    }

    /**
     * Which declared scheme a Security Requirement's key names, or {@code null} when it names none
     * here. OAS 3.2 lets the key be a scheme's URI instead of its name, and its rule is: a key that
     * is a component name <em>is</em> that component, whatever it looks like; any other key is a URI.
     * Only a URI into this document's own components ({@code #/components/securitySchemes/ApiKey},
     * JSON-pointer escaped) can be followed here; any other URI ({@code ./foo}, another document)
     * gives {@code null}, as does a plain name nothing declares.
     */
    public static String resolve(String requirementKey, Collection<String> declared) {
        if (requirementKey == null) {
            return null;
        }
        if (declared.contains(requirementKey)) {
            return requirementKey;
        }
        String token = localToken(requirementKey);
        if (token == null) {
            return null;
        }
        String name = token.replace("~1", "/").replace("~0", "~");
        return declared.contains(name) ? name : null;
    }

    /** Whether the key is a URI into this document's security schemes, resolving or not. */
    public static boolean isLocalReference(String requirementKey) {
        return localToken(requirementKey) != null;
    }

    private static String localToken(String requirementKey) {
        String name = ComponentReferences.nameOf(SECTION, requirementKey);
        return name == null || name.isEmpty() || name.contains("/") ? null : name;
    }
}
