package no.maddin.oasbuddy.core.validation;

import java.util.ArrayList;
import java.util.List;

/**
 * One error as the JSON-Schema validator reports it, before {@link SchemaErrors} picks the ones
 * worth showing.
 *
 * @param instance        JSON Pointer into the document ({@code /paths/~1pets/get})
 * @param keyword         the path through the schema that failed, as tokens ({@code properties},
 *                        {@code paths}, {@code $ref}, …, {@code required})
 * @param absoluteKeyword the same keyword as an absolute URI with the {@code $ref}s resolved
 *                        ({@code https://spec.openapis.org/oas/3.1/schema/2025-09-15#/$defs/info/required})
 * @param text            the validator's own wording
 * @param alternative     true when this is one of several equally close {@code oneOf}/{@code anyOf}
 *                        branches, any one of which would fix the document
 */
record SchemaError(String instance, List<String> keyword, String absoluteKeyword, String text, boolean alternative) {

    SchemaError(String instance, List<String> keyword, String absoluteKeyword, String text) {
        this(instance, keyword, absoluteKeyword, text, false);
    }

    SchemaError asAlternative() {
        return new SchemaError(instance, keyword, absoluteKeyword, text, true);
    }

    /** The keyword that failed: {@code required}, {@code enum}, {@code false} for a {@code false} schema, … */
    String kind() {
        return keyword.isEmpty() ? "" : keyword.getLast();
    }

    boolean isFalseSchema() {
        return "false".equals(kind());
    }

    /** How deep in the document the error sits: the number of pointer tokens. */
    int depth() {
        return instance.isEmpty() ? 0 : pointerTokens(instance).size();
    }

    /** True when {@code other} is strictly below this error's instance location. */
    boolean isAbove(SchemaError other) {
        return other.instance.startsWith(instance + "/");
    }

    static List<String> pointerTokens(String pointer) {
        List<String> tokens = new ArrayList<>();
        if (pointer.isEmpty()) {
            return tokens;
        }
        for (String token : pointer.substring(1).split("/", -1)) {
            tokens.add(token.replace("~1", "/").replace("~0", "~"));
        }
        return tokens;
    }
}
