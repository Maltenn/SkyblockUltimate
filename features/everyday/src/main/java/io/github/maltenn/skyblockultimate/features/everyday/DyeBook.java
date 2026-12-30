package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.features.everyday.DyeTable.*;
import java.time.InstantSource;
import java.util.*;

/** What the mod knows about the player's dyes: its own counts, those of other features, and Vincent's menus. */
final class DyeBook {
    static final Id TRACKER = Id.of("everyday.dyes");
    static final String BOOST = "boost", GUIDE = "guide", FOUND = "found.";
    private static final ValueKey<AttributeLevels> ATTRIBUTES = ValueKey.of("foraging.attr_table", AttributeLevels.class);
    private static final ValueKey<Long> CHOCOLATE = ValueKey.of("items.chocolate_balance", Long.class);
    private static final double PER_LEVEL = .1;

    /** An RNG meter: whether it was ever seen, and whether this dye is picked in it. */
    record MeterState(long xp, boolean read, boolean picked) {}

    /**
     * @param done by {@link Source#key}
     * @param had how many of a dye the player got, by id
     * @param held where one lies now, by id
     * @param balance what is there of the currency of a bought one, by the currency
     * @param boosts by id, 2 or 3
     * @param seen Vincent said so himself
     * @param rotation the worked out rotation has not been proven wrong
     */
    record Facts(Map<String, Long> done, Map<String, Long> had, Map<String, String> held, Map<String, MeterState> meters,
                 Map<String, Long> balance, OptionalDouble magicFind, double extra, int year, Map<String, Integer> boosts,
                 boolean seen, boolean rotation, boolean guide, boolean market, Map<String, Double> prices, Map<String, Double> usual) {
        DyePlan.Bonus bonus(Dye dye) {
            return new DyePlan.Bonus(magicFind.orElse(0), extra, boosts.getOrDefault(dye.id(), 1));
        }

        boolean has(Dye dye) { return had.getOrDefault(dye.id(), 0L) > 0 || held.containsKey(dye.id()); }
    }

    private final Trackers trackers;
    private final Tracker own;
    private final Values values;
    private final Settings settings;
    private final Prices prices;
    private final InventoryQuery inventory;
    private final InstantSource clock;
    private String logText = "";
    private Map<String, Long> logged = Map.of();

    DyeBook(Trackers trackers, Values values, Settings settings, Prices prices, InventoryQuery inventory, InstantSource clock) {
        this.trackers = trackers;
        this.own = trackers.tracker(TRACKER);
        this.values = values;
        this.settings = settings;
        this.prices = prices;
        this.inventory = inventory;
        this.clock = clock;
    }

    int year() { return SkyblockCalendar.at(clock.instant()).year(); }

    // --- what Dyes writes ---

    void menu(Menu menu) {
        int year = year();
        var boosts = DyeMenus.boosts(menu, year);
        if (!boosts.isEmpty()) {
            // His shop has several pages.
            var all = new TreeMap<>(boosts(year));
            all.putAll(boosts);
            own.setLabel(BOOST, year + "|" + write(all));
        }
        var had = DyeMenus.had(menu);
        if (!had.isEmpty()) {
            var all = new TreeMap<>(own.label(GUIDE).map(DyeBook::read).orElse(Map.of()));
            all.putAll(had);
            own.setLabel(GUIDE, write(all));
            // The guide knows about those too.
            for (String id : had.keySet()) if (own.total(FOUND + id) > 0) own.replace(FOUND + id, 0);
        }
    }

    private Map<String, Integer> boosts(int year) {
        String[] saved = own.label(BOOST).orElse("").split("\\|", 2);
        return saved.length == 2 && saved[0].equals(Integer.toString(year)) ? read(saved[1]) : Map.of();
    }

    private static String write(Map<String, Integer> all) {
        var text = new StringJoiner(",");
        all.forEach((id, n) -> text.add(id + ":" + n));
        return text.toString();
    }

    private static Map<String, Integer> read(String text) {
        var all = new LinkedHashMap<String, Integer>();
        for (String part : text.split(",")) {
            String[] pair = part.split(":", 2);
            if (pair.length == 2 && pair[1].matches("\\d{1,6}") && DyeTable.byId(pair[0]).isPresent()) {
                all.put(pair[0], Integer.parseInt(pair[1]));
            }
        }
        return all;
    }

    // --- what the page reads ---

