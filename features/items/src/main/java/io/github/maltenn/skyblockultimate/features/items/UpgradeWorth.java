package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.SocketedGem;
import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.features.items.ReforgeTable.Reforge;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * How much better an upgrade makes a piece at what it is for, in percent of the outcome of a player who has nearly
 * everything: more damage, more crops, more ore. That percent by price is the order of Missing upgrades. What goes
 * past a cap is no gain, where the player's own number is known ({@link StatCaps}). The tables are
 * {@code upgrade_jobs.tsv} and {@code enchant_worth.tsv}, the reasons docs/research/upgrade-value.md.
 */
final class UpgradeWorth {
    /**
     * @param percent the gain, weighted by how much it counts for the job: only for comparing
     * @param shown the largest part of it, without that weight
     * @param stats what it adds, only when judged for one player or against their caps
     * @param outcome what that part is of, such as {@code damage}; empty when it does nothing
     */
    record Gain(double percent, double shown, String outcome, Map<String, Double> stats) {
        static final Gain NONE = new Gain(0, 0, "");

        Gain(double percent, double shown, String outcome) {
            this(percent, shown, outcome, Map.of());
        }

        /** As players read it, such as {@code +1.2% damage}. */
        String text() {
            return outcome.isEmpty() ? "" : outcome.equals(MUST) ? "a must-have" : number() + " " + outcome;
        }

        String number() {
            return outcome.isEmpty() || outcome.equals(MUST) ? "" : "+" + UpgradeWorth.percent(shown) + "%";
        }

        boolean useful() {
            return percent > 0.0001;
        }
    }

