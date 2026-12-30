package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.MenuSearch;
import io.github.maltenn.skyblockultimate.api.item.SavedKits;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPages;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.KitFinder.Check;
import io.github.maltenn.skyblockultimate.features.items.KitFinder.Found;
import io.github.maltenn.skyblockultimate.features.items.KitFinder.Pet;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Named sets of what the player carries. {@code /sbu kit save fishing} remembers the tools, weapons, worn gear and
 * consumables of this moment; {@code /sbu kit fishing} says later what is missing and where each thing lies, and marks
 * it in the storage menus until the player has everything. Nothing is ever moved or clicked.
 */
@RegisterFeature(id = "items.kits")
public final class Kits implements Feature {
    public static final Setting<Boolean> PANEL = Setting.toggle("items.kits.panel", true);
    /** The kit being fetched and how many of its things are missing, while one is. */
    public static final ValueKey<String> KIT = ValueKey.of("items.kit", String.class);
    public static final ValueKey<Long> MISSING = ValueKey.of("items.kit_missing", Long.class);
    static final Set<String> VERBS = Set.of("save", "add", "stop", "delete", "remove", "rename", "edit", "list");

    private static final ValueKey<String> PET_NAME = ValueKey.of("pet.name", String.class);
    private static final ValueKey<String> PET_RARITY = ValueKey.of("pet.rarity", String.class);
    private static final List<ValueKey<SkyblockItem>> ARMOR = List.of(SkyblockValues.ARMOR_HELMET,
            SkyblockValues.ARMOR_CHESTPLATE, SkyblockValues.ARMOR_LEGGINGS, SkyblockValues.ARMOR_BOOTS);
    private static final Optional<SlotDecoration> MARK = Optional.of(SlotDecoration.outline(0xFF55FFFF));
    private static final String LABEL = "kits";
    private static final int LOOK_TICKS = 10;
    /** A fetch without any progress for this long is forgotten. */
    private static final long PATIENCE = 15 * 60_000;
    /** Looks without a menu before it says that the rest cannot be found: an item may still be on its way. */
    private static final int SURE = 6;

    /** What is being fetched, across warps. */
    private static final class Fetch {
        private String kit = "";
        private long until;
        private int fewest;
        private boolean got;
        private int stuck;
    }

    private static final Kept<Fetch> FETCH = new Kept<>(Fetch::new);

    private Values values;
    private Settings settings;
    private Prices prices;
    private InstantSource clock;
    private InventoryQuery inventory;
    private SkyblockState state;
    private Alerts alerts;
    private Tracker tracker;
    private MenuPanels panels;
    private SlotOverlays overlays;
    private RankedPages pages;
    private ChestMarks chests;
    private ValuePublisher<SavedKits> saved;
    private ValuePublisher<String> kitName;
    private ValuePublisher<Long> kitMissing;
    private KitFinder finder;
    private final KitCard card = new KitCard();
    private Fetch fetch;
    private KitBook book = new KitBook();
    private String profile;
    private boolean dismissed;
    private long edits;
    private Check check;
    private Object checked;
    private String markedTitle = "";
    private Set<Integer> marks = Set.of();

