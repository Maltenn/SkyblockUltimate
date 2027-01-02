package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemLocks;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.MenuSearch;
import io.github.maltenn.skyblockultimate.api.item.Prestige;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPages;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.CleanRules.Said;
import io.github.maltenn.skyblockultimate.features.items.CleanRules.Verdict;
import io.github.maltenn.skyblockultimate.features.items.CleanStock.Held;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * {@code /sbu clean}: everything the mod remembers the player owns, with what to do about each and why. What it knows
 * comes from the places the player opened; nothing is moved, sold or clicked for them.
 */
@RegisterFeature(id = "items.clean_out")
public final class CleanOut implements Feature {
    /** Smaller sums are only counted in one line. */
    public static final Setting<Long> MIN_VALUE = Setting.wholeNumber("items.clean_out.min_value", 50_000, 0, 1_000_000_000);

    private static final List<ValueKey<SkyblockItem>> IN_USE = List.of(SkyblockValues.HELD_ITEM, SkyblockValues.ARMOR_HELMET,
            SkyblockValues.ARMOR_CHESTPLATE, SkyblockValues.ARMOR_LEGGINGS, SkyblockValues.ARMOR_BOOTS);
    private static final Optional<SlotDecoration> MARK = Optional.of(SlotDecoration.outline(0xFFFFAA00));
    private static final String SAID = "said";
    private static final int MOST_SAID = 500;
    private static final int LOOK_TICKS = 20;
    private static final long DAY = 86_400_000, MARKED = 15 * 60_000;
    private static final ItemUpgrades NONE = new ItemUpgrades() {
        @Override public List<List<UpgradeCost>> starCosts(String id) { return List.of(); }
        @Override public Optional<Prestige> prestige(String id) { return Optional.empty(); }
        @Override public Optional<String> previousTier(String id) { return Optional.empty(); }
    };

    record Line(Held held, Verdict verdict) {}

    /** Rows whose slots are outlined, across warps. */
    private static final class Marks {
        private final Map<String, Held> rows = new LinkedHashMap<>();
        private long until;
    }

    private static final Kept<Marks> MARKS = new Kept<>(Marks::new);

    private Values values;
    private Settings settings;
    private Prices prices;
    private Recipes recipes;
    private ItemUpgrades upgrades;
    private InstantSource clock;
    private Trackers trackers;
    private Tracker tracker;
    private RankedPages pages;
    private MenuPanels panels;
    private SkyblockState game;
    private SlotOverlays overlays;
    private ChestMarks chests;
    private StorageStore store;
    private StoragePlaces places;
    private Marks marks;
    private CleanDays days;
    private Map<String, Said> said = new LinkedHashMap<>();
    private Map<Integer, SkyblockItem> inventory = Map.of();
    private boolean carriedKnown;
    /** What was last noted: gear on the storage pages and with the player, each by what {@link CleanDays} calls it. */
    private Map<String, Integer> stored = Map.of(), carried = Map.of();
    private long storedVersion;
    private KeptItems wardrobe;
    private String profile;
    private long edits;
    private Object seen;
    private List<Line> lines = List.of();
    private long version;
    private Set<Integer> marked = Set.of();
    private String markedTitle = "";