    private static final String MUST = "must-have";
    static final String DAMAGE = "damage";
    /** Worn pieces say what they are for by their stats. Without any nobody knows. */
    private static final Set<String> WORN = Set.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS", "NECKLACE", "CLOAK", "BELT",
            "GLOVES", "BRACELET");

    /** @param total what the stat adds up to: one more point is {@code 100 / total} percent of the outcome */
    record Use(double total, double weight, String outcome) {
    }

    /**
     * Judges by one player's own stats in place of a finished player's, for one goal and one target.
     *
     * @param shares how often an enchantment counts there, where that is not what the table says
     * @param dungeon whether it is about the Catacombs, where stars and the Catacombs level do more
     * @param catacombs the player's level, 0 when unknown
     */
    record Frame(PlayerGoal goal, Map<String, Double> shares, boolean dungeon, int catacombs) {
        Frame {
            shares = Map.copyOf(shares);
        }
    }

    /** One line of what a book does. */
    record Effect(String stat, double share, double[] levels) {
        double at(int level) {
            return level < 1 ? 0 : levels[Math.min(level, levels.length) - 1] * share;
        }
    }

    private static final Set<String> UTILITY = Set.of("ASPECT_OF_THE_END", "ASPECT_OF_THE_VOID", "ASPECT_OF_THE_JERRY",
            "ETHERWARP_CONDUIT", "WITHER_CLOAK", "INK_WAND", "FIRE_FREEZE_STAFF", "RAGNAROCK_AXE", "BOUQUET_OF_LIES",
            "FLOWER_OF_TRUTH", "LEAPING_SWORD", "SILK_EDGE_SWORD", "ZOMBIE_SWORD",
            "ORNATE_ZOMBIE_SWORD", "FLORID_ZOMBIE_SWORD");
    static final List<String> COMBAT_STATS = List.of("strength", "crit_damage", "health", "defense", "intelligence");
    /** The Catacombs level of a player with nearly everything, where the player's own is not known. */
    private static final int CATACOMBS = 45;

    private static final class Data {
        static final Map<String, Map<String, Use>> JOBS = new HashMap<>();
        static final Map<String, List<Effect>> BOOKS = new HashMap<>();
        static final Map<String, String> GEM_STATS = new HashMap<>();
        static final Map<String, double[]> GEMS = new HashMap<>();

        static {
            for (String line : UpgradeTable.resource("upgrade_jobs.tsv")) {
                String[] c = line.split("\t", -1);
                JOBS.computeIfAbsent(c[0], job -> new HashMap<>())
                        .put(c[1], new Use(Double.parseDouble(c[2]), Double.parseDouble(c[3]), c[4]));
            }
            for (String line : UpgradeTable.resource("enchant_worth.tsv")) {
                String[] c = line.split("\t", -1);
                var effects = BOOKS.computeIfAbsent(c[0], book -> new ArrayList<>());
                if (!c[1].equals("-")) effects.add(new Effect(c[1], Double.parseDouble(c[2]), numbers(c[3].split(","))));
            }
            for (String line : UpgradeTable.resource("gems.tsv")) {
                String[] c = line.split("\t", -1);
                GEM_STATS.put(c[0], c[1]);
                GEMS.put(c[0] + "/" + c[2], numbers(java.util.Arrays.copyOfRange(c, 3, c.length)));
            }
        }

        private static double[] numbers(String[] cells) {
            double[] out = new double[cells.length];
            // A rarity the source leaves out gives what the one before it gives.
            for (int i = 0; i < out.length; i++) out[i] = cells[i].isEmpty() ? i == 0 ? 0 : out[i - 1] : Double.parseDouble(cells[i]);
            return out;
        }
    }

    private final SkyblockItem item;
    private final String job;
    private final Map<String, Use> uses;
    /** Who it is for, {@code null} for a finished player's of the tables. */
    private final Frame frame;
    /** Its own stats, read from the lore once somebody asks. */
    private Map<String, Double> own;
    private final StatCaps caps;
    /** The capped stats of which something was left out, and whether one was asked for that nobody has read. */
    private final Set<String> past = new java.util.TreeSet<>();
    private boolean asked;

    private UpgradeWorth(SkyblockItem item, String job, Map<String, Use> uses, Frame frame, StatCaps caps) {
        this.caps = caps;
        this.item = item;
        this.job = job;
        this.uses = uses;
        this.frame = frame;
    }

    // Keep the actual signed differences even on gear normally judged for another job.
    private boolean planning;

    static UpgradeWorth fishing(SkyblockItem item) {
        var worth = new UpgradeWorth(item, "fishing", Data.JOBS.get("fishing"), null, StatCaps.NONE);
        worth.planning = true;
        return worth;
    }

    static UpgradeWorth of(SkyblockItem item, String type) {
        return of(item, type, StatCaps.NONE);
    }

    /** The same, without what goes past a cap. For the piece in the hand or on the player. */
    static UpgradeWorth of(SkyblockItem item, String type, StatCaps caps) {
        String job = job(item, type);
        return new UpgradeWorth(item, job, Data.JOBS.getOrDefault(job, Map.of()), null, caps);
    }

    /** The same for one player. Knows nothing about a piece that is not for fighting. */
    static UpgradeWorth of(SkyblockItem item, String type, Frame frame) {
        String job = job(item, type);
        return new UpgradeWorth(item, job, Map.of(), fights(job) ? frame : null, StatCaps.NONE);
    }

    static boolean fights(String job) {
        return job.equals("damage") || job.equals("mage") || job.equals("tank");
    }

    /** What the piece is for. Empty for an accessory, which is for the Accessory Power alone. */
    static String job(SkyblockItem item, String type) {
        if (type.equals("ACCESSORY") || type.equals("HATCESSORY")) return "";
        if (UTILITY.contains(ReforgeJobs.plainId(item))) return "utility";
        String job = ReforgeJobs.job(item);
        if (!job.isEmpty()) return job;
        switch (type) {
            case "FARMING TOOL", "VACUUM" -> {
                return "farming";
            }
            case "PICKAXE", "DRILL", "SHOVEL" -> {
                return "mining";
            }
            case "FISHING ROD" -> {
                return "fishing";
            }
            case "AXE" -> {
                return "foraging";
            }
            case "WAND" -> {
                return "mage";
            }
            default -> { }
        }
        var own = ReforgeJobs.own(item);
        if (own.containsKey("Bonus Pest Chance") || own.containsKey("Farming Fortune")) return "farming";
        if (own.isEmpty() && WORN.contains(type)) return "";
        return own.getOrDefault("Intelligence", 0.0) > own.getOrDefault("Strength", 0.0)
                + own.getOrDefault("Crit Damage", 0.0) ? "mage" : "damage";
    }

    String job() {
        return job;
    }

    boolean utility() {
        return job.equals("utility");
    }

    /** Whether anything can be said about this piece. */
    boolean known() {
        return frame != null || !uses.isEmpty();
    }

    Gain stats(Map<String, Double> more) {
        if (planning) return new Gain(0, 0, "", Map.copyOf(more));
        if (frame != null) return own(more);
        var sum = new Sum();
        for (var stat : more.entrySet()) sum.add(stat.getKey(), stat.getValue());
        return sum.gain(more);
    }

    /** Exact for this player, caps and all. */
    private Gain own(Map<String, Double> more) {
        double percent = frame.goal().gain(more);
        return percent <= 0 ? Gain.NONE : new Gain(percent, percent, frame.goal().word(), Map.copyOf(more));
    }

    /** Adds up what several stats do, by what they are of. This runs for every line of a tooltip: no maps. */
    private final class Sum {
        private double percent;
        private String[] outcomes;
        private double[] weighted;
        private double[] raw;

        void add(String stat, double amount) {
            if (stat.equals("combat")) {
                for (String each : COMBAT_STATS) {
                    Use use = uses.get(each);
                    if (use != null) add(use, use.total() * amount / 100);
                }
                return;
            }
            Use use = uses.get(stat);
            if (use == null || amount == 0) return;
            double counts = effective(stat, amount);
            if (counts != 0) add(use, counts);
        }

        private void add(Use use, double amount) {
            if (outcomes == null) {
                outcomes = new String[8];
                weighted = new double[8];
                raw = new double[8];
            }
            double more = amount * 100 / use.total();
            percent += more * use.weight();
            for (int i = 0; i < outcomes.length; i++) {
                if (outcomes[i] != null && !outcomes[i].equals(use.outcome())) continue;
                outcomes[i] = use.outcome();
                weighted[i] += more * use.weight();
                raw[i] += more;
                return;
            }
        }

        /** @param more what was added, to work out several of the same. Only kept where a cap makes that no plain sum */
        Gain gain(Map<String, Double> more) {
            if (percent <= 0) return Gain.NONE;
            int best = 0;
            for (int i = 1; i < outcomes.length; i++) {
                if (outcomes[i] != null && weighted[i] > weighted[best]) best = i;
            }
            return new Gain(percent, raw[best], outcomes[best], caps.rooms().isEmpty() ? Map.of() : Map.copyOf(more));
        }
    }

    /** How much an outcome of the job changes, in percent; negative for a loss. */
    record Change(double percent, String outcome) {
        /** As players read it, such as {@code −1.2% defense}. */
        String text() {
            return (percent < 0 ? "−" : "+") + UpgradeWorth.percent(Math.abs(percent)) + "% " + outcome;
        }
    }

    private double effective(String stat, double amount) {
        var room = caps.rooms().get(stat);
        if (room == null) {
            asked |= caps.unread() && (stat.equals("fishing_speed") || stat.equals("sea_creature_chance"));
            return amount;
        }
        double counts = room.counts(amount);
        if (counts != amount) past.add(stat);
        return counts;
    }

    /** What another set of stats does to each outcome of the job, losses too, what counts most first. */
    List<Change> changes(Map<String, Double> more) {
        var raw = new HashMap<String, Double>();
        var weighted = new HashMap<String, Double>();
        for (var stat : more.entrySet()) {
            boolean all = stat.getKey().equals("combat");
            for (String name : all ? COMBAT_STATS : List.of(stat.getKey())) {
                Use use = uses.get(name);
                if (use == null) continue;
                double percent = all ? stat.getValue() : effective(name, stat.getValue()) * 100 / use.total();
                raw.merge(use.outcome(), percent, Double::sum);
                weighted.merge(use.outcome(), percent * use.weight(), Double::sum);
            }
        }
        return raw.entrySet().stream().filter(entry -> Math.abs(entry.getValue()) >= 0.05)
                .sorted(java.util.Comparator.comparingDouble(entry -> -Math.abs(weighted.get(entry.getKey()))))
                .map(entry -> new Change(entry.getValue(), entry.getKey())).toList();
    }

    /** The stats that stopped at their cap, with the cap, such as {@code Fishing Speed counts to 200}. */
    List<String> capped() {
        return past.stream().map(stat -> name(stat) + " counts to " + Math.round(caps.rooms().get(stat).cap())).toList();
    }

    /** Whether a look at the stats menu would say how much of a fishing stat still counts. */
    boolean unread() {
        return asked;
    }

    private static String name(String stat) {
        var words = new StringBuilder();
        for (String word : stat.split("_")) {
            if (!words.isEmpty()) words.append(' ');
            words.append(Character.toUpperCase(word.charAt(0))).append(word, 1, word.length());
        }
        return words.toString();
    }

    boolean counts(String stat) {
        return uses.containsKey(stat);
    }

    /** Effects that no stat line of the lore holds: more damage to some or all mobs, more of what is gathered. */
    private static final Set<String> UNSEEN = Set.of("hit", "any", "extra", "combat");
    /** Books whose stats only come up while they work, so the lore does not add them up either. */
    private static final Set<String> AT_TIMES = Set.of("ferocious_mana", "hardened_mana", "strong_mana", "counter_strike");

    /** What a book adds beyond the stat lines of the piece, by stat. Empty for a book the table does not know yet. */
    static Optional<Map<String, Double>> unseen(String id, int from, int to) {
        var effects = Data.BOOKS.get(id);
        if (effects == null) return Optional.empty();
        boolean whole = id.startsWith("ultimate_") || AT_TIMES.contains(id);
        var more = new HashMap<String, Double>();
        for (Effect effect : effects) {
            if (whole || UNSEEN.contains(effect.stat())) {
                more.merge(effect.stat(), effect.at(to) - effect.at(from), Double::sum);
            }
        }
        return Optional.of(more);
    }

    /** Several of the same. */
    Gain times(Gain one, double count) {
        if (frame != null) {
            var more = new HashMap<String, Double>();
            one.stats().forEach((stat, amount) -> more.put(stat, amount * count));
            return own(more);
        }
        if (!one.stats().isEmpty()) {
            var more = new HashMap<String, Double>();
            one.stats().forEach((stat, amount) -> more.put(stat, amount * count));
            return stats(more);
        }
        return new Gain(one.percent() * count, one.shown() * count, one.outcome());
    }

    static String percent(double value) {
        return value >= 9.95 ? Long.toString(Math.round(value)) : value < 0.095
                ? String.format(Locale.ROOT, "%.2f", value) : String.format(Locale.ROOT, "%.1f", value);
    }

    Gain stat(String stat, double amount) {
        if (planning) return stats(Map.of(stat, amount));
        if (frame != null) return own(Map.of(stat, amount));
        var sum = new Sum();
        sum.add(stat, amount);
        return sum.gain(caps.rooms().isEmpty() ? Map.of() : Map.of(stat, amount));
    }

    /** What the levels from one to another add. Empty for a book the table does not know yet. */
    Optional<Gain> book(String id, int from, int to) {
        var effects = Data.BOOKS.get(id);
        if (effects == null || !known()) return Optional.empty();
        if (planning) {
            var more = new HashMap<String, Double>();
            for (Effect effect : effects) more.merge(effect.stat(), effect.at(to) - effect.at(from), Double::sum);
            return Optional.of(stats(more));
        }
        if (frame != null) {
            // Its bonus is on fish, not on hits.
            if (id.equals("ultimate_bobbin_time")) return Optional.of(Gain.NONE);
            var more = new HashMap<String, Double>();
            for (Effect effect : effects) {
                more.merge(effect.stat(), counted(effect, id, to, frame.shares()) - counted(effect, id, from, frame.shares()),
                        Double::sum);
            }
            return Optional.of(own(more));
        }
        var sum = new Sum();
        for (Effect effect : effects) sum.add(effect.stat(), effect.at(to) - effect.at(from));
        return Optional.of(sum.gain(Map.of()));
    }

    /** What a level gives where a target says how often it counts. */
    static double counted(Effect effect, String id, int level, Map<String, Double> shares) {
        Double share = shares.get(id);
        return share == null ? effect.at(level) : effect.at(level) / effect.share() * share;
    }

    static List<Effect> effects(String id) {
        return Data.BOOKS.getOrDefault(id, List.of());
    }

    static Set<String> books() {
        return Data.BOOKS.keySet();
    }

    /** Every stat a book, a gem or a table row names, for the test that all of them mean something to some job. */
    static Set<String> bookStats() {
        var stats = new HashSet<String>();
        Data.BOOKS.values().forEach(effects -> effects.forEach(effect -> stats.add(effect.stat())));
        return stats;
    }

    static boolean anyJobUses(String stat) {
        return stat.equals("combat") || Data.JOBS.values().stream().anyMatch(uses -> uses.containsKey(stat));
    }

    private Rarity rarity() {
        return ReforgeTable.tier(item.rarity().orElse(Rarity.COMMON));
    }

    private static double gemAmount(String gem, String quality, Rarity rarity) {
        double[] amounts = Data.GEMS.get(gem + "/" + quality);
        return amounts == null ? 0 : amounts[Math.min(rarity.ordinal(), amounts.length - 1)];
    }

    /** One gem in a slot, in place of another of its kind when {@code from} is not empty. */
    Gain gem(String gem, String from, String to) {
        return gem(gem, from, to, false);
    }

    Gain gem(String gem, String from, String to, boolean raised) {
        String stat = Data.GEM_STATS.get(gem);
        if (stat == null) return Gain.NONE;
        Rarity tier = rarity();
        if (raised && tier.ordinal() + 1 < Rarity.values().length) tier = ReforgeTable.tier(Rarity.values()[tier.ordinal() + 1]);
        return stat(stat, gemAmount(gem, to, tier) - (from.isEmpty() ? 0 : gemAmount(gem, from, tier)));
    }

    /** The stats of a reforge, with the part that grows with the Catacombs level. */
    private static Map<String, Double> reforge(Reforge reforge, Rarity rarity, int catacombs) {
        var stats = new HashMap<>(ReforgeTable.stats(reforge, rarity).orElse(Map.of()));
        String grows = ReforgeJobs.bonus(reforge).map(ReforgeJobs.Bonus::stat).orElse("");
        if (!stats.isEmpty() && !grows.isEmpty()) stats.merge(grows, (double) catacombs, Double::sum);
        return stats;
    }

    Gain reforge(Optional<Reforge> from, Reforge to, int catacombs) {
        int level = catacombs > 0 ? catacombs : frame != null ? frame.catacombs() : CATACOMBS;
        var more = reforge(to, rarity(), level);
        from.ifPresent(old -> reforge(old, rarity(), level).forEach((stat, amount) -> more.merge(stat, -amount, Double::sum)));
        return stats(more);
    }

    /**
     * One rarity up: a stronger reforge and stronger gems, the stats of the piece stay. Counted with the usual reforge
     * when it has none yet. Empty when nobody can say what the reforge gives there.
     */
    Optional<Gain> rarityUp() {
        return rarityUp(ReforgeAdvice.current(item));
    }

    Optional<Gain> rarityUp(Optional<Reforge> current) {
        if (!known()) return Optional.empty();
        if (utility()) return Optional.of(Gain.NONE);
        Rarity now = rarity();
        if (now.ordinal() + 1 >= Rarity.values().length) return Optional.empty();
        Rarity next = ReforgeTable.tier(Rarity.values()[now.ordinal() + 1]);
        var reforge = current;
        if (!planning && reforge.isEmpty() && item.reforge().isEmpty()) {
            reforge = ReforgeJobs.row(item, job).flatMap(row -> java.util.stream.Stream.concat(row.stones().stream(),
                    row.rolls().stream()).map(ReforgeJobs.Pick::reforge).findFirst());
        }
        if (reforge.isEmpty() && !planning) return Optional.empty();
        var before = reforge.isEmpty() ? Optional.of(Map.<String, Double>of()) : ReforgeTable.stats(reforge.get(), now);
        var after = reforge.isEmpty() ? Optional.of(Map.<String, Double>of()) : ReforgeTable.stats(reforge.get(), next);
        if (before.isEmpty() || after.isEmpty()) return Optional.empty();
        var more = new HashMap<>(after.get());
        before.get().forEach((stat, amount) -> more.merge(stat, -amount, Double::sum));
        SocketedGem.counts(item).forEach((gem, count) -> {
            String stat = Data.GEM_STATS.get(gem.type());
            if (stat != null) more.merge(stat, count * (gemAmount(gem.type(), gem.quality(), next)
                    - gemAmount(gem.type(), gem.quality(), now)), Double::sum);
        });
        return Optional.of(stats(more));
    }

    /** What a star gives in percent of the piece's own stats. A dungeon item gets two outside of the Catacombs. */
    double star(double inside) {
        return planning || frame != null && !frame.dungeon() ? Math.min(2, inside) : inside;
    }

    /** More of what the piece has of its own, as a star gives. Empty when its stats are not known. */
    Optional<Gain> own(double percent) {
        if (!known()) return Optional.empty();
        if (own == null) own = ReforgeJobs.own(item);
        if (own.isEmpty()) return Optional.empty();
        var more = new HashMap<String, Double>();
        own.forEach((name, amount) -> more.merge(name.equals("Bonus Attack Speed") ? "attack_speed"
                : name.toLowerCase(Locale.ROOT).replace(' ', '_'), amount * percent / 100, Double::sum));
        return Optional.of(stats(more));
    }
}
