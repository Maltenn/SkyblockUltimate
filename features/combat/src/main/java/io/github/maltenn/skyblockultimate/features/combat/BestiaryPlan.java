package io.github.maltenn.skyblockultimate.features.combat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Function;

/**
 * The fewest kills to the next milestone that gives something, over the families whose page the player has opened. Also those
 * not met yet: they are the cheapest. Families of an event and rare finds are left out, since few kills say nothing there.
 *
 * @param tiers    tiers still missing to {@code goal}
 * @param exact    whether the menu said the number of tiers, not only the milestone
 * @param kills    the kills for all of them, or -1 when the known families do not reach that far
 */
record BestiaryPlan(int goal, String reward, int tiers, boolean exact, long kills, List<Stop> stops) {
    record Mob(String name, int tiers, long kills) {}

    /** One place, its cheapest mob first. */
    record Stop(String place, int tiers, long kills, List<Mob> mobs) {}

    record Row(String place, String name, String key, int[] goals, int tiers, boolean always) {}

    private static final List<String> RARITIES = List.of("Common", "Uncommon", "Rare", "Epic", "Legendary", "Mythic");
    /** The last milestone that gives SkyBlock XP. */
    private static final int LAST = 510;

    private static final class Table {
        static final List<Row> ROWS = load();
        /** Bat lives on the Private Island and in the Catacombs. */
        static final Set<String> TWICE = twice();

        private static List<Row> load() {
            var rows = new ArrayList<Row>();
            var brackets = new HashMap<String, int[]>();
            var stream = Objects.requireNonNull(BestiaryPlan.class.getResourceAsStream("/data/combat/bestiary.csv"));
            try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                for (String line; (line = reader.readLine()) != null;) {
                    if (line.startsWith("#") || line.startsWith("place,")) continue;
                    String[] cells = line.split(",", -1);
                    if (line.startsWith("=")) {
                        int[] goals = new int[cells.length - 1];
                        for (int i = 0; i < goals.length; i++) goals[i] = Integer.parseInt(cells[i + 1]);
                        brackets.put(cells[0].substring(1), goals);
                    } else rows.add(new Row(cells[0], cells[1], Family.key(cells[1]), brackets.get(cells[2]),
                            Integer.parseInt(cells[3]), cells[4].isEmpty()));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return List.copyOf(rows);
        }

        private static Set<String> twice() {
            var seen = new HashSet<String>();
            var twice = new HashSet<String>();
            for (Row row : ROWS) if (!seen.add(row.key())) twice.add(row.key());
            return Set.copyOf(twice);
        }
    }

    static List<Row> rows() {
        return Table.ROWS;
    }

    /**
     * The next milestone that gives more than Health: Grandma Wolf's upgrades at 5, 10, 15 and 20, and the +10 SkyBlock XP of
     * every tenth milestone from the first on. From docs/game/guides/bestiary.md.
     */
    static int goal(int milestone) {
        int step = milestone < 20 ? 5 : 10;
        return (milestone / step + 1) * step;
    }

    /** What a goal of {@link #goal} gives. The Codex gets its next rarity at every 50 up to 300, which are tenth milestones too. */
    static String reward(int goal) {
        String thing = goal <= 20 ? RARITIES.get(goal / 5) + " Grandma Wolf"
                : goal <= 300 && goal % 50 == 0 ? RARITIES.get(goal / 50 - 1) + " Codex" : "";
        if (goal % 10 != 0) return thing;
        return thing.isEmpty() ? "+10 SkyBlock XP" : thing + ", +10 SkyBlock XP";
    }

