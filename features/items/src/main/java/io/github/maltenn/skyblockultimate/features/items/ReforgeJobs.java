package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.features.items.ReforgeTable.Reforge;
import java.util.*;

/** Which reforge suits each kind of piece, and what a stone does beyond its stats. Our own tables, with reasons. */
final class ReforgeJobs {
    private static final List<String> TIERS = List.of("HOT_", "BURNING_", "FIERY_", "INFERNAL_");

    private ReforgeJobs() {}

    /**
     * @param cata the Catacombs level it is worth from, 0 for none
     * @param step only good until the first one is in reach
     */
    record Pick(Reforge reforge, int cata, boolean step) {}

    /** @param stoneFirst whether the stone beats a good roll */
    record Row(String kind, String job, List<Pick> stones, List<Pick> rolls, Set<String> others, boolean stoneFirst) {
        Optional<Pick> pick(Reforge reforge) {
            return java.util.stream.Stream.concat(stones.stream(), rolls.stream())
                    .filter(p -> p.reforge().equals(reforge)).findFirst();
        }

        boolean good(Reforge reforge) {
            return others.contains(reforge.name()) || pick(reforge).filter(p -> !p.step()).isPresent();
        }
    }

    /**
     * @param stat the stat that grows with the Catacombs level by one a level, empty for none
     * @param text what the stone does, in a few words
     */
    record Bonus(String stat, String text) {}

    private static final class Data {
        static final Map<String, Bonus> BONUSES = new HashMap<>();
        static final List<Row> ROWS = new ArrayList<>();
        static final Map<String, String> IDS = new LinkedHashMap<>();

        static {
            for (String line : UpgradeTable.resource("reforge_bonuses.tsv")) {
                String[] c = line.split("\t", -1);
                BONUSES.put(c[0], new Bonus(c[1].replace("catacombs:", ""), c[2]));
            }
            for (String line : UpgradeTable.resource("reforge_jobs.tsv")) {
                String[] c = line.split("\t", -1);
                if (c[0].equals("is")) {
                    for (String id : c[2].split(",")) IDS.put(id, c[1]);
                } else {
                    ROWS.add(new Row(c[0], c[1], picks(c[2]), picks(c[3]), Set.of(c[4].split(",")), c[5].equals("yes")));
                }
            }
        }

        private static List<Pick> picks(String cell) {
            var picks = new ArrayList<Pick>();
            for (String entry : cell.split(",")) {
                if (entry.isEmpty()) continue;
                boolean step = entry.endsWith("~");
                String[] name = (step ? entry.substring(0, entry.length() - 1) : entry).split("@");
                picks.add(new Pick(ReforgeTable.named(name[0]).orElseThrow(),
                        name.length > 1 ? Integer.parseInt(name[1]) : 0, step));
            }
            return List.copyOf(picks);
        }
    }

    static Optional<Bonus> bonus(Reforge reforge) {
        return Optional.ofNullable(Data.BONUSES.get(reforge.name()));
    }

    static List<Row> rows(SkyblockItem item) {
        var kinds = ReforgeTable.classes(item);
        return Data.ROWS.stream().filter(r -> kinds.contains(r.kind())).toList();
    }

    /** The row of a job. Empty when the stats of the piece leave a doubt about it. */
    static Optional<Row> row(SkyblockItem item, String job) {
        if (job.isEmpty()) return Optional.empty();
        var rows = rows(item).stream().filter(r -> r.job().equals(job)).toList();
        return rows.size() == 1 ? Optional.of(rows.getFirst()) : Optional.empty();
    }

    /** Dungeon stars change the id, not what the piece is. */
    static String plainId(SkyblockItem item) {
        return item.id().startsWith("STARRED_") ? item.id().substring("STARRED_".length()) : item.id();
    }

