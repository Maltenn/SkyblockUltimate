package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.*;

import static io.github.maltenn.skyblockultimate.features.garden.FortuneRead.*;
import static io.github.maltenn.skyblockultimate.features.garden.FortuneSnapshot.*;

/** One profile. Only the paired Stats lines can replace a menu total. */
final class FortuneBook {
    static final int FRESH = 30;
    static final int PLOT_GAIN = 3; // From plot lore. Wiki/patch notes win.
    // Below 100% Bonus Pest Chance. The recording of 2026-12-14 shows the row of 118%, one pest further. Menu wins.
    private static final Table DEFAULT = new Table(new TreeMap<>(Map.of(3, 0, 4, 5, 5, 15, 6, 30, 7, 50, 8, 75)), 0);
    private static final TitleMatch UPGRADES = new TitleMatch(FortunePatterns.UPGRADES);
    private static final String UNIVERSAL = "Farming";
    private final Map<String, Double> upgrades = new HashMap<>();
    private final Map<String, Upgrade> tiers = new HashMap<>();
    private FortuneSnapshot menu;
    private FortuneSnapshot tab;
    private Table table = DEFAULT;
    /** Bonus Pest Chance as last read, in the menu or the tab list. */
    private Double chance;
    private double bestiary;
    private double plot = PLOT_GAIN;
    private Anita anita;
    /** Best contest medal per crop from Anita's list. */
    private final Map<String, Integer> brackets = new TreeMap<>();
    private String petName = "";
    private Gear pet = Gear.EMPTY;

    FortuneSnapshot menu() { return menu; }
    Anita anita() { return anita; }
    Map<String, Integer> brackets() { return brackets; }
    /** The Crop Upgrade as last read at the Desk, null when it never was. */
    Upgrade upgrade(String crop) { return tiers.get(canonical(crop)); }
    double plot() { return plot; }
    void clearTab() { tab = null; }

    void accept(FortuneSnapshot read) {
        if (read.chance() != null) chance = read.chance();
        if (read.source() == Source.TAB) tab = read;
        else menu = read;
    }

    boolean read(Menu screen, String activePet, long now) {
        var snapshot = equipment(screen, now);
        if (snapshot != null) {
            accept(snapshot);
            return true;
        }
        boolean crops = UPGRADES.test(screen.title().strip());
        boolean shop = ShopRead.ANITA_MENU.test(screen.title().strip());
        boolean plots = PestFinder.CONFIGURE_MENU.test(screen.title());
        boolean pets = screen.type().equals("pets") && !activePet.isBlank();
        boolean changed = false;
        Map<String, Double> refined = null;
        // Most menus are not ours, and every item name is asked. One matcher does them all.
        var extra = new LineMatcher(FortunePatterns.EXTRA);
        var garden = new LineMatcher(FortunePatterns.GARDEN);
        var upgrade = new FortuneRead.UpgradeLines();
        var bonusLine = new LineMatcher(FortunePatterns.BONUS);
        var header = new LineMatcher(FortunePatterns.HEADER);
        for (var item : screen.items()) {
            String name = item.name();
            var lore = item.lore();
            if (crops) {
                var tier = upgrade.read(item);
                if (tier != null) {
                    upgrades.put(canonical(name), tier.fortune());
                    tiers.put(canonical(name), tier);
                    changed = true;
                }
            } else if (shop && extra.matches(name.strip())) {
                var offer = FortuneRead.anita(lore);
                if (offer != null) {
                    anita = offer;
                    changed = true;
                }
            } else if (shop && FortuneRead.matches(FortunePatterns.BRACKETS, name)) {
                var read = FortuneRead.brackets(lore);
                brackets.putAll(read);
                changed |= !read.isEmpty();
            } else if (pets && (name.equals(activePet) || name.endsWith("] " + activePet))) {
                pet = gear(lore);
                petName = activePet;
                changed = true;
            } else if (plots || garden.matches(name.strip())) {
                double bonus = reward(lore, plots, bonusLine, header);
                if (bonus >= 0) {
                    if (plots) plot = bonus;
                    else bestiary = bonus;
                    changed = true;
                }
            } else if (name.contains("Fortune") && menu != null) {
                var precise = detail(item);
                if (precise != null) {
                    if (refined == null) refined = new HashMap<>(menu.stats());
                    refined.put(precise.getKey(), precise.getValue());
                }
            } else if (name.contains("Infestation")) {
                var read = infestation(lore);
                if (read != null) {
                    table = read;
                    changed = true;
                }
            }
        }
        if (refined != null) {
            menu = new FortuneSnapshot(Source.MENU, menu.time(), refined, menu.armor(), menu.equipment(), menu.chance());
            changed = true;
        }
        return changed;
    }

