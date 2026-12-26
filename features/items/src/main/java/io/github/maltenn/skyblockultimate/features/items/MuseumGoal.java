package io.github.maltenn.skyblockultimate.features.items;

import java.util.List;

record MuseumGoal(String name, long left) {
    private record Unlock(int milestone, String name) {}

    // docs/game/guides/museum.md, Milestones. Skip the Bits/interest-only steps.
    private static final List<Unlock> UNLOCKS = List.of(
            new Unlock(3, "Deluxe Bank"),
            new Unlock(5, "/warp museum"),
            new Unlock(6, "Super Deluxe Bank"),
            new Unlock(8, "The Hex"),
            new Unlock(10, "Premier Bank and Shen's Auction"),
            new Unlock(12, "Collecting Top Hat emblem"),
            new Unlock(14, "Luxurious Bank"),
            new Unlock(18, "Palatial Bank"),
            new Unlock(20, "Shen's Special"),
            new Unlock(24, "Golden Collecting Top Hat emblem"));

    static MuseumGoal next(MuseumBook book) {
        if (book.xp == null || book.xpTotal == null) return null;
        long last = book.xpTotal / 100;
        if (book.xp >= last * 100) return null;
        for (var unlock : UNLOCKS) {
            if (unlock.milestone > last) break;
            long remaining = unlock.milestone * 100L - book.xp;
            if (remaining > 0) return new MuseumGoal(unlock.name, remaining);
        }
        return new MuseumGoal("Milestone " + last, last * 100 - book.xp);
    }

    /** Shortest prefix of the displayed ranking. Never quote a wholly unknown cost. */
    String line(List<MuseumRanking.Row> rows) {
        String target = name + " in " + left + " XP";
        long needed = left;
        int count = 0;
        double cost = 0;
        boolean missing = false;
        for (var row : rows) {
            if (row.entry().special() || row.entry().xp() <= 0) continue;
            count++;
            if (Double.isFinite(row.price())) cost += row.price();
            else missing = true;
            needed -= row.entry().xp();
            if (needed <= 0) {
                if (missing && cost == 0) return target;
                return target + " · " + count + (count == 1 ? " donation" : " donations")
                        + (cost > 0 ? ", " + Format.shortNumber(cost) + (missing ? "+" : "") : "");
            }
        }
        return target;
    }
}