    @Override
    public void activate(FeatureContext context) {
        StorageReading.READING.join(context);
        EquipmentReading.READING.join(context);
        SackCounts.READING.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        clock = context.service(InstantSource.class);
        inventory = context.service(InventoryQuery.class);
        state = context.service(SkyblockState.class);
        alerts = context.service(Alerts.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        panels = context.service(MenuPanels.class);
        overlays = context.service(SlotOverlays.class);
        pages = context.service(RankedPages.class);
        chests = ChestMarks.of(values);
        saved = context.own(values.publish(SavedKits.SAVED));
        kitName = context.own(values.publish(KIT));
        kitMissing = context.own(values.publish(MISSING));
        var store = StorageStore.open(context, () -> { });
        finder = new KitFinder(store, new StoragePlaces(context, store, context.service(MenuSearch.class)));
        fetch = FETCH.open(context);
        context.on(PetReading.class, reading -> dismissed = reading.dismissed());
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) hide();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresentOrElse(this::load, this::hide)));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::load);
        context.own(panels.add(context.featureId(), this::panel, card::part));
        context.own(overlays.addMenuSlots(context.featureId(), (item, menu) ->
                marks.contains(item.slot()) && menu.title().equals(markedTitle) ? MARK : Optional.empty()));
        context.own(context.service(ModCommands.class).add(context.featureId(), "kit", new ModCommands.Command() {
            @Override public String run(String input) { return command(input); }
            @Override public List<String> suggest(String typed) { return suggestions(); }
        }));
        context.scheduler().every(LOOK_TICKS, this::tick);
    }

    private void hide() {
        profile = null;
        book = new KitBook();
        saved.clear();
        rest();
    }

    private void load(String id) {
        if (id.equals(profile)) return;
        profile = id;
        book = KitBook.load(tracker.label(LABEL).orElse(""));
        fetch = FETCH.of(values);
        checked = null;
        edits++;
        saved.set(book.names());
        fetched().ifPresentOrElse(kit -> tick(), this::rest);
    }

    private void store() {
        tracker.setLabel(LABEL, book.save());
        edits++;
        saved.set(book.names());
    }

    // The command.

    private String command(String input) {
        if (profile == null) throw new IllegalArgumentException("Your SkyBlock profile is not known yet. Try again in a moment.");
        String[] words = input.strip().split("\\s+", 2);
        String rest = words.length > 1 ? words[1].strip() : "";
        return switch (words[0].toLowerCase(Locale.ROOT)) {
            case "", "edit", "list" -> open();
            case "save" -> save(KitBook.name(rest));
            case "add" -> add(kit(rest, "add"));
            case "stop" -> {
                boolean running = fetched().isPresent();
                stop();
                yield running ? "Stopped" : "No kit is being fetched";
            }
            case "delete" -> {
                var kit = kit(rest, "delete");
                if (kit.name().equals(fetch.kit)) stop();
                book.remove(kit);
                store();
                yield "Deleted " + kit.name();
            }
            case "rename" -> rename(rest);
            default -> fetch(kit(input, ""));
        };
    }

    private Kit kit(String words, String verb) {
        if (words.isBlank()) throw new IllegalArgumentException("Which kit? For example /sbu kit " + verb + " "
                + (book.kits().isEmpty() ? "fishing" : book.kits().getFirst().name()));
        return book.find(words).orElseThrow(() -> new IllegalArgumentException("No kit called \"" + words.strip() + "\". "
                + (book.kits().isEmpty() ? "Save what you carry: /sbu kit save " + words.strip()
                : "You have: " + String.join(", ", book.names().names()))));
    }

    private String rename(String words) {
        int split = words.toLowerCase(Locale.ROOT).indexOf(" to ");
        if (split < 0) throw new IllegalArgumentException("For example /sbu kit rename fishing to lava fishing");
        var kit = kit(words.substring(0, split), "rename");
        String name = KitBook.name(words.substring(split + 4));
        book.rename(kit, name);
        if (kit.name().equals(fetch.kit)) fetch.kit = name;
        store();
        tick();
        return kit.name() + " is now " + name;
    }

    private String open() {
        if (book.kits().isEmpty()) return "No kits yet. Carry and wear what you need, then type /sbu kit save fishing";
        return pages.open(new KitPage(this)) ? "" : "Can't open it right now";
    }

    private List<String> suggestions() {
        var all = new ArrayList<>(book.names().names());
        all.add("save ");
        for (String verb : List.of("save ", "add ", "delete ", "rename ")) {
            for (String name : book.names().names()) all.add(verb + name);
        }
        if (!fetch.kit.isEmpty()) all.add("stop");
        return all;
    }

    // Saving.

    private String save(String name) {
        var before = book.get(name);
        var items = carried(before.map(Kit::items).orElse(List.of()));
        long in = items.stream().filter(item -> !item.out()).count();
        if (in == 0) throw new IllegalArgumentException("Nothing to save. Carry and wear what the kit should hold first.");
        String called = before.map(Kit::name).orElse(name);
        book.put(new Kit(called, clock.millis(), items));
        store();
        var out = items.stream().filter(Kit.Item::out).map(Kit.Item::name).toList();
        return (before.isPresent() ? "Saved " + called + " again: " : "Saved " + called + ": ") + in + (in == 1 ? " item." : " items.")
                + (out.isEmpty() ? "" : " Left out " + out.stream().limit(3).collect(Collectors.joining(", "))
                + (out.size() > 3 ? " +" + (out.size() - 3) : "") + ". Change it: /sbu kit");
    }

    /** What the player has with them. What they decided about an item before stays so. */
    private List<Kit.Item> carried(List<Kit.Item> before) {
        var items = new ArrayList<Kit.Item>();
        inventory.contains(item -> {
            add(items, before, item, KitSort.belongs(item));
            return false; // visit every slot once
        });
        for (var key : ARMOR) values.get(key).ifPresent(item -> add(items, before, item, true));
        values.get(KeptItems.EQUIPMENT).ifPresent(worn -> worn.items().stream().filter(item -> !item.id().isEmpty()).forEach(item ->
                add(items, before, new Kit.Item(item.id(), item.id(), item.name(), item.id(), item.fingerprint(), 1, false, false), true)));
        pet().filter(pet -> !pet.name().isEmpty()).ifPresent(pet -> add(items, before, pet.item(), true));
        return items.size() > KitBook.ITEMS ? List.copyOf(items.subList(0, KitBook.ITEMS)) : items;
    }

    private void add(List<Kit.Item> items, List<Kit.Item> before, SkyblockItem item, boolean belongs) {
        if (!KitSort.button(item)) add(items, before, item(item), belongs);
    }

    private static void add(List<Kit.Item> items, List<Kit.Item> before, Kit.Item item, boolean belongs) {
        for (int i = 0; i < items.size(); i++) {
            var same = items.get(i);
            if (same.print().isPresent() || item.print().isPresent() || !same.sameAs(item)) continue;
            items.set(i, new Kit.Item(same.id(), same.key(), same.name(), same.icon(), same.print(), same.count() + item.count(),
                    same.out(), same.any()));
            return;
        }
        var known = before.stream().filter(item::sameAs).findFirst();
        items.add(known.map(old -> item.leaveOut(old.out()).anyAmount(old.any())).orElseGet(() -> item.leaveOut(!belongs)));
    }

    private Kit.Item item(SkyblockItem item) {
        return new Kit.Item(item.id(), prices.priceKey(item), item.name(), item.iconId(),
                item.uuid().filter(id -> !id.isBlank()).map(StorageStock::fingerprint), Math.max(1, item.count()), false, false);
    }

    /** Adds the held item, or puts it in place of one of its kind that the player no longer has with them. */
    private String add(Kit kit) {
        var held = values.get(SkyblockValues.HELD_ITEM).filter(item -> !KitSort.button(item)).map(this::item)
                .orElseThrow(() -> new IllegalArgumentException("Hold the item to add"));
        var items = new ArrayList<>(kit.items());
        int at = -1;
        for (int i = 0; i < items.size() && at < 0; i++) if (items.get(i).sameAs(held)) at = i;
        var with = values.get(SkyblockValues.HELD_ITEM).map(ignored -> check(kit)).orElseThrow();
        for (var found : with.items()) {
            if (at >= 0 || !found.missing() || found.item().pet()) continue;
            if (Kit.kind(found.item().id(), found.item().key(), "", held.id(), held.key(), " ")) at = index(kit, with, found);
        }
        if (at < 0 && items.size() >= KitBook.ITEMS) throw new IllegalArgumentException("A kit holds at most " + KitBook.ITEMS + " items");
        if (at < 0) items.add(held);
        else items.set(at, held.anyAmount(items.get(at).any()));
        book.put(kit.with(items));
        store();
        return "Added " + held.name() + " to " + kit.name();
    }

    /** The place of a found thing among all of the kit's items. */
    private static int index(Kit kit, Check check, Found found) {
        int nth = check.items().indexOf(found);
        for (int i = 0; i < kit.items().size(); i++) if (!kit.items().get(i).out() && nth-- == 0) return i;
        return -1;
    }

    // Fetching.

    private Optional<Kit> fetched() {
        return profile == null || fetch.kit.isEmpty() ? Optional.empty() : book.get(fetch.kit);
    }

    private boolean rift() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals(Islands.id("rift"));
    }

    private long stale() {
        return StorageBrowser.stale(settings);
    }

    /** Empty while nobody knows. */
    private Optional<Pet> pet() {
        var name = values.get(PET_NAME);
        return name.isPresent() ? Optional.of(new Pet(name.get(), values.get(PET_RARITY).orElse("")))
                : dismissed ? Optional.of(Pet.NONE) : Optional.empty();
    }

    private String fetch(Kit kit) {
        begin(kit);
        // Asked anew: the first look may have changed the kit's names.
        var now = check(kit);
        return KitCard.line(now, clock.millis(), stale());
    }

    void begin(Kit kit) {
        stop();
        var now = check(kit);
        int missing = now.missing().size();
        if (missing == 0) return;
        fetch.kit = kit.name();
        fetch.until = clock.millis() + PATIENCE;
        fetch.fewest = missing;
        tick();
        outline();
    }

    void stop() {
        fetch.kit = "";
        fetch.got = false;
        fetch.stuck = 0;
        rest();
    }

    private void rest() {
        kitName.clear();
        kitMissing.clear();
        boolean shown = !marks.isEmpty() || check != null;
        marks = Set.of();
        check = null;
        checked = null;
        if (!shown) return;
        panels.refresh();
        overlays.refreshMarks();
    }

    Check check(Kit kit) {
        finder.look(rift());
        return finder.check(kit, pet());
    }

    private void tick() {
        var kit = fetched().orElse(null);
        if (kit == null) return;
        if (clock.millis() > fetch.until) {
            stop();
            return;
        }
        if (look(kit)) {
            panels.refresh();
            overlays.refreshMarks();
        }
        var missing = check.missing();
        if (missing.isEmpty()) {
            finish(kit.name() + ": you have it all");
            return;
        }
        if (missing.size() < fetch.fewest) {
            fetch.fewest = missing.size();
            fetch.until = clock.millis() + PATIENCE;
            fetch.got = true;
        }
        boolean over = fetch.got && check.known().isEmpty() && finder.unseen().isEmpty() && state.menu().isEmpty();
        fetch.stuck = over ? fetch.stuck + 1 : 0;
        if (fetch.stuck >= SURE) {
            finish(kit.name() + ": all but " + missing.getFirst().item().name() + (missing.size() > 1 ? " +" + (missing.size() - 1) : ""));
        }
    }

    private void finish(String words) {
        stop();
        alerts.line(words, 4);
    }

    /** Compares again when something changed since. */
    private boolean look(Kit kit) {
        finder.look(rift());
        var now = List.of(finder.version(), edits, pet());
        if (check != null && now.equals(checked)) return false;
        checked = now;
        check = finder.check(kit, pet());
        // An upgraded or renamed item is called by its new name from here on.
        if (check.kit() != kit) {
            book.put(check.kit());
            tracker.setLabel(LABEL, book.save());
        }
        kitName.set(kit.name());
        kitMissing.set((long) check.missing().size());
        return true;
    }

    private Element panel(MenuContents contents) {
        var kit = fetched().orElse(null);
        if (kit == null) {
            marks = Set.of();
            return card.empty();
        }
        var menu = contents.menu().orElse(null);
        String here = "";
        var before = marks;
        marks = Set.of();
        look(kit);
        if (menu != null) {
            var page = StorageLayout.page(menu.title());
            if (StorageLayout.overview(menu.title())) marks = overview();
            else if (page.isPresent() || List.of("storage_chest", "wardrobe", "accessory_bag").contains(menu.type())) {
                marks = wanted(menu, contents.items());
                here = page.map(PageId::label).orElse(menu.type().equals("storage_chest") ? "Island chest" : "");
            } else if (menu.type().equals("pets")) {
                marks = pets(menu);
                here = "Pets";
            } else return card.empty();
            markedTitle = menu.title();
        }
        if (!marks.equals(before)) overlays.refreshMarks();
        if (!settings.get(PANEL) || check.missing().isEmpty()) return card.empty();
        return card.panel(check, finder.unseen().stream().map(PageId::label).toList(), here, List.copyOf(marks), rift(),
                clock.millis(), stale(), IslandChests.home(values) ? this::outline : null, this::stop);
    }

    /** The pages of the Storage menu that hold something. */
    private Set<Integer> overview() {
        var slots = new HashSet<Integer>();
        for (var found : check.known()) {
            var page = found.where().page();
            if (page == null || !page.kind().storage()) continue;
            slots.add(page.number() - 1 + (page.kind() == StorageLayout.Kind.ENDER ? StorageLayout.ENDER_FIRST_SLOT
                    : StorageLayout.BACKPACK_FIRST_SLOT));
        }
        return slots;
    }

    /** Full items omit empty slots and buttons: both lists are in slot order. Nothing while the menu is half changed. */
    private Set<Integer> wanted(Menu menu, List<SkyblockItem> all) {
        var slots = new HashSet<Integer>();
        var full = all.iterator();
        var missing = check.missing();
        for (var slot : menu.items()) {
            if (slot.skyblockId().isEmpty()) continue;
            if (!full.hasNext()) return Set.of();
            var item = full.next();
            if (!slot.skyblockId().get().equals(item.id())) return Set.of();
            var is = item(item);
            if (missing.stream().anyMatch(found -> wants(found, is))) slots.add(slot.slot());
        }
        return slots;
    }

    /** Another one of its kind only counts while nobody knows where the very item is. */
    private static boolean wants(Found found, Kit.Item is) {
        var item = found.item();
        if (item.print().isPresent() && item.print().equals(is.print())) return true;
        return !found.exact() && Kit.kind(item.id(), item.key(), item.name(), is.id(), is.key(), is.name());
    }

    private Set<Integer> pets(Menu menu) {
        var slots = new HashSet<Integer>();
        for (var found : check.missing()) {
            if (!found.item().pet()) continue;
            for (var icon : menu.items()) if (petOf(icon).filter(pet -> pet.is(found.item())).isPresent()) slots.add(icon.slot());
        }
        return slots;
    }

    private static Optional<Pet> petOf(MenuItem icon) {
        if (icon.skyblockId().filter(Kit.PET::equals).isEmpty()) return Optional.empty();
        var name = ExpSharePatterns.PET.compiled().matcher(icon.name());
        if (!name.matches()) return Optional.empty();
        return Optional.of(new Pet(name.group("name"), icon.pet().map(MenuItem.PetIdentity::tier)
                .or(() -> MenuItemPatterns.rarity(icon.lore())).map(Enum::name).orElse("")));
    }

    /** Outlines the island chests that hold something, as {@code /sbu find} does. */
    void outline() {
        if (check != null) outline(check.known());
    }

    void outline(List<Found> found) {
        if (!IslandChests.home(values) || !chests.available()) return;
        var counts = new LinkedHashMap<io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Chest, Long>();
        for (var each : found) if (each.where() != null && each.where().chest() != null) {
            counts.merge(each.where().chest(), each.stored(), Long::sum);
        }
        if (!counts.isEmpty()) chests.show(counts.entrySet().stream().map(hit -> new ChestSearch.Hit(hit.getKey(), hit.getValue())).toList());
    }

    // For the page.

    List<Kit> kits() { return book.kits(); }

    String fetching() { return fetch.kit; }

    boolean atHome() { return IslandChests.home(values) && chests.available(); }

    boolean inRift() { return rift(); }

    long now() { return clock.millis(); }

    long old() { return stale(); }

    List<String> unseen() { return finder.unseen().stream().map(PageId::label).toList(); }

    /** What the page shows depends on. */
    Object state() {
        return List.of(finder.version(), edits, pet(), rift(), fetch.kit);
    }

    /** Replaces the kit's items by what the player changed on the page. */
    void change(Kit kit, List<Kit.Item> items) {
        if (book.get(kit.name()).isEmpty()) return;
        book.put(kit.with(items));
        store();
        tick();
    }
}