    private boolean fresh(long now) {
        return tab != null && now >= tab.time() && now - tab.time() < FRESH;
    }

    Double universal(long now) {
        if (fresh(now) && tab.stats().containsKey(UNIVERSAL)) return tab.stats().get(UNIVERSAL);
        return menu == null ? null : menu.stats().get(UNIVERSAL);
    }

    static Total total(FortuneSnapshot read, String crop, long now) {
        if (read == null) return null;
        Double base = read.stats().get(UNIVERSAL);
        Double extra = read.stats().get(canonical(crop));
        return base == null || extra == null ? null :
                new Total(base + extra, read.source(), Math.max(0, now - read.time()));
    }

    Total trueFortune(String crop, long now, String prefer) {
        var live = fresh(now) ? total(tab, crop, now) : null;
        if (live != null && !prefer.equals("menu")) return live;
        var saved = total(menu, crop, now);
        return saved != null ? saved : live;
    }

    int penaltyPercent(long pests) {
        int shift = chance == null ? 0 : (int) (chance / 100);
        int included = chance == null ? 0 : table.included();
        return table.percent(Math.clamp(pests, 0, Integer.MAX_VALUE - 1000) - shift + included);
    }

    /** @param inTool, @param inArmor what of the two their reforges and gems give */
    record Live(Gear tool, Gear armor, String pet, long plots, long pestBonus, FortuneParts inTool, FortuneParts inArmor) {
        static final Live EMPTY = new Live(Gear.EMPTY, null, "", 0, 0);

        Live(Gear tool, Gear armor, String pet, long plots, long pestBonus) {
            this(tool, armor, pet, plots, pestBonus, FortuneParts.NONE, FortuneParts.NONE);
        }
    }

    Breakdown breakdown(String crop, Total total, Live live) {
        var rows = new ArrayList<Row>();
        var parts = live.inTool().plus(live.inArmor());
        add(rows, "Tool", live.tool().amount(crop) - live.inTool().reforge() - live.inTool().gems());
        Gear armor = live.armor() != null ? live.armor() : menu == null ? Gear.EMPTY : menu.armor();
        add(rows, "Armor", armor.amount(crop) - live.inArmor().reforge() - live.inArmor().gems());
        add(rows, "Reforges", parts.reforge());
        add(rows, "Gems", parts.gems());
        if (menu != null) add(rows, "Equipment", menu.equipment().amount(crop));
        if (petName.equals(live.pet())) add(rows, "Pet", pet.amount(crop));
        add(rows, "Crop upgrade", upgrades.getOrDefault(canonical(crop), 0d));
        if (anita != null) add(rows, "Anita", anita.current());
        add(rows, "Plots", plot * live.plots());
        add(rows, "Pest bestiary", bestiary);
        add(rows, "Pesthunter bonus", live.pestBonus());
        double known = 0;
        for (Row row : rows) known += row.amount();
        double other = total.value() - known;
        if (Math.abs(other) >= 0.5) add(rows, "Other", other);
        rows.sort(Comparator.comparingDouble((Row row) -> Math.abs(row.amount())).reversed());
        return new Breakdown(List.copyOf(rows), other);
    }

    private static void add(List<Row> rows, String label, double amount) {
        if (amount != 0) rows.add(new Row(label, amount));
    }

    // A presence label distinguishes a printed zero from Tracker.total's unknown zero.
    private static void saveStats(Tracker tracker, String prefix, Map<String, Double> stats) {
        var present = new StringJoiner(",");
        stats.forEach((name, amount) -> {
            tracker.replace(prefix + "." + id(name), amount);
            present.add(name);
        });
        tracker.setLabel(prefix, present.toString());
    }

