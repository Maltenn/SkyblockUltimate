package io.github.maltenn.skyblockultimate.core.text;

import io.github.maltenn.skyblockultimate.api.text.ColorCodes;
import io.github.maltenn.skyblockultimate.api.text.ColorCodes.Span;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Rule;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One surface. Cache offsets only, never styles, actions or components from another line. */
public final class RewriteIndex {
    public record Edit(int start, int end, String replacement, List<Span> spans) {}

    private final Map<Integer, List<Rule>> starts = new HashMap<>();
    private final Map<String, List<Span>> spans = new HashMap<>();
    private final LinkedHashMap<String, List<Edit>> memo = new LinkedHashMap<>(128, .75f, true);

    void add(Rule rule) {
        var bucket = starts.computeIfAbsent(fold(rule.find().codePointAt(0)), ignored -> new ArrayList<>());
        bucket.add(rule);
        spans.computeIfAbsent(rule.replace(), ColorCodes::parse);
        bucket.sort(Comparator.comparingInt((Rule r) -> r.find().length()).reversed());
    }

    List<Edit> edits(String line) {
        if (line.isEmpty() || line.length() > 4096) return List.of();
        var known = memo.get(line);
        if (known != null) return known;
        var edits = scan(line);
        if (memo.size() >= 128) memo.pollFirstEntry();
        memo.put(line, edits);
        return edits;
    }

    private List<Edit> scan(String line) {
        List<Edit> result = null;
        int size = line.length();
        outer: for (int i = 0; i < line.length();) {
            int cp = line.codePointAt(i);
            var candidates = starts.get(fold(cp));
            if (candidates != null) {
                for (Rule rule : candidates) {
                    int end = i + rule.find().length();
                    if (!line.regionMatches(!rule.matchCase(), i, rule.find(), 0, rule.find().length())) continue;
                    if (rule.whole() && ((i > 0 && word(line.codePointBefore(i)))
                            || (end < line.length() && word(line.codePointAt(end))))) continue;
                    size += rule.replace().length() - rule.find().length();
                    if (size > 8192) return List.of();
                    if (result == null) result = new ArrayList<>();
                    if (result.size() >= 256) return List.of();
                    result.add(new Edit(i, end, rule.replace(), spans.get(rule.replace())));
                    i = end;
                    continue outer;
                }
            }
            i += Character.charCount(cp);
        }
        return result == null ? List.of() : List.copyOf(result);
    }

    private static int fold(int cp) {
        return Character.toLowerCase(Character.toUpperCase(cp));
    }

    private static boolean word(int cp) {
        return Character.isLetterOrDigit(cp) || switch (Character.getType(cp)) {
            case Character.CONNECTOR_PUNCTUATION, Character.NON_SPACING_MARK,
                    Character.COMBINING_SPACING_MARK, Character.ENCLOSING_MARK -> true;
            default -> false;
        };
    }
}
