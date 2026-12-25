package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.StatPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.*;
import java.util.regex.Matcher;

import static io.github.maltenn.skyblockultimate.features.garden.FortunePatterns.*;
import static io.github.maltenn.skyblockultimate.features.garden.FortuneSnapshot.*;

final class FortuneRead {
    private FortuneRead() {}

    static final List<String> CROPS;
    static {
        var names = new ArrayList<String>();
        for (String name : MilestoneTable.CROPS.keySet()) names.add(canonical(name));
        names.sort(Comparator.comparingInt(String::length).reversed());
        CROPS = List.copyOf(names);
    }

    static String canonical(String crop) {
        return crop.equals("Melon") ? "Melon Slice" : crop;
    }

    static String id(String crop) {
        return canonical(crop).toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    static boolean matches(TextPattern pattern, String text) {
        return pattern.compiled().matcher(text.strip()).matches();
    }

    private static double value(Matcher m) {
        return Double.parseDouble(m.group("value").replace(",", ""));
    }

    static FortuneSnapshot tab(List<String> lines, long time) {
        var stats = new HashMap<String, Double>();
        Double chance = null;
        for (String line : lines) {
            if (line.contains("Pest Chance")) {
                var bonus = TAB_CHANCE.compiled().matcher(line);
                if (bonus.matches()) chance = value(bonus);
                continue;
            }
            var universal = TAB.compiled().matcher(line);
            if (universal.matches()) stats.put("Farming", value(universal));
            var crop = CROP.compiled().matcher(line);
            if (crop.matches()) stats.put(canonical(crop.group("crop")), value(crop));
        }
        return new FortuneSnapshot(Source.TAB, time, stats, Gear.EMPTY, Gear.EMPTY, chance);
    }

    static Gear gear(List<String> lines) {
        var stats = new HashMap<String, Double>();
        addGear(stats, lines);
        return new Gear(stats);
    }

    static void addGear(Map<String, Double> stats, List<String> lines) {
        for (String line : lines) {
            if (!line.contains(" Fortune:")) continue;
            var stat = StatPatterns.STAT.compiled().matcher(line.strip());
            if (!stat.matches() || !stat.group("name").endsWith(" Fortune")) continue;
            String crop = canonical(stat.group("name").substring(0, stat.group("name").length() - 8));
            String number = stat.group("value");
            if ((crop.equals("Farming") || CROPS.contains(crop)) && Character.isDigit(number.charAt(number.length() - 1))) {
                stats.merge(crop, value(stat), Double::sum);
            }
        }
    }

    // MenuChanged has plain lore. Read the rarity token before accepting the trailing slot type.
    private static String type(List<String> lore) {
        if (lore.isEmpty()) return "";
        String last = lore.getLast().strip();
        if (last.endsWith(" a")) last = last.substring(0, last.length() - 2).strip();
        for (var rarity : Rarity.values()) {
            if (last.startsWith(rarity.display() + " ") || last.startsWith("a " + rarity.display() + " ")) {
                return last.substring(last.lastIndexOf(' ') + 1);
            }
        }
        return "";
    }

    static FortuneSnapshot equipment(Menu menu, long time) {
        if (!menu.type().equals("equipment_and_stats")) return null;
        var stats = new HashMap<String, Double>();
        var armor = new HashMap<String, Double>();
        var equipment = new HashMap<String, Double>();
        Double chance = null;
        for (var item : menu.items()) {
            if (matches(STATS, item.name())) {
                for (String line : item.lore()) {
                    var total = TOTAL.compiled().matcher(line);
                    if (total.matches()) stats.put(canonical(total.group("crop")), value(total));
                    var bonus = CHANCE.compiled().matcher(line);
                    if (bonus.matches()) chance = value(bonus);
                }
            } else {
                switch (type(item.lore())) {
                    case "HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS" -> addGear(armor, item.lore());
                    case "NECKLACE", "CLOAK", "BELT", "GLOVES", "BRACELET" -> addGear(equipment, item.lore());
                    default -> { }
                }
            }
        }
        return stats.isEmpty() ? null : new FortuneSnapshot(Source.MENU, time, stats,
                new Gear(armor), new Gear(equipment), chance);
    }

    static Map.Entry<String, Double> detail(MenuItem item) {
        var name = TOTAL.compiled().matcher(item.name());
        if (!name.matches() || name.group("crop").equals("Farming")) return null;
        for (String line : item.lore()) {
            var detail = DETAIL.compiled().matcher(line.strip());
            if (detail.matches()) return Map.entry(canonical(name.group("crop")), value(detail));
        }
        return null;
    }

    static Upgrade upgrade(MenuItem item) {
        return new UpgradeLines().read(item);
    }

    /** The upgrades of one page. */
    static final class UpgradeLines {
        private final LineMatcher tiers = new LineMatcher(TIER);
        private final LineMatcher bonuses = new LineMatcher(UPGRADE);

        Upgrade read(MenuItem item) {
            int tier = -1, max = 0;
            double amount = -1;
            for (String raw : item.lore()) {
                String line = raw.strip();
                var level = tiers.of(line);
                if (level != null) {
                    tier = Integer.parseInt(level.group("tier"));
                    max = Integer.parseInt(level.group("max"));
                }
                var bonus = bonuses.of(line);
                if (bonus != null && canonical(bonus.group("crop")).equals(canonical(item.name()))) amount = value(bonus);
            }
            return tier >= 0 && tier <= max && amount >= 0 ? new Upgrade(tier, max, amount) : null;
        }
    }

    static Anita anita(List<String> lore) {
        double current = -1, gain = 4; // Recording, overridden by tier lore.
        String medals = "";
        long tickets = 0;
        for (String line : lore) {
            line = line.strip();
            var have = ANITA.compiled().matcher(line);
            if (have.matches()) current = value(have);
            var step = GAIN.compiled().matcher(line);
            if (step.matches() && value(step) > 0) gain = value(step);
            var count = TICKETS.compiled().matcher(line);
            if (count.matches()) tickets = GardenTab.number(count.group("count")).orElse(0);
            var medal = ShopPatterns.MEDAL.compiled().matcher(line);
            if (medal.matches()) medals = Objects.requireNonNullElse(medal.group("amount"), "1") + " " + medal.group("tier");
        }
        return current < 0 ? null : new Anita(current, gain, medals, tickets);
    }

    /** The best medal per crop, from Anita's list. */
    static Map<String, Integer> brackets(List<String> lore) {
        var best = new HashMap<String, Integer>();
        for (String line : lore) {
            var row = BRACKET.compiled().matcher(line.strip());
            if (row.matches()) best.put(canonical(row.group("crop")), row.group("dots").lastIndexOf('\u25CF') + 1);
        }
        return best;
    }

    static double reward(List<String> lore, boolean plot) {
        return reward(lore, plot, new LineMatcher(BONUS), new LineMatcher(HEADER));
    }

    static double reward(List<String> lore, boolean plot, LineMatcher bonus, LineMatcher header) {
        for (int i = 0; i < lore.size(); i++) {
            if (!plot && (i == 0 || !header.matches(lore.get(i - 1).strip()))) continue;
            var amount = bonus.of(lore.get(i).strip());
            if (amount != null) return value(amount);
        }
        return -1;
    }

    /** Store displayed thresholds and their included shift separately to avoid shifting twice. */
    record Table(NavigableMap<Integer, Integer> cuts, int included) {
        int percent(int pests) {
            var cut = cuts.floorEntry(pests);
            return cut == null ? 0 : cut.getValue();
        }
    }

    static Table infestation(List<String> lore) {
        var cuts = new TreeMap<Integer, Integer>();
        int included = 0;
        for (String line : lore) {
            var row = INFESTATION.compiled().matcher(line);
            if (!row.matches()) continue;
            int to = Integer.parseInt(row.group("to"));
            if (row.group("cut") == null) {
                cuts.put(to, 0);
                if (row.group("baseTo") != null) included = to - Integer.parseInt(row.group("baseTo"));
            } else {
                int cut = Integer.parseInt(row.group("cut"));
                if (cut <= 100) cuts.put(row.group("from") == null ? to : Integer.parseInt(row.group("from")), cut);
            }
        }
        return cuts.size() > 1 && cuts.firstEntry().getValue() == 0 ? new Table(cuts, included) : null;
    }
}