    static String job(SkyblockItem item) {
        String id = plainId(item);
        for (String tier : TIERS) if (id.startsWith(tier)) id = id.substring(tier.length());
        for (var known : Data.IDS.entrySet()) {
            if (id.startsWith(known.getKey())) return known.getValue().equals("quiet") ? "" : known.getValue();
        }
        var kinds = ReforgeTable.classes(item);
        if (kinds.contains("sword") && kinds.contains("pickaxe")) return "";
        if (kinds.contains("bow")) return "damage";
        if (kinds.contains("hoe")) return "farming";
        if (kinds.contains("rod")) return "fishing";
        var own = own(item);
        if (kinds.contains("pickaxe")) {
            return MissingUpgrades.plain(item.type()).equals("DRILL") || own.containsKey("Mining Fortune") ? "mining" : "";
        }
        // An axe without these is for fighting or for one job only.
        if (kinds.contains("axe")) return own.containsKey("Foraging Fortune") || own.containsKey("Sweep") ? "foraging" : "";
        double damage = own.getOrDefault("Strength", 0.0) + own.getOrDefault("Crit Damage", 0.0);
        double mind = own.getOrDefault("Intelligence", 0.0);
        // Slayer weapons carry Intelligence for their abilities and are still for hitting. Staffs are listed by id.
        if (kinds.contains("sword")) return damage > 0 && (mind == 0 || item.type().endsWith("SLAYER SWORD")) ? "damage" : "";
        // Pest gear has reforges of its own.
        if (own.containsKey("Bonus Pest Chance")) return "";
        var jobs = new TreeSet<String>();
        for (String stat : own.keySet()) {
            switch (stat) {
                case "Mining Fortune", "Mining Speed" -> jobs.add("mining");
                case "Foraging Fortune", "Sweep" -> jobs.add("foraging");
                case "Fishing Speed", "Sea Creature Chance" -> jobs.add("fishing");
                case "Farming Fortune" -> jobs.add("farming");
                default -> { }
            }
        }
        if (jobs.size() == 1) return jobs.first();
        return jobs.isEmpty() && damage > 0 && mind < damage ? "damage" : "";
    }

    /** The stats a piece has of its own, without what books, reforge, gems and stars added in brackets. */
    static Map<String, Double> own(SkyblockItem item) {
        var stats = new HashMap<String, Double>();
        var match = StatPatterns.STAT.compiled().matcher("");
        for (String line : item.lore()) {
            if (line.indexOf(':') < 0 || !match.reset(line.strip()).matches()) continue;
            double value = number(match.group("value"));
            double base = value;
            // The bracket for dungeons is larger than the value and not part of it.
            for (double bonus : brackets(match.group("bonus"))) if (Math.abs(bonus) <= value) base -= bonus;
            if (base > 0.01) stats.putIfAbsent(match.group("name"), base);
        }
        return stats;
    }

    /**
     * The Catacombs level a reforge was counted with, read from the piece itself: Ancient writes it into the first
     * bracket behind Crit Damage, Withered into the one behind Strength, together with its flat part.
     */
    static OptionalInt cata(SkyblockItem item) {
        var reforge = ReforgeAdvice.current(item).orElse(null);
        String grows = reforge == null ? "" : bonus(reforge).map(Bonus::stat).orElse("");
        if (grows.isEmpty() || item.rarity().isEmpty()) return OptionalInt.empty();
        var stats = ReforgeTable.stats(reforge, item.rarity().get());
        if (stats.isEmpty()) return OptionalInt.empty();
        double flat = stats.get().getOrDefault(grows, 0.0);
        String name = grows.equals("strength") ? "Strength" : "Crit Damage";
        for (String line : item.lore()) {
            var match = StatPatterns.STAT.compiled().matcher(line.strip());
            if (!match.matches() || !match.group("name").equals(name)) continue;
            for (double bonus : brackets(match.group("bonus"))) {
                double level = bonus - flat;
                if (level >= 1 && level <= 100 && level == Math.rint(level)) return OptionalInt.of((int) level);
            }
        }
        return OptionalInt.empty();
    }

    private static List<Double> brackets(String text) {
        var found = new ArrayList<Double>();
        if (text == null) return found;
        if (text.isEmpty()) return found;
        for (String part : text.strip().split(" ")) {
            if (part.length() > 2) found.add(number(part.substring(1, part.length() - 1)));
        }
        return found;
    }

    private static double number(String text) {
        var digits = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '0' && c <= '9' || c == '.' || c == '-') digits.append(c);
        }
        try {
            return Double.parseDouble(digits.toString());
        } catch (NumberFormatException odd) {
            return 0;
        }
    }
}