    Facts read() {
        int year = year();
        var seen = boosts(year);
        var worked = new LinkedHashMap<String, Integer>();
        DyeYears.of(year).forEach((name, times) -> DyeTable.byName(name + " Dye").ifPresent(dye -> worked.put(dye.id(), times)));
        boolean rotation = worked.entrySet().containsAll(seen.entrySet());
        var done = new HashMap<String, Long>();
        var meters = new HashMap<String, MeterState>();
        var now = new HashMap<String, Double>();
        var usual = new HashMap<String, Double>();
        for (Dye dye : DyeTable.ALL) {
            for (Source source : dye.sources()) done.put(source.key(), done(source));
            dye.meter().ifPresent(meter -> meters.put(dye.id(), meter(dye, meter)));
            price(dye.id(), now, usual);
            for (Source source : dye.sources()) if (source.own().startsWith("item:")) price(source.own().substring(5), now, usual);
        }
        var guide = own.label(GUIDE).map(DyeBook::read).orElse(Map.of());
        var log = logged();
        var had = new HashMap<String, Long>();
        for (Dye dye : DyeTable.ALL) {
            long mine = guide.getOrDefault(dye.id(), 0) + Math.round(own.total(FOUND + dye.id()));
            long most = Math.max(mine, log.getOrDefault(dye.id(), 0L));
            if (most > 0) had.put(dye.id(), most);
        }
        var balance = new HashMap<String, Long>();
        values.get(SkyblockValues.BITS).ifPresent(bits -> balance.put("Bits", bits));
        values.get(CHOCOLATE).ifPresent(chocolate -> balance.put("Chocolate", chocolate));
        return new Facts(done, had, held(), meters, balance, magicFind(), miracle(), year, rotation ? worked : seen, !seen.isEmpty(),
                rotation, !guide.isEmpty(), prices.valuation() != Valuation.NPC, now, usual);
    }

    private void price(String id, Map<String, Double> now, Map<String, Double> usual) {
        prices.lowestBin(id).ifPresent(price -> now.put(id, price));
        prices.averageBin(id, 1).ifPresent(price -> usual.put(id, price));
    }

    private long done(Source source) {
        double sum = 0;
        boolean counted = false;
        for (Count count : source.counts()) {
            if (count instanceof Count.Total total) {
                var tracker = trackers.tracker(Id.of(total.tracker()));
                for (String counter : total.counters()) sum += tracker.total(counter);
            } else if (!counted) {
                counted = true;
                sum += own.total(source.key());
            }
        }
        return Math.max(0, Math.round(sum));
    }

    /** Dungeons keep all floors in one tracker, a label each: score, goal and the drop. */
    private MeterState meter(Dye dye, Meter meter) {
        var tracker = trackers.tracker(Id.of(meter.tracker()));
        if (meter.label().isEmpty()) {
            String drop = tracker.label("drop").orElse("");
            long xp = Math.round(tracker.total("xp"));
            return new MeterState(Math.clamp(xp, 0, meter.goal()), xp > 0 || !drop.isEmpty(), drop.equalsIgnoreCase(dye.item()));
        }
        String[] parts = tracker.label(meter.label()).orElse("").split("\\|", 3);
        if (parts.length < 3 || !parts[0].matches("\\d{1,15}")) return new MeterState(0, false, false);
        return new MeterState(Math.clamp(Long.parseLong(parts[0]), 0, meter.goal()), true, parts[2].equalsIgnoreCase("!" + dye.item()));
    }

    private OptionalDouble magicFind() {
        double typed = settings.get(Dyes.MAGIC_FIND);
        if (typed >= 0) return OptionalDouble.of(typed);
        // The rates of Diana's mobs keep what the stats menu says.
        try {
            var label = trackers.tracker(Id.of("diana_rates")).label("menu_magic_find");
            double found = label.isEmpty() ? -1 : Double.parseDouble(label.get());
            return found >= 0 && Double.isFinite(found) ? OptionalDouble.of(found) : OptionalDouble.empty();
        } catch (NumberFormatException e) {
            return OptionalDouble.empty();
        }
    }

    private double miracle() {
        return values.get(ATTRIBUTES).stream().flatMap(table -> table.byShard().values().stream())
                .filter(level -> level.name().equals("Miracle Chance") && level.enabled()).mapToDouble(level -> level.level() * PER_LEVEL)
                .findFirst().orElse(0);
    }

    private Map<String, Long> logged() {
        String text = trackers.tracker(Id.of("collection_log")).label("log").orElse("");
        if (text.equals(logText)) return logged;
        logText = text;
        var all = new HashMap<String, Long>();
        CollectionBook.load(text).ifPresent(book -> {
            for (Dye dye : DyeTable.ALL) {
                long count = CollectionCatalog.bundled().findById(dye.id()).stream().flatMap(slot -> book.slot(slot.key()).stream())
                        .mapToLong(CollectionBook.Entry::count).sum();
                count += book.discovered().values().stream().filter(found -> found.name().equalsIgnoreCase(dye.item()))
                        .mapToLong(CollectionBook.Found::count).sum();
                if (count > 0) all.put(dye.id(), count);
            }
        });
        return logged = all;
    }

    private Map<String, String> held() {
        var all = new HashMap<String, String>();
        values.get(IslandChestStock.STOCK).ifPresent(stock -> stock.chests().forEach(chest -> chest.entries()
                .forEach(entry -> held(all, entry.id(), "Island chest"))));
        values.get(StorageStock.STOCK).ifPresent(stock -> stock.pages().forEach(page -> page.entries()
                .forEach(entry -> held(all, entry.priceKey(), place(page.storage()) + " " + page.number()))));
        inventory.contains(item -> {
            held(all, item.id(), "Inventory");
            return false;
        });
        return all;
    }

    /** {@code Ender Chest} for {@code ender_chest}. */
    private static String place(String storage) {
        var words = new StringJoiner(" ");
        for (String word : storage.split("_")) if (!word.isEmpty()) words.add(Character.toUpperCase(word.charAt(0)) + word.substring(1));
        return words.toString();
    }

    private static void held(Map<String, String> all, String id, String where) {
        if (DyeTable.byId(id).isPresent()) all.put(id, where);
    }
}
