package io.github.maltenn.skyblockultimate.features.mining;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Where each perk stands on the Heart of the Mountain, and a good set of perks for a job within the tokens of a tier.
 * A token unlocks a perk beside, above or below one that is unlocked. Source: docs/game/guides/heart-of-the-mountain.md.
 * Names are {@link HotmCosts#key}s.
 */
final class HotmTree {
    private static final int WIDTH = 7;
    private static final String[][] ROWS = {
        {null, null, null, "Mining Speed", null, null, null},
        {null, "Mining Speed Boost", "Precision Mining", "Mining Fortune", "Titanium Insanium", "Pickobulus", null},
        {null, "Luck of the Cave", null, "Efficient Miner", null, "Quick Forge", null},
        {"Sky Mall", "Old School", "Professional", "Mole", "Gem Lover", "Seasoned Mineman", "Front Loaded"},
        {null, "Daily Grind", null, HotmCosts.CORE, null, "Daily Powder", null},
        {"Tunnel Vision", "Blockhead", "Subterranean Fisher", "Keep It Cool", "Lonesome Miner", "Great Explorer", "Maniac Miner"},
        {null, "Speedy Mineman", null, "Powder Buff", null, "Fortunate Mineman", null},
        {"Miner's Blessing", "No Stone Unturned", "Strong Arm", "Steady Hand", "Warm Hearted", "Surveyor", "Mineshaft Mayhem"},
        {null, "Metal Head", null, "Rags to Riches", null, "Eager Adventurer", null},
        {"Gemstone Infusion", "Crystalline", "Gifts from the Departed", "Mining Master", "Dead Man's Chest", "Vanguard Seeker",
            "Sheer Force"},
    };
    /** All tokens of a tier, without those of the Core. */
    private static final int[] TIER_TOKENS = {1, 3, 5, 7, 9, 11, 14, 16, 18, 20};
    static final int TIERS = ROWS.length;
    private static final Map<String, Integer> PLACES = places();

    /** What the player wants the tree for. The perks are in the order they are worth a token. */
    enum Job {
        MITHRIL("mithril", "Mithril Powder", "Pickobulus", "Mining Speed", "Efficient Miner", "Powder Buff", "Daily Powder",
                "Sky Mall", "Luck of the Cave", "Daily Grind", "Speedy Mineman"),
        CHESTS("chests", "Hollows chests", "Great Explorer", "Mole", "Powder Buff", "Efficient Miner", "Daily Powder",
                "Front Loaded", "Mining Speed", "Sky Mall", "Speedy Mineman", "Sheer Force", "Strong Arm"),
        GEMSTONES("gemstones", "Gemstones", "Professional", "Gem Lover", "Front Loaded", "Mining Speed",
                "Mining Speed Boost", "Mining Fortune", "Fortunate Mineman", "Maniac Miner", "Speedy Mineman", "Sky Mall",
                "Mining Master"),
        TUNNELS("tunnels", "Glacite Tunnels", "Pickobulus", "Mining Speed", "Mining Fortune", "Powder Buff", "Fortunate Mineman",
                "Speedy Mineman", "Strong Arm", "Metal Head", "Surveyor", "Daily Powder", "Warm Hearted", "Sky Mall"),
        MINESHAFTS("mineshafts", "Mineshafts", "Surveyor", "Mineshaft Mayhem", "Dead Man's Chest", "Gifts from the Departed",
                "Vanguard Seeker", "Powder Buff", "Eager Adventurer", "Warm Hearted", "No Stone Unturned", "Rags to Riches",
                "Mining Speed", "Pickobulus");

        final String id;
        final String title;
        final List<String> perks;

        Job(String id, String title, String... perks) {
            this.id = id;
            this.title = title;
            this.perks = List.of(perks);
        }

        static Job of(String id) {
            for (Job job : values()) if (job.id.equals(id)) return job;
            return null;
        }
    }

    private HotmTree() {}

    private static Map<String, Integer> places() {
        var places = new HashMap<String, Integer>();
        for (int y = 0; y < ROWS.length; y++) {
            for (int x = 0; x < WIDTH; x++) if (ROWS[y][x] != null) places.put(ROWS[y][x], y * WIDTH + x);
        }
        return Map.copyOf(places);
    }

    /** The tier a perk stands on, or 0 for one that is not on the tree. */
    static int row(String perk) {
        Integer place = PLACES.get(perk);
        return place == null ? 0 : place / WIDTH + 1;
    }

    static int coreTokens(int level) {
        return level >= 10 ? 5 : level >= 7 ? 3 : level >= 5 ? 2 : level >= 1 ? 1 : 0;
    }

    /** The tier that gives this many tokens in all, spent ones included; empty when no tier fits. */
    static OptionalInt tier(long tokens, int core) {
        for (int i = 0; i < TIER_TOKENS.length; i++) {
            if (TIER_TOKENS[i] + coreTokens(core) == tokens) return OptionalInt.of(i + 1);
        }
        return OptionalInt.empty();
    }

    /**
     * The perks to unlock for a job, in an order that can be clicked. The Core costs no token and pays some back,
     * so every plan heads for it right after the first perk. Each wanted perk comes with the fewest perks that lead to it, as long as the tokens last.
     */
    static List<String> plan(Job job, int tier, long tokens) {
        var goals = new ArrayList<>(job.perks);
        goals.add(1, HotmCosts.CORE);
        var chosen = new LinkedHashSet<String>();
        for (String perk : goals) {
            var way = way(chosen, perk, tier, job.perks);
            if (!way.isEmpty() && tokens(chosen) + tokens(way) <= tokens) chosen.addAll(way);
        }
        // Tokens that buy no wanted perk yet start the way to the next one, also to one behind a later tier.
        for (String perk : goals) {
            for (String step : way(chosen, perk, TIERS, job.perks)) {
                if (row(step) > tier || tokens(chosen) >= tokens) break;
                chosen.add(step);
            }
        }
        return List.copyOf(chosen);
    }

    /** What these perks cost: one token each, and the Core none. */
    static long tokens(Collection<String> perks) {
        return perks.size() - (perks.contains(HotmCosts.CORE) ? 1 : 0);
    }

    /** What is still to unlock up to this perk; empty when it is chosen already or out of reach. */
    private static List<String> way(Set<String> chosen, String goal, int tier, Collection<String> wanted) {
        if (chosen.contains(goal) || row(goal) > tier) return List.of();
        // A step costs 100, one that the job wants anyway a little less, and the Core nothing.
        var cost = new HashMap<String, Integer>();
        var from = new HashMap<String, String>();
        var queue = new ArrayDeque<String>();
        if (chosen.isEmpty()) relax(ROWS[0][3], null, 0, wanted, cost, from, queue);
        else for (String perk : chosen) {
            cost.put(perk, 0);
            queue.add(perk);
        }
        while (!queue.isEmpty()) {
            String perk = queue.remove();
            int place = PLACES.get(perk);
            int x = place % WIDTH;
            int y = place / WIDTH;
            for (int[] step : new int[][] {{0, 1}, {0, -1}, {1, 0}, {-1, 0}}) {
                int nx = x + step[0];
                int ny = y + step[1];
                if (nx < 0 || ny < 0 || nx >= WIDTH || ny >= tier || ny >= ROWS.length || ROWS[ny][nx] == null) continue;
                relax(ROWS[ny][nx], perk, cost.get(perk), wanted, cost, from, queue);
            }
        }
        if (!cost.containsKey(goal)) return List.of();
        var way = new ArrayList<String>();
        for (String perk = goal; perk != null && !chosen.contains(perk); perk = from.get(perk)) way.addFirst(perk);
        return way;
    }

    private static void relax(String perk, String before, int spent, Collection<String> wanted, Map<String, Integer> cost,
                              Map<String, String> from, ArrayDeque<String> queue) {
        int now = spent + (perk.equals(HotmCosts.CORE) ? 0 : wanted.contains(perk) ? 99 : 100);
        if (cost.containsKey(perk) && cost.get(perk) <= now) return;
        cost.put(perk, now);
        from.put(perk, before);
        queue.add(perk);
    }

    /**
     * What to do with the tree as it is.
     *
     * @param unlock perks to unlock now, in this order, with the tokens in hand
     * @param missing perks of the plan that the tokens in hand do not pay, or that a spent one keeps away
     */
    record Advice(List<String> plan, List<String> unlock, List<String> missing) {}

    /** Every perk that holds a token, the Core included. One that is still locked always asks for a token. */
    static Set<String> unlocked(Map<String, HotmPerk> perks) {
        var open = new LinkedHashSet<String>();
        perks.forEach((key, perk) -> {
            boolean token = perk.cost() != null && perk.cost().currency().equals(HotmCosts.TOKEN);
            if (row(key) > 0 && !token && perk.state() != HotmPerk.State.LOCKED) open.add(key);
        });
        return open;
    }

    /** Levels that matter first: every perk of the job to 10, then to 20, then the rest. */
    static List<HotmCosts.Plan> levels(Job job, Map<String, HotmCosts.Plan> plans) {
        return job.perks.stream().map(plans::get)
                .filter(p -> p != null && p.known() && !p.paid().isEmpty() && p.next() != null && p.next().amount() > 0
                        && !p.next().currency().equals(HotmCosts.TOKEN))
                .sorted(Comparator.comparingInt(p -> Math.min(2, p.paid().size() / 10))).toList();
    }

    /** @param unlocked every perk that is unlocked now */
    static Advice advise(Job job, int tier, long free, long tokens, Set<String> unlocked) {
        var plan = plan(job, tier, tokens);
        var open = new LinkedHashSet<>(unlocked);
        var unlock = new ArrayList<String>();
        var missing = new ArrayList<String>();
        for (String perk : plan) {
            if (open.contains(perk)) continue;
            if ((perk.equals(HotmCosts.CORE) || tokens(unlock) < free) && reachable(perk, open)) {
                unlock.add(perk);
                open.add(perk);
            } else {
                missing.add(perk);
            }
        }
        return new Advice(plan, List.copyOf(unlock), List.copyOf(missing));
    }

    private static boolean reachable(String perk, Set<String> open) {
        int place = PLACES.get(perk);
        int x = place % WIDTH;
        int y = place / WIDTH;
        if (y == 0) return true;
        for (int[] step : new int[][] {{0, 1}, {0, -1}, {1, 0}, {-1, 0}}) {
            int nx = x + step[0];
            int ny = y + step[1];
            if (nx < 0 || ny < 0 || nx >= WIDTH || ny >= ROWS.length || ROWS[ny][nx] == null) continue;
            if (open.contains(ROWS[ny][nx])) return true;
        }
        return false;
    }

    static Map<String, Integer> all() {
        return new LinkedHashMap<>(PLACES);
    }
}