    /**
     * @param unlocked all tiers so far, when the menu said it
     * @param known    what we know of a family by its key, or null for one whose page was never opened
     */
    static BestiaryPlan of(int milestone, OptionalInt unlocked, Function<String, Family> known) {
        int goal = goal(milestone);
        if (goal > LAST) return null;
        // An older number of tiers than the milestone says less than the milestone.
        boolean exact = unlocked.isPresent() && unlocked.getAsInt() / 10 == milestone;
        int missing = goal * 10 - (exact ? unlocked.getAsInt() : milestone * 10);
        List<Row> rows = Table.ROWS;
        int size = rows.size();
        int[] start = new int[size];
        int[] tier = new int[size];
        int[] last = new int[size];
        long[] kills = new long[size];
        for (int i = 0; i < size; i++) {
            Row row = rows.get(i);
            Family family = row.always() ? known.apply(row.key()) : null;
            if (family == null || family.complete()
                    || Table.TWICE.contains(row.key()) && !family.area().equals(row.place())) continue;
            int at = family.tier().orElse(0);
            int end = Math.min(row.goals().length, family.cap().orElse(row.tiers()));
            // The game's own number wins: a family that changed since our list was built is left out.
            if (at >= end || family.exact() && family.nextAt().isPresent()
                    && family.nextAt().getAsLong() != row.goals()[at]) continue;
            start[i] = tier[i] = at;
            last[i] = end;
            kills[i] = Math.max(family.kills(), at == 0 ? 0 : row.goals()[at - 1]);
        }
        long[] spent = new long[size];
        long total = 0;
        int found = 0;
        while (found < missing) {
            int best = -1;
            long cost = 0;
            for (int i = 0; i < size; i++) {
                if (tier[i] >= last[i]) continue;
                long price = Math.max(0, rows.get(i).goals()[tier[i]] - kills[i] - spent[i]);
                if (best < 0 || price < cost) {
                    best = i;
                    cost = price;
                }
            }
            if (best < 0) break;
            spent[best] += cost;
            total += cost;
            tier[best]++;
            found++;
        }
        var mobs = new LinkedHashMap<String, List<Mob>>();
        for (int i = 0; i < size; i++) {
            if (tier[i] == start[i]) continue;
            mobs.computeIfAbsent(rows.get(i).place(), key -> new ArrayList<>())
                    .add(new Mob(rows.get(i).name(), tier[i] - start[i], spent[i]));
        }
        var stops = new ArrayList<Stop>();
        for (Map.Entry<String, List<Mob>> entry : mobs.entrySet()) {
            var here = entry.getValue();
            here.sort(Comparator.comparingInt(Mob::tiers).reversed().thenComparingLong(Mob::kills));
            int tiers = 0;
            long sum = 0;
            for (Mob mob : here) {
                tiers += mob.tiers();
                sum += mob.kills();
            }
            stops.add(new Stop(entry.getKey(), tiers, sum, List.copyOf(here)));
        }
        // The place with the most tiers first: one trip for the most of it.
        stops.sort(Comparator.comparingInt(Stop::tiers).reversed().thenComparingLong(Stop::kills));
        return new BestiaryPlan(goal, reward(goal), missing, exact, found < missing ? -1 : total,
                Collections.unmodifiableList(stops));
    }

    Stop at(String place) {
        for (Stop stop : stops) if (stop.place().equals(place)) return stop;
        return null;
    }

    String left() {
        return (exact ? "" : "~") + BestiaryCard.number(tiers) + (tiers == 1 ? " tier" : " tiers")
                + (kills < 0 ? "" : " · ~" + BestiaryCard.number(kills) + (kills == 1 ? " kill" : " kills"));
    }

    static String amount(int tiers, long kills) {
        return tiers + (tiers == 1 ? " tier" : " tiers") + " · " + BestiaryCard.number(kills) + (kills == 1 ? " kill" : " kills");
    }

    /** For {@code /sbu bestiary next}. */
    String text() {
        var text = new StringBuilder("Milestone " + goal + " (" + reward + "): " + left());
        for (Stop stop : stops.subList(0, Math.min(4, stops.size()))) {
            text.append('\n').append(stop.place()).append(": ").append(amount(stop.tiers(), stop.kills())).append(" (");
            int shown = Math.min(3, stop.mobs().size());
            for (int i = 0; i < shown; i++) {
                Mob mob = stop.mobs().get(i);
                text.append(i == 0 ? "" : ", ").append(mob.name()).append(' ').append(BestiaryCard.number(mob.kills()));
            }
            if (shown < stop.mobs().size()) text.append(", +").append(stop.mobs().size() - shown).append(" more");
            text.append(')');
        }
        if (kills < 0) text.append("\nOpen more Bestiary areas to plan the rest");
        return text.toString();
    }
}
