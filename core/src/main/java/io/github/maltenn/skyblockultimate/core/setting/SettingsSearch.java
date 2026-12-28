package io.github.maltenn.skyblockultimate.core.setting;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Finds settings by the words a player would use (docs/settings-search.md): names first, then the
 * search words kept with them, ids, choices and descriptions. Words that mean the same (hp and
 * health) find each other, endings and small typos do not matter, and filler ("how do I turn off")
 * is dropped.
 */
final class SettingsSearch {
    private static final Set<String> FILLER = Set.of(("a an the to of my for in on off and or how do does did i im is are am be "
            + "it its me we you they when where what which who why with there this that these have has had from by at as "
            + "turn disable enable hide show stop make making remove change set get got getting rid keep keeps saying "
            + "say says tell can cant dont not no too many much long so all every setting settings option options mod sbu "
            + "feature while screen way next into ive").split(" "));
    /** What other mods and players call any feature. It helps when it fits and does not matter when it does not. */
    private static final Set<String> GENERIC = Set.of(("display overlay helper solver tracker counter viewer custom gui "
            + "info indicator").split(" "));
    private static final Set<String> CHANGED = Set.of("changed", "modified");
    private static final Set<String> PRESETS = Set.of("preset", "presets", "minimal", "balanced", "everything", "crowded");
    private static final int NAME = 10;
    private static final int WORDS = 8;
    private static final int ID = 4;
    private static final int CHOICE = 3;
    private static final int TEXT = 2;
    /** The least {@link #score} of a word in a name, a search word or an id. */
    static final int STRONG = 4 * ID;

    /** How freely words are compared; filler only counts when there is nothing else. */
    enum Mode {
        /** Every word must be found. */
        ALL,
        /** One word of three or more may be missing. */
        BUT_ONE,
        /** Every word, and it may have a typo. */
        TYPOS,
        /** One word is enough, spelled right. */
        ANY
    }

    /** The searchable text of one row, split into words once. */
    record Text(List<String> name, List<String> words, List<String> id, List<String> choices, List<String> line) {
        static Text of(String name, String words, String id, String choices, String line) {
            return new Text(split(name), split(words), split(id), split(choices), split(line));
        }
    }

    /** A word of the query with everything that means the same. */
    record Term(List<String> forms, boolean generic) {
    }

    private final Map<String, Set<String>> same = new HashMap<>();

    /** @param sameWords groups of words that mean the same, separated by {@code ;} */
    SettingsSearch(String sameWords) {
        for (String group : sameWords.split(";")) {
            List<String> members = split(group);
            for (String member : members) {
                same.computeIfAbsent(stem(member), k -> new LinkedHashSet<>()).addAll(members);
            }
        }
    }

    /** The query's words, without filler ("how do I turn off") unless it is all there is. */
    static List<String> telling(String query) {
        List<String> words = split(query);
        return FILLER.containsAll(words) ? words : words.stream().filter(w -> !FILLER.contains(w)).toList();
    }

    /** Whether the player asks for what they changed ("changed", "what have I changed") and not for a feature. */
    static boolean asksForChanges(String query) {
        List<String> all = split(query);
        List<String> words = telling(query);
        return words.size() == 1 && CHANGED.contains(words.getFirst())
                || FILLER.containsAll(all) && all.containsAll(List.of("i", "change"));
    }

    /** Whether the player looks for the choice of a preset. */
    static boolean asksForPresets(String query) {
        return telling(query).stream().anyMatch(PRESETS::contains);
    }

    /** {@link #telling The query's words} with everything that means the same. */
    List<Term> terms(String query) {
        List<Term> out = new ArrayList<>();
        for (String word : telling(query)) {
            Set<String> forms = new LinkedHashSet<>();
            forms.add(stem(word));
            same.getOrDefault(stem(word), Set.of()).forEach(w -> forms.add(stem(w)));
            out.add(new Term(List.copyOf(forms), GENERIC.contains(word)));
        }
        // "Solver" alone is a question like any other.
        return out.stream().allMatch(Term::generic) ? out.stream().map(t -> new Term(t.forms(), false)).toList() : out;
    }

    /** How well one word fits a row, 0 when it does not. */
    static int score(Text text, Term term, boolean typos) {
        int best = 0;
        for (int i = 0; i < term.forms().size(); i++) {
            String form = term.forms().get(i);
            int score = Math.max(field(text.name(), form, NAME, typos), field(text.words(), form, WORDS, typos));
            score = Math.max(score, field(text.id(), form, ID, false));
            score = Math.max(score, field(text.choices(), form, CHOICE, false));
            score = Math.max(score, field(text.line(), form, TEXT, false));
            // The player's own word beats one that only means the same.
            best = Math.max(best, score * 4 - (i > 0 ? score * 3 / 2 : 0));
        }
        return best;
    }

    /**
     * The longest run of the query's words, filler included, that stands in the name or the search words: 0 or at
     * least 2. "Boss bar" is one thing, and "what room am I in" says more than "room".
     */
    static int phrase(Text text, List<String> query) {
        int run = Math.max(run(text.name(), query), run(text.words(), query));
        return run < 2 ? 0 : run;
    }

    private static int run(List<String> words, List<String> query) {
        int best = 0;
        for (int i = 0; i < words.size(); i++) {
            for (int j = 0; j < query.size() - best; j++) {
                int n = 0;
                while (i + n < words.size() && j + n < query.size()
                        && stem(words.get(i + n)).equals(stem(query.get(j + n)))) {
                    n++;
                }
                best = Math.max(best, n);
            }
        }
        return best;
    }

    private static int field(List<String> words, String form, int weight, boolean typos) {
        int best = 0;
        for (String word : words) {
            if (word.equals(form) || stem(word).equals(form)) {
                return weight;
            }
            if (word.startsWith(form)) {
                best = Math.max(best, Math.max(1, weight * 3 / 4));
            } else if (form.length() >= 3 && weight > TEXT && stem(word).contains(form)) {
                best = Math.max(best, Math.max(1, weight / 2));
            } else if (typos && (close(word, form) || close(stem(word), form))) {
                best = Math.max(best, Math.max(1, weight / 2));
            }
        }
        return best;
    }

    static List<String> split(String text) {
        return Arrays.stream(text.toLowerCase(Locale.ROOT).replace("'", "").replace("’", "").split("[^\\p{L}\\p{N}+%]+"))
                .filter(w -> !w.isEmpty()).toList();
    }

    /** The word without a common ending: {@code alerts} and {@code highlighting} find alert and highlight. */
    static String stem(String word) {
        int n = word.length();
        if (n > 5 && word.endsWith("ing")) {
            return word.substring(0, n - 3);
        }
        if (n > 4 && word.endsWith("ies")) {
            return word.substring(0, n - 3) + "y";
        }
        return n > 3 && word.endsWith("s") && !word.endsWith("ss") ? word.substring(0, n - 1) : word;
    }

    /** One slip in a word of 4 letters or more, two from 8: a wrong, missing, extra or swapped letter. */
    static boolean close(String a, String b) {
        int shorter = Math.min(a.length(), b.length());
        int allowed = shorter >= 8 ? 2 : shorter >= 4 ? 1 : 0;
        if (allowed == 0 || Math.abs(a.length() - b.length()) > allowed) {
            return false;
        }
        int[][] d = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) {
            for (int j = 0; j <= b.length(); j++) {
                if (i == 0 || j == 0) {
                    d[i][j] = i + j;
                    continue;
                }
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j], d[i][j - 1]) + 1, d[i - 1][j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
                }
            }
        }
        return d[a.length()][b.length()] <= allowed;
    }
}
