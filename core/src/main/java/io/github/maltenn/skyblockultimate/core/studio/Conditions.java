package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.core.studio.Names.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** Up to {@link #MOST} comparisons that must all be true, or of which one is enough. */
record Conditions(List<Condition> parts, boolean any) {
    static final int MOST = 4;

    Conditions {
        parts = List.copyOf(parts);
    }

    static Conditions blank() {
        return new Conditions(List.of(Condition.blank()), false);
    }

    /** What a condition compares, or empty when it mixes "and" with "or" or says anything else. */
    static Optional<Conditions> read(String source, Function<String, Kind> kinds) {
        var pieces = new ArrayList<String>();
        Boolean any = null;
        boolean quoted = false;
        int from = 0;
        for (int i = 0; i < source.length(); i++) {
            char c = source.charAt(i);
            if (quoted && c == '\\') {
                i++;
            } else if (c == '"') {
                quoted = !quoted;
            } else if (!quoted && (word(source, i, "and") || word(source, i, "or"))) {
                boolean or = c == 'o';
                if (any != null && any != or) return Optional.empty();
                any = or;
                pieces.add(source.substring(from, i));
                i += or ? 1 : 2;
                from = i + 1;
            }
        }
        pieces.add(source.substring(from));
        if (pieces.size() > MOST) return Optional.empty();
        var parts = new ArrayList<Condition>();
        for (String piece : pieces) {
            var part = Condition.read(piece, kinds);
            if (part.isEmpty()) return Optional.empty();
            parts.add(part.get());
        }
        return Optional.of(new Conditions(parts, any != null && any));
    }

    private static boolean word(String source, int at, String word) {
        return source.startsWith(word, at) && (at == 0 || !named(source.charAt(at - 1)))
                && (at + word.length() == source.length() || !named(source.charAt(at + word.length())));
    }

    private static boolean named(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '.';
    }

    Conditions with(int at, Condition part) {
        var next = new ArrayList<>(parts);
        next.set(at, part);
        return new Conditions(next, any);
    }

    Conditions add() {
        var next = new ArrayList<>(parts);
        next.add(Condition.blank());
        return new Conditions(next, any);
    }

    Conditions without(int at) {
        var next = new ArrayList<>(parts);
        next.remove(at);
        return new Conditions(next, any);
    }

    Conditions any(boolean next) {
        return new Conditions(parts, next);
    }

    String source() {
        return String.join(any ? " or " : " and ", parts.stream().map(Condition::source).toList());
    }

    /** Why it cannot be saved yet, or empty. */
    String problem() {
        return parts.stream().map(Condition::problem).filter(p -> !p.isEmpty()).findFirst().orElse("");
    }
}
