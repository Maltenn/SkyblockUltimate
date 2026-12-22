package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.skyblock.*;
import java.util.*;

final class DojoBook {
    final Map<DojoTest, Long> best = new EnumMap<>(DojoTest.class);
    final Map<DojoTest, Long> menu = new EnumMap<>(DojoTest.class);
    final Map<DojoTest, String> displayedRanks = new EnumMap<>(DojoTest.class);
    boolean known;
    boolean pending;

    boolean record(DojoTest test, long score) {
        pending = known;
        Long old = best.putIfAbsent(test, score);
        if (old != null && old >= score) return false;
        best.put(test, score);
        return true;
    }

    long total() { return menu.values().stream().mapToLong(Long::longValue).sum(); }

    boolean read(Menu snapshot) {
        var seen = EnumSet.noneOf(DojoTest.class);
        var scores = new EnumMap<DojoTest, Long>(DojoTest.class);
        var ranks = new EnumMap<DojoTest, String>(DojoTest.class);
        for (var item : snapshot.items()) {
            var name = DojoPatterns.TEST_ITEM.compiled().matcher(item.name());
            if (!name.matches()) continue;
            var test = DojoTest.valueOf(name.group("test"));
            seen.add(test);
            for (String line : item.lore()) {
                var rank = DojoPatterns.RANK.compiled().matcher(line);
                if (rank.matches()) {
                    scores.put(test, DojoRun.number(rank.group("points")));
                    ranks.put(test, rank.group("rank"));
                }
            }
        }
        if (seen.size() != DojoTest.values().length) return false;
        menu.clear();
        menu.putAll(scores);
        displayedRanks.clear();
        displayedRanks.putAll(ranks);
        menu.forEach((test, score) -> best.merge(test, score, Math::max));
        known = true;
        return true;
    }

    String save() {
        var out = new StringJoiner(" ");
        out.add(known ? "1" : "0").add(pending ? "1" : "0");
        for (var scores : List.of(best, menu))
            for (var test : DojoTest.values()) out.add(Objects.toString(scores.get(test), "-"));
        return out.toString();
    }

    static DojoBook load(String label) {
        var book = new DojoBook();
        var in = new StringTokenizer(label);
        if (in.countTokens() != 16) return book;
        book.known = in.nextToken().equals("1");
        book.pending = in.nextToken().equals("1");
        try {
            for (var scores : List.of(book.best, book.menu))
                for (var test : DojoTest.values()) {
                    String token = in.nextToken();
                    if (!token.equals("-")) scores.put(test, Long.parseLong(token));
                }
            return book;
        } catch (NumberFormatException bad) {
            return new DojoBook();
        }
    }
}
