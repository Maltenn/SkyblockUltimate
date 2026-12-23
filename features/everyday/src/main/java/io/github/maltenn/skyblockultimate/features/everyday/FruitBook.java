package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.FruitBowlPatterns;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** The players asked on one profile, each with the profile name they gave, oldest first. */
final class FruitBook {
    static final int MAX = 300;
    /** Most lore lines read after the heading. */
    private static final int LINES = 20;
    /** Our own saved form, not game text. */
    private static final Pattern SAVED = Pattern.compile("([A-Za-z0-9_]{1,16}):([A-Za-z]{1,32})");

    private final Map<String, String> asked = new LinkedHashMap<>();

    /** The names a bowl still misses; empty when it is complete or its lore cannot be read. */
    static Set<String> missing(List<String> lore) {
        var names = new LinkedHashSet<String>();
        int at = 0;
        while (at < lore.size() && !FruitBowlPatterns.MISSING.compiled().matcher(lore.get(at).strip()).matches()) at++;
        for (int i = at + 1; i < lore.size() && i <= at + LINES; i++) {
            String line = lore.get(i).strip();
            var match = FruitBowlPatterns.NAMES.compiled().matcher(line);
            if (!match.matches()) break;
            for (String name : line.split(",")) names.add(name.strip());
            if (match.group("more") == null) break;
        }
        return names;
    }

    /** Asking someone again keeps the newest answer. */
    void ask(String player, String name) {
        asked.remove(player);
        asked.put(player, name);
        if (asked.size() > MAX) asked.remove(asked.keySet().iterator().next());
    }

    void addAll(FruitBook other) {
        other.asked.forEach(this::ask);
    }

    /** Whether this player was asked and has nothing this bowl still needs. */
    boolean done(String player, Set<String> missing) {
        String name = asked.get(player);
        return name != null && !missing.contains(name);
    }

    int size() {
        return asked.size();
    }

    String encode() {
        return asked.entrySet().stream().map(e -> e.getKey() + ":" + e.getValue()).collect(Collectors.joining(" "));
    }

    static FruitBook decode(String saved) {
        var book = new FruitBook();
        for (String part : saved.split(" ")) {
            var match = SAVED.matcher(part);
            if (match.matches()) book.ask(match.group(1), match.group(2));
        }
        return book;
    }

    /** The names in lines of about {@code width} letters. Past {@code most} lines the last ends in "+n". */
    static List<String> lines(List<String> names, int width, int most) {
        var lines = new ArrayList<String>();
        var line = new StringBuilder();
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            if (!line.isEmpty() && line.length() + 2 + name.length() > width) {
                if (lines.size() == most - 1) {
                    lines.add(line + " +" + (names.size() - i));
                    return lines;
                }
                lines.add(line.toString());
                line.setLength(0);
            }
            if (!line.isEmpty()) line.append(", ");
            line.append(name);
        }
        if (!line.isEmpty()) lines.add(line.toString());
        return lines;
    }
}
