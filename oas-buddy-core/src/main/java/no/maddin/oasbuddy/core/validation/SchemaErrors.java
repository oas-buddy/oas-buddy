package no.maddin.oasbuddy.core.validation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Picks, out of everything the JSON-Schema validator reports, the errors that say what is wrong.
 *
 * <p>Raw output is mostly noise for a person: one {@code in: body} produced eight messages against
 * the 3.0 schema. The rules below were derived from the validator's real output on typical mistakes,
 * not from the JSON Schema specification, and {@code SchemaValidationTest} pins each of them:
 * <ol>
 *   <li>A failed {@code oneOf}/{@code anyOf}/{@code allOf} is reported once for itself and again for
 *       each branch. The summary is dropped — unless it is a {@code oneOf} with nothing else reported
 *       at or below its place, which is how it says that more than one branch matched.</li>
 *   <li>A failed {@code if} only decides between {@code then} and {@code else}; it is not an error.</li>
 *   <li>Of the branches of a {@code oneOf}/{@code anyOf}, only the one that came closest is kept — the
 *       one whose errors reach deepest into the document, then the one with the fewest. A branch
 *       whose only complaint is a missing {@code $ref} — the "or a Reference Object" every 3.0 object
 *       offers — comes last, since nobody meant to write a reference without one. Where several tie
 *       and each has a single "not one of the allowed values" or "required field missing" for the
 *       same place, all are kept as alternatives, so the message can name every way out.</li>
 *   <li>In 3.1 and 3.2, {@code unevaluatedProperties: false} also fails for a field that is perfectly
 *       valid, merely because something inside it, or a sibling the schema branches on, failed first.
 *       Such a "not allowed here" is dropped when there is an error below it, a different error at
 *       the same place, or an error on a sibling property of the same schema object.</li>
 *   <li>Duplicate root tags are left to {@code TagCheck}, which names the tag; the 3.0 schema only
 *       catches entries that are identical as a whole.</li>
 * </ol>
 */
final class SchemaErrors {

    private static final Set<String> COMBINATORS = Set.of("oneOf", "anyOf");
    private static final Set<String> SUMMARIES = Set.of("oneOf", "anyOf", "allOf");
    private static final Set<String> NAME_HOLDERS =
            Set.of("properties", "patternProperties", "$defs", "definitions", "dependentSchemas");
    private static final Set<String> ALTERNATIVE_KINDS = Set.of("enum", "required");

    private SchemaErrors() {
    }

    static List<SchemaError> select(List<SchemaError> raw) {
        List<SchemaError> relevant = raw.stream()
                .filter(error -> !isCondition(error) && !isDuplicateTagReport(error))
                .toList();
        List<SchemaError> errors = relevant.stream()
                .filter(error -> !isExplainedSummary(error, relevant))
                .toList();
        List<SchemaError> chosen = chooseBranches(errors, 0);
        List<SchemaError> kept = new ArrayList<>();
        for (SchemaError error : chosen) {
            if (!error.isFalseSchema() || !isConsequential(error, chosen)) {
                kept.add(error);
            }
        }
        return List.copyOf(new LinkedHashSet<>(kept));
    }

    /**
     * A combinator's own error, when its branches report what went wrong themselves. That is always
     * so for {@code allOf} and {@code anyOf}. A {@code oneOf} with nothing reported at or below its
     * place failed because more than one branch matched, and is kept. (Keyword locations restart at
     * each {@code $dynamicRef} of the 3.1/3.2 dialect, so "below" is judged by the document location.)
     */
    private static boolean isExplainedSummary(SchemaError error, List<SchemaError> all) {
        if (!SUMMARIES.contains(error.kind()) || !isKeyword(error.keyword(), error.keyword().size() - 1)) {
            return false;
        }
        return !"oneOf".equals(error.kind()) || all.stream().anyMatch(other -> other != error
                && !other.isFalseSchema() && (other.instance().equals(error.instance()) || error.isAbove(other)));
    }

