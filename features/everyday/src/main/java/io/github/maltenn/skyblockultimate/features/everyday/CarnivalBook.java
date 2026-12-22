package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.*;

final class CarnivalBook {
    final CarnivalGoals goals = new CarnivalGoals();
    final Map<CarnivalGame, Long> best = new EnumMap<>(CarnivalGame.class);
    long claimed = -1, reminded = -1;

    /** SkyHanni CarnivalReminder, UNVERIFIED. 25 daily tickets reset at UTC midnight. */
    static long day(long millis) { return Math.floorDiv(millis, 86_400_000L); }

    boolean remind(long day) {
        if (claimed == day || reminded == day) return false;
        reminded = day;
        return true;
    }

    boolean finish(CarnivalGame game, long score) {
        goals.games.merge(game, 1, Integer::sum);
        if (score <= best.getOrDefault(game, 0L)) return false;
        best.put(game, score);
        return true;
    }

    // Versioned fixed order, one bit per goal in declaration order.
    String encode() {
        int mask = 0;
        for (var goal : goals.done) mask |= 1 << goal.ordinal();
        String data = "1:" + goals.year + ":" + mask + ":" + goals.read + ":" + claimed + ":" + reminded;
        for (var game : CarnivalGame.values()) {
            data += ":" + best.getOrDefault(game, 0L) + ":" + goals.games.getOrDefault(game, 0);
        }
        return data;
    }

    static CarnivalBook decode(String data) {
        var book = new CarnivalBook();
        var fields = data.split(":", -1);
        if (fields.length != 12 || !"1".equals(fields[0])) return book;
        try {
            book.goals.year = Integer.parseInt(fields[1]);
            int mask = Integer.parseInt(fields[2]);
            for (var g : CarnivalGoals.Goal.values()) if ((mask & (1 << g.ordinal())) != 0) book.goals.done.add(g);
            book.goals.read = Boolean.parseBoolean(fields[3]);
            book.claimed = Long.parseLong(fields[4]);
            book.reminded = Long.parseLong(fields[5]);
            int i = 6;
            for (var game : CarnivalGame.values()) {
                book.best.put(game, Long.parseLong(fields[i++]));
                book.goals.games.put(game, Integer.parseInt(fields[i++]));
            }
            return book.encode().equals(data) ? book : new CarnivalBook();
        } catch (NumberFormatException ignored) { return new CarnivalBook(); }
    }
}