    @Override
    public void activate(FeatureContext context) {
        StorageReading.READING.join(context);
        EquipmentReading.READING.join(context);
        SackCounts.READING.join(context);
        AccessoryStore.READING.join(context);
        MuseumReading.READING.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        recipes = context.service(Recipes.class);
        var known = ItemValue.upgrades(context);
        upgrades = known == null ? NONE : known;
        clock = context.service(InstantSource.class);
        trackers = context.service(Trackers.class);
        tracker = trackers.tracker(context.featureId());
        pages = context.service(RankedPages.class);
        panels = context.service(MenuPanels.class);
        game = context.service(SkyblockState.class);
        overlays = context.service(SlotOverlays.class);
        chests = ChestMarks.of(values);
        store = StorageStore.open(context, () -> { });
        places = new StoragePlaces(context, store, context.service(MenuSearch.class));
        marks = MARKS.open(context);
        inventory = Map.of();
        context.on(InventorySnapshot.class, event -> {
            inventory = event.slots();
            carriedKnown = true;
        });
        context.on(PricesUpdated.class, event -> {
            places.repriced();
            edits++;
        });
        context.own(settings.onChange(MIN_VALUE, ignored -> edits++));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresentOrElse(this::load, this::hide)));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::load);
        // Asked for what is on the screen alone: there is no card.
        context.own(panels.add(context.featureId(), this::outline));
        context.own(overlays.addMenuSlots(context.featureId(), (item, menu) ->
                marked.contains(item.slot()) && menu.title().equals(markedTitle) ? MARK : Optional.empty()));
        context.own(context.service(ModCommands.class).add(context.featureId(), "clean", new ModCommands.Command() {
            @Override public String run(String input) { return command(input.strip()); }
            @Override public List<String> suggest(String typed) { return List.of("mark", "stop"); }
        }));
        context.scheduler().every(LOOK_TICKS, this::tick);
    }

    private void hide() {
        profile = null;
        days = null;
        said = new LinkedHashMap<>();
        lines = List.of();
        seen = null;
        marked = Set.of();
        version++;
    }

    private void load(String id) {
        if (id.equals(profile)) return;
        profile = id;
        days = new CleanDays(tracker);
        // Noted anew: these belong to the profile before.
        stored = carried = Map.of();
        storedVersion = -1;
        said = new LinkedHashMap<>();
        for (String line : tracker.label(SAID).orElse("").split("\n")) {
            if (line.startsWith("+")) said.put(line.substring(1), Said.KEEP);
            else if (line.startsWith("-")) said.put(line.substring(1), Said.SPARE);
        }
        marks = MARKS.of(values);
        edits++;
    }

    private void tick() {
        if (days == null) return;
        // An item on its way from a page to the inventory lies in both or in neither.
        if (game.menu().isEmpty()) watch();
        if (!marks.rows.isEmpty() && clock.millis() > marks.until) stop();
    }

    /** Notes which gear there is and which of it is in use. The Rift has things of its own, so it counts for nothing. */
    private void watch() {
        if (values.get(SkyblockValues.ISLAND).isEmpty() || inRift()) return;
        boolean fresh = days.day(clock.millis() / DAY);
        var kept = values.get(KeptItems.WARDROBE).orElse(null);
        if (storedVersion != store.version() || kept != wardrobe) {
            storedVersion = store.version();
            wardrobe = kept;
            stored = stored();
            fresh = true;
        }
        var now = new HashMap<String, Integer>();
        for (var item : inventory.values()) CleanDays.key(item).ifPresent(key -> CleanDays.add(now, key, item.count()));
        if (fresh || !now.equals(carried)) {
            carried = Map.copyOf(now);
            stored.forEach((key, count) -> CleanDays.add(now, key, count));
            days.see(now, carriedKnown);
        }
        var used = new HashSet<String>();
        for (var key : IN_USE) values.get(key).flatMap(CleanDays::key).ifPresent(used::add);
        values.get(KeptItems.EQUIPMENT).ifPresent(worn -> worn.items().forEach(item -> used.add(CleanDays.worn(item.id()))));
        days.use(used);
    }

    private Map<String, Integer> stored() {
        var all = new HashMap<String, Integer>();
        if (store.ready()) for (var page : store.pages()) {
            if (page.id().kind() == StorageLayout.Kind.RIFT) continue;
            for (var slot : page.slots()) if (slot.skyblockId().isPresent()) {
                CleanDays.key(slot.details().flatMap(StoragePage.Details::fingerprint),
                        ItemFacts.plain(slot.skyblockId().get(), slot.name(), slot.tip(), 1)).ifPresent(key -> CleanDays.add(all, key, slot.count()));
            }
        }
        if (wardrobe != null) wardrobe.items().forEach(item -> item.fingerprint().ifPresent(key -> CleanDays.add(all, key, 1)));
        return all;
    }

    CleanDays.Age age(Held held) { return days == null ? CleanDays.Age.NEW : days.age(CleanDays.key(held.print(), held.words()), held.id()); }

    // The command.

    private String command(String words) {
        if (profile == null) throw new IllegalArgumentException("Your SkyBlock profile is not known yet. Try again in a moment.");
        return switch (words) {
            case "" -> pages.open(new CleanPage(this)) ? "" : "Can't open it right now";
            case "mark" -> {
                look();
                var out = lines.stream().filter(this::shown).filter(line -> line.verdict.group().out()).map(Line::held).toList();
                if (out.isEmpty()) yield "Nothing to clear out";
                mark(out);
                yield "Marked " + out.size() + (out.size() == 1 ? " item" : " items") + " in your menus. Stop: /sbu clean stop";
            }
            case "stop" -> {
                boolean some = !marks.rows.isEmpty();
                stop();
                yield some ? "Marks removed" : "Nothing is marked";
            }
            default -> throw new IllegalArgumentException("Type /sbu clean, /sbu clean mark or /sbu clean stop");
        };
    }

    // What there is and what to do with it.

    /** Judges again when something changed since. */
    void look() {
        if (profile == null) return;
        // In the Rift the player carries other things, and what they left behind stays as it was.
        places.look(!inRift(), inRift());
        watch();
        var fees = SaleFees.of(values);
        var now = List.of(places.version(), store.version(), edits, recipes.version(), prices.valuation(), days.version(), fees,
                shopping(), kits(), settings.get(ItemLocks.LOCKED), inventory,
                values.get(MuseumNeeds.KEY).map(System::identityHashCode).orElse(0), coop());
        if (now.equals(seen)) return;
        seen = now;
        version++;
        var all = CleanStock.of(places, store);
        var slots = SlotSet.parse(settings.get(SlotLock.PER_PROFILE)
                ? trackers.tracker(Id.of("items.slot_lock")).label("slots").orElseGet(() -> settings.get(SlotLock.SLOTS))
                : settings.get(SlotLock.SLOTS));
        var reserved = new CleanReserved(settings, prices, recipes, KitBook.load(kits()).kits(), shopping(), slots, inventory, all);
        var bag = values.get(KeptItems.ACCESSORIES).filter(kept -> kept.unread() == 0)
                .map(kept -> kept.items().stream().map(KeptItems.Item::id).collect(Collectors.toSet())).orElse(null);
        var rules = new CleanRules(new CleanRules.Known(prices, upgrades, fees, settings.get(BulkSell.MIN_GAIN_PERCENT),
                DungeonSalvage.rules(settings), settings.get(Museum.RESALE), values.get(MuseumNeeds.KEY).orElse(null), bag, coop(),
                held -> Optional.ofNullable(said.get(held.row())), reserved::of, this::age), all);
        lines = all.stream().map(held -> new Line(held, rules.judge(held)))
                .sorted(Comparator.comparingDouble((Line line) -> -line.verdict.coins())
                        .thenComparing(line -> line.held.spots().getFirst().place().label()).thenComparing(line -> line.held.name())).toList();
    }

    private String shopping() { return ShoppingListBook.restore(trackers.tracker(Id.of("shopping_list"))); }

    private String kits() { return trackers.tracker(Id.of("items.kits")).label("kits").orElse(""); }

    /** Whether it is worth a row. What has no price could be worth a lot, so only small sums are left out. */
    boolean shown(Line line) {
        var group = line.verdict.group();
        double coins = line.verdict.coins();
        return group == CleanRules.Group.ALTAR || group == CleanRules.Group.DONATE || group == CleanRules.Group.SALVAGE || coins >= settings.get(MIN_VALUE)
                || said.containsKey(line.held.row()) || coins <= 0 && (group == CleanRules.Group.CHECK || line.held.gear());
    }

    void say(Held held, Said word) {
        if (profile == null) return;
        if (word == null) said.remove(held.row());
        else {
            said.remove(held.row());
            said.put(held.row(), word);
        }
        while (said.size() > MOST_SAID) said.remove(said.keySet().iterator().next());
        tracker.setLabel(SAID, said.entrySet().stream().map(e -> (e.getValue() == Said.KEEP ? "+" : "-") + e.getKey()).collect(Collectors.joining("\n")));
        edits++;
        look();
    }

    Optional<Said> said(Held held) { return Optional.ofNullable(said.get(held.row())); }

    // Marks.

    void mark(List<Held> held) {
        held.forEach(each -> marks.rows.put(each.row(), each));
        marks.until = clock.millis() + MARKED;
        refresh();
    }

    void unmark(Held held) {
        marks.rows.remove(held.row());
        refresh();
    }

    private void stop() {
        marks.rows.clear();
        refresh();
    }

    boolean isMarked(Held held) { return marks.rows.containsKey(held.row()); }

    private void refresh() {
        version++;
        panels.refresh();
        overlays.refreshMarks();
    }

    private Element outline(MenuContents contents) {
        var before = marked;
        marked = Set.of();
        var menu = contents.menu().orElse(null);
        if (menu != null && profile != null && !marks.rows.isEmpty()) {
            if (StorageLayout.overview(menu.title())) {
                var slots = new HashSet<Integer>();
                for (var held : marks.rows.values()) for (var spot : held.spots()) {
                    OptionalInt slot = MenuMarks.overview(spot.place().page());
                    slot.ifPresent(slots::add);
                }
                marked = slots;
            } else if (StorageLayout.page(menu.title()).isPresent() || MenuMarks.keeps(menu)) {
                marked = MenuMarks.slots(menu, contents.items(), this::wanted);
            }
            markedTitle = menu.title();
        }
        if (!marked.equals(before)) overlays.refreshMarks();
        return Element.EMPTY;
    }

    private boolean wanted(SkyblockItem item) {
        String print = item.uuid().filter(id -> !id.isBlank()).map(StorageStock::fingerprint).orElse("");
        String key = prices.priceKey(item);
        for (var held : marks.rows.values()) {
            if (held.print().isPresent() ? held.print().get().equals(print) : held.key().equals(key) || held.id().equals(key)) return true;
        }
        return false;
    }

    /** Outlines the island chests that hold it, as {@code /sbu find} does. */
    void outlineChests(Held held) {
        if (!atHome()) return;
        var hits = new ArrayList<ChestSearch.Hit>();
        for (var spot : held.spots()) if (spot.place().chest() != null) hits.add(new ChestSearch.Hit(spot.place().chest(), spot.count()));
        if (!hits.isEmpty()) chests.show(hits);
    }

    // For the page.

    List<Line> lines() { return lines; }
    long version() { return version; }
    boolean atHome() { return IslandChests.home(values) && chests.available(); }
    boolean inRift() { return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals(Islands.id("rift")); }
    boolean coop() { return values.get(SkyblockValues.COOP).orElse(false); }
    long now() { return clock.millis(); }
    long old() { return StorageBrowser.stale(settings); }

    /** What makes the sums less than certain: prices that are missing or old. Nothing on Ironman, which sells to NPCs. */
    List<String> priceNotes() {
        if (prices.valuation() == Valuation.NPC) return List.of();
        if (prices.bazaarUpdated().isEmpty() && prices.lowestBinUpdated().isEmpty()
                && lines.stream().allMatch(line -> line.verdict.coins() <= 0)) return List.of("No prices yet");
        return Stream.of(FairPrice.bazaarNote(prices, clock.instant()), FairPrice.ageNote(prices, clock.instant()))
                .flatMap(Optional::stream).toList();
    }

    int neverOpened() { return store.unseen().size(); }
}