    private static boolean isCondition(SchemaError error) {
        List<String> keyword = error.keyword();
        for (int i = 0; i < keyword.size(); i++) {
            if ("if".equals(keyword.get(i)) && isKeyword(keyword, i)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isDuplicateTagReport(SchemaError error) {
        return "/tags".equals(error.instance()) && "uniqueItems".equals(error.kind());
    }

    /** A token is a keyword unless it names a property, a definition or a pattern. */
    private static boolean isKeyword(List<String> keyword, int index) {
        return index <= 0 || !NAME_HOLDERS.contains(keyword.get(index - 1));
    }

    /** Index of the first {@code oneOf}/{@code anyOf} branch token at or after {@code from}, or -1. */
    private static int combinatorAt(List<String> keyword, int from) {
        for (int i = from; i < keyword.size() - 1; i++) {
            if (COMBINATORS.contains(keyword.get(i)) && isKeyword(keyword, i) && isIndex(keyword.get(i + 1))) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isIndex(String token) {
        return !token.isEmpty() && token.chars().allMatch(Character::isDigit);
    }

    private static List<SchemaError> chooseBranches(List<SchemaError> errors, int from) {
        List<SchemaError> result = new ArrayList<>();
        Map<String, List<SchemaError>> groups = new LinkedHashMap<>();
        Map<String, Integer> groupIndex = new LinkedHashMap<>();
        for (SchemaError error : errors) {
            int at = combinatorAt(error.keyword(), from);
            if (at < 0) {
                result.add(error);
            } else {
                String prefix = String.join("/", error.keyword().subList(0, at + 1));
                groups.computeIfAbsent(prefix, key -> new ArrayList<>()).add(error);
                groupIndex.put(prefix, at);
            }
        }
        for (Map.Entry<String, List<SchemaError>> group : groups.entrySet()) {
            int at = groupIndex.get(group.getKey());
            result.addAll(chooseBranches(bestBranch(group.getValue(), at + 1), at + 2));
        }
        return result;
    }

    private static List<SchemaError> bestBranch(List<SchemaError> errors, int branchToken) {
        Map<String, List<SchemaError>> branches = new LinkedHashMap<>();
        for (SchemaError error : errors) {
            branches.computeIfAbsent(error.keyword().get(branchToken), key -> new ArrayList<>()).add(error);
        }
        Comparator<List<SchemaError>> deepest = Comparator
                .comparing(SchemaErrors::onlyWantsReference)
                .thenComparingInt((List<SchemaError> branch) -> -maxDepth(branch));
        Comparator<List<SchemaError>> closest = deepest.thenComparingInt(List::size);
        List<List<SchemaError>> ranked = branches.values().stream().sorted(closest).toList();
        List<SchemaError> best = ranked.getFirst();
        List<List<SchemaError>> equallyDeep = ranked.stream().filter(branch -> deepest.compare(branch, best) == 0).toList();
        List<SchemaError> sharedEnum = enumsAtOnePlace(equallyDeep);
        if (equallyDeep.size() > 1 && !sharedEnum.isEmpty()) {
            return sharedEnum;
        }
        List<List<SchemaError>> tied = ranked.stream().filter(branch -> closest.compare(branch, best) == 0).toList();
        if (tied.size() > 1 && tied.stream().allMatch(branch -> isSingleAlternative(branch, best.getFirst()))) {
            return tied.stream().map(branch -> branch.getFirst().asAlternative()).toList();
        }
        return best;
    }

    /**
     * When every branch fails on the value of the same field — the parameter whose {@code in} matches
     * none of path, query, header and cookie — that is the mistake, whatever else one branch wants
     * besides. Returns those enum errors, or nothing when the branches do not agree on one.
     */
    private static List<SchemaError> enumsAtOnePlace(List<List<SchemaError>> branches) {
        List<SchemaError> enums = new ArrayList<>();
        String instance = null;
        for (List<SchemaError> branch : branches) {
            SchemaError found = branch.stream().filter(e -> "enum".equals(e.kind()))
                    .findFirst().orElse(null);
            if (found == null || instance != null && !instance.equals(found.instance())) {
                return List.of();
            }
            instance = found.instance();
            enums.add(found.asAlternative());
        }
        return enums;
    }

    private static int maxDepth(List<SchemaError> branch) {
        return branch.stream().mapToInt(SchemaError::depth).max().orElse(0);
    }

    private static boolean onlyWantsReference(List<SchemaError> branch) {
        return branch.size() == 1 && "required".equals(branch.getFirst().kind())
                && branch.getFirst().text().contains("'$ref'");
    }

    private static boolean isSingleAlternative(List<SchemaError> branch, SchemaError first) {
        SchemaError error = branch.getFirst();
        return branch.size() == 1 && ALTERNATIVE_KINDS.contains(error.kind())
                && error.kind().equals(first.kind()) && error.instance().equals(first.instance());
    }

    private static boolean isConsequential(SchemaError error, List<SchemaError> all) {
        String owner = ownerSchema(error.absoluteKeyword());
        for (SchemaError other : all) {
            if (other == error) {
                continue;
            }
            if (error.isAbove(other)
                    || other.instance().equals(error.instance()) && !other.isFalseSchema()
                    || !other.isFalseSchema() && isSiblingProperty(owner, other.absoluteKeyword())) {
                return true;
            }
        }
        return false;
    }

    /** {@code …#/$defs/info/unevaluatedProperties/false} → {@code …#/$defs/info}. */
    private static String ownerSchema(String absoluteKeyword) {
        int end = absoluteKeyword.length();
        for (int i = 0; i < 2 && end > 0; i++) {
            end = absoluteKeyword.lastIndexOf('/', end - 1);
        }
        return end < 0 ? absoluteKeyword : absoluteKeyword.substring(0, end);
    }

    private static boolean isSiblingProperty(String owner, String absoluteKeyword) {
        return absoluteKeyword.startsWith(owner + "/properties/")
                || absoluteKeyword.startsWith(owner + "/patternProperties/");
    }
}