    private static Map<String, Double> loadStats(Tracker tracker, String prefix) {
        var stats = new HashMap<String, Double>();
        for (String name : tracker.label(prefix).orElse("").split(",")) {
            if (CROPS.contains(name) || UNIVERSAL.equals(name)) stats.put(name, tracker.total(prefix + "." + id(name)));
        }
        return stats;
    }

    void save(Tracker tracker) {
        if (menu != null) {
            saveStats(tracker, "menu.total", menu.stats());
            saveStats(tracker, "armor", menu.armor().stats());
            saveStats(tracker, "equipment", menu.equipment().stats());
            tracker.replace("menu.time", menu.time());
        }
        saveChance(tracker);
        saveStats(tracker, "upgrade", upgrades);
        tiers.forEach((crop, tier) -> {
            tracker.replace("tier." + id(crop), tier.tier());
            tracker.replace("tiers." + id(crop), tier.max());
        });
        var medals = new StringJoiner(",");
        brackets.forEach((crop, rank) -> medals.add(crop + "=" + rank));
        if (!brackets.isEmpty()) tracker.setLabel("brackets", medals.toString());
        saveStats(tracker, "pet", pet.stats());
        tracker.setLabel("pet.name", petName);
        tracker.replace("plot", plot);
        tracker.replace("bestiary", bestiary);
        if (anita != null) {
            tracker.replace("anita", anita.current());
            tracker.replace("gain", anita.gain());
            tracker.replace("tickets", anita.tickets());
            tracker.setLabel("medals", anita.medals());
        }
        if (table != DEFAULT) {
            tracker.replace("included", table.included());
            int index = 0;
            for (var entry : table.cuts().entrySet()) {
                tracker.replace("pests." + index, entry.getKey());
                tracker.replace("cut." + index++, entry.getValue());
            }
            tracker.replace("cuts", index);
        }
    }

    /** The tab list says it all the time, so only a new one is written. */
    void saveChance(Tracker tracker) {
        if (chance == null || tracker.label("chance").isPresent() && tracker.total("chance") == chance) return;
        tracker.replace("chance", chance);
        tracker.setLabel("chance", "read");
    }

    static FortuneBook restore(Tracker tracker) {
        var book = new FortuneBook();
        var stats = loadStats(tracker, "menu.total");
        double chance = tracker.total("chance");
        // Saves from before the label have it with a menu only, and -1 for a menu without it.
        if (chance >= 0 && (!stats.isEmpty() || tracker.label("chance").isPresent())) book.chance = chance;
        if (!stats.isEmpty()) book.menu = new FortuneSnapshot(Source.MENU, (long) tracker.total("menu.time"),
                stats, new Gear(loadStats(tracker, "armor")), new Gear(loadStats(tracker, "equipment")),
                book.chance);
        book.upgrades.putAll(loadStats(tracker, "upgrade"));
        book.upgrades.forEach((crop, fortune) -> {
            int max = (int) tracker.total("tiers." + id(crop));
            if (max > 0) book.tiers.put(crop, new Upgrade((int) tracker.total("tier." + id(crop)), max, fortune));
        });
        for (String row : tracker.label("brackets").orElse("").split(",")) {
            int split = row.length() - 2;
            if (split > 0 && row.charAt(split) == '=' && CROPS.contains(row.substring(0, split))) {
                int rank = Character.digit(row.charAt(split + 1), 10);
                if (rank >= 0 && rank < CropMedals.NAMES.size()) book.brackets.put(row.substring(0, split), rank);
            }
        }
        book.pet = new Gear(loadStats(tracker, "pet"));
        book.petName = tracker.label("pet.name").orElse("");
        if (tracker.total("plot") > 0) book.plot = tracker.total("plot");
        book.bestiary = tracker.total("bestiary");
        if (tracker.total("gain") > 0) book.anita = new Anita(tracker.total("anita"), tracker.total("gain"),
                tracker.label("medals").orElse(""), (long) tracker.total("tickets"));
        int size = (int) tracker.total("cuts");
        if (size > 1 && size <= 100) {
            var cuts = new TreeMap<Integer, Integer>();
            for (int i = 0; i < size; i++) cuts.put((int) tracker.total("pests." + i), (int) tracker.total("cut." + i));
            book.table = new Table(cuts, (int) tracker.total("included"));
        }
        return book;
    }
}
