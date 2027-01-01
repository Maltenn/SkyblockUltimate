package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.HuntingBoxStock;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Chest;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuSearch;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Where the player's items are besides the storage pages, for the same search: with the player, in the sacks,
 * the wardrobe, the Accessory Bag, the hunting tools and box and the chests of the own island. Each is what the feature that reads the
 * place published, so a place whose feature is off is not here. Things with the same words are looked at once,
 * which keeps 256 chests cheap. An item with an id of its own counts only where it was seen last.
 */
final class StoragePlaces {
    /** In the order they are shown. */
    enum Kind {
        CARRIED("With you", "minecraft:player_head"), SACKS("Sacks", "MENU_SACKS"),
        WARDROBE("Wardrobe", "minecraft:leather_chestplate"), ACCESSORIES("Accessory Bag", "MENU_ACCESSORY_BAG"),
        TOOLKIT("Hunting Toolkit", "minecraft:iron_hoe"), HUNTAXE("Huntaxe", "minecraft:iron_axe"),
        HUNTING_BOX("Hunting Box", "minecraft:chest"), CHESTS("Island chests", "minecraft:chest");

        final String label;
        final String icon;

        Kind(String label, String icon) {
            this.label = label;
            this.icon = icon;
        }
    }

    /** Seen now. */
    static final long NOW = Long.MAX_VALUE;
    /** Seen, but nobody noted when. */
    static final long UNKNOWN = -1;
    /** The SkyBlock Menu star. */
    private static final String STAR = "SKYBLOCK_MENU";
    private static final List<ValueKey<SkyblockItem>> ARMOR = List.of(SkyblockValues.ARMOR_HELMET,
            SkyblockValues.ARMOR_CHESTPLATE, SkyblockValues.ARMOR_LEGGINGS, SkyblockValues.ARMOR_BOOTS);

    /**
     * One item in one place.
     *
     * @param tip its name and lore with colour codes, only the name where no lore is remembered
     * @param exact whether the count is certain as of {@code seenMillis}
     * @param spot where in the place, such as a sack or a wardrobe set
     * @param page the menu page it lies on, from 1
     * @param armor in the wardrobe: armor, not equipment
     * @param chest the chest it lies in, else null
     * @param color as {@link PieceColor} writes it
     */
    record Thing(Kind kind, String icon, String priceKey, String name, List<String> tip, long count, boolean exact,
                 String spot, int page, boolean armor, long seenMillis, Optional<String> fingerprint, Chest chest, int color,
                 IslandChestStock.Entry chestEntry) {
        private Thing(Kind kind, String icon, String priceKey, String name, List<String> tip, long count, boolean exact,
                String spot, int page, boolean armor, long seenMillis, Optional<String> fingerprint) {
            this(kind, icon, priceKey, name, tip, count, exact, spot, page, armor, seenMillis, fingerprint, null, PieceColor.NONE, null);
        }
    }

    /** Equal items in one spot. */
    static final class Match {
        final Thing thing;
        final boolean named;
        private final OptionalDouble each;
        private final double distance;
        long count;

        private Match(Thing thing, boolean named, OptionalDouble each, double distance) {
            this.thing = thing;
            this.named = named;
            this.each = each;
            this.distance = distance;
        }

        double worth() { return each.orElse(0) * count; }
        /** Blocks from the player, negative while the player is not at home. */
        double distance() { return distance; }
    }

    /** @param named whether an item itself is meant, not only its lore */
    record Section(Kind kind, List<Match> matches, long count, boolean exact, boolean named) {}

    /**
     * @param spots places something was found in, each chest one
     * @param exact whether every count was certain when it was seen
     */
    record Elsewhere(String words, List<Section> sections, int spots, long items, double worth, boolean exact) {
        boolean isEmpty() { return sections.isEmpty(); }
    }

    /** Things a search cannot tell apart. */
    private static final class Same {
        private final MenuSearch.Text text;
        private final String priceKey;
        private final List<Thing> things = new ArrayList<>();
        private OptionalDouble each;

        private Same(MenuSearch.Text text, String priceKey) {
            this.text = text;
            this.priceKey = priceKey;
        }
    }

    private record Words(String name, String id, String priceKey, List<String> lore) {}

    private record Shelf(Object stamp, List<Same> items) {}

    /** The wardrobe shows the worn set too: left out while the pieces themselves are known. */
    private record Dressed(KeptItems wardrobe, boolean armor, boolean equipment) {}

    /** Equal items in the same spot are one line. */
    private record Spot(String spot, String id, String name) {}

    private final Values values;
    private final MenuSearch search;
    private final Prices prices;
    private final InventoryQuery inventory;
    private final PlayerPosition player;
    private final ChestMarks marks;
    private final StorageStore store;
    private final HuntingTools tools;
    private final Map<Kind, Shelf> shelves = new EnumMap<>(Kind.class);
    private Map<String, Object> latest = Map.of();
    private long latestStore = -1;
    private long latestVersion = -1;
    private long version;
    private Elsewhere last;
    private long lastVersion = -1;
    private long lastStore = -1;
    /** The block the player stood on, null away from home. */
    private Vec3 lastFeet;
    private boolean repriced;

    StoragePlaces(FeatureContext context, StorageStore store, MenuSearch search) {
        this.store = store;
        this.search = search;
        tools = new HuntingTools(context);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        inventory = context.service(InventoryQuery.class);
        player = context.service(PlayerPosition.class);
        marks = ChestMarks.of(values);
    }

    /** Changes with what lies where, not with its age. */
    long version() { return version; }

    /** Pages of the Accessory Bag nobody has looked at. */
    int unread() { return values.get(KeptItems.ACCESSORIES).map(KeptItems::unread).orElse(0); }

    boolean atHome() { return IslandChests.home(values) && marks.available(); }

    void mark(List<Match> chests) {
        var counts = new LinkedHashMap<Chest, Long>();
        for (var match : chests) counts.merge(match.thing.chest(), match.count, Long::sum);
        marks.show(counts.entrySet().stream().map(hit -> new ChestSearch.Hit(hit.getKey(), hit.getValue())).toList());
    }

    /** New prices change worth, and names known only by id. */
    void repriced() {
        // What is known stays until the next look, so an open view does not go empty in between.
        repriced = true;
    }

    /**
     * Takes in what changed since the last look.
     *
     * @param carried false beside an open menu, where what the player holds is on the screen anyway
     */
    void look(boolean carried, boolean rift) {
        if (repriced) shelves.clear();
        repriced = false;
        var held = carried ? held() : List.<SkyblockItem>of();
        var equipment = values.get(KeptItems.EQUIPMENT).filter(all -> !all.items().isEmpty()).orElse(null);
        boolean dressed = ARMOR.stream().anyMatch(key -> values.get(key).isPresent());
        shelve(Kind.CARRIED, carried ? List.of(held, Optional.ofNullable(equipment)) : false, () -> carried(held, equipment));
        var sacks = values.get(SackStock.STOCK).orElse(null);
        shelve(Kind.SACKS, sacks, () -> sacks(sacks));
        var sets = values.get(KeptItems.WARDROBE).orElse(null);
        // In the Rift other armor is worn, and the set of the main world stays where it was.
        var clothes = new Dressed(sets, dressed && !rift, equipment != null && !rift);
        shelve(Kind.WARDROBE, clothes, () -> wardrobe(clothes));
        var bag = values.get(KeptItems.ACCESSORIES).orElse(null);
        shelve(Kind.ACCESSORIES, bag, () -> bag == null ? List.of() : kept(Kind.ACCESSORIES, bag.items()));
        for (var place : HuntingTools.Place.values()) {
            var kind = place == HuntingTools.Place.TOOLKIT ? Kind.TOOLKIT : Kind.HUNTAXE;
            var items = tools.get(place);
            shelve(kind, items, () -> items == null ? List.of() : kept(kind, items.items()));
        }
        var box = values.get(HuntingBoxStock.STOCK).orElse(null);
        shelve(Kind.HUNTING_BOX, box, () -> box == null ? List.of() : box.entries().stream()
                .filter(entry -> entry.amount() > 0).map(entry -> shard(entry)).toList());
        var chests = values.get(IslandChestStock.STOCK).orElse(null);
        shelve(Kind.CHESTS, chests, () -> chests(chests));
    }

    private List<SkyblockItem> held() {
        var held = new ArrayList<SkyblockItem>();
        inventory.contains(item -> {
            held.add(item);
            return false; // visit every slot once
        });
        // A gap keeps the pieces that are worn apart from the rest.
        held.add(null);
        for (var key : ARMOR) values.get(key).ifPresent(held::add);
        return held;
    }

    private void shelve(Kind kind, Object stamp, Supplier<List<Thing>> things) {
        var shelf = shelves.get(kind);
        if (shelf != null && Objects.equals(shelf.stamp, stamp)) return;
        var same = new LinkedHashMap<Words, Same>();
        for (var thing : things.get()) {
            var lore = thing.tip.size() < 2 ? List.<String>of() : thing.tip.subList(1, thing.tip.size());
            same.computeIfAbsent(new Words(thing.name, thing.icon, thing.priceKey, lore), words -> new Same(
                    search.text(thing.name, thing.icon, lore), thing.priceKey)).things.add(thing);
        }
        shelves.put(kind, new Shelf(stamp, List.copyOf(same.values())));
        version++;
    }

    private List<Thing> carried(List<SkyblockItem> held, KeptItems equipment) {
        var things = new ArrayList<Thing>();
        String spot = "Inventory";
        for (var item : held) {
            if (item == null) {
                spot = "Worn";
                continue;
            }
            if (item.id().equals(STAR)) continue;
            var tip = new ArrayList<>(List.of(item.name()));
            tip.addAll(item.lore());
            things.add(new Thing(Kind.CARRIED, item.iconId(), prices.priceKey(item), item.name(), tip, item.count(), true,
                    spot, 1, false, NOW, item.uuid().filter(id -> !id.isBlank()).map(StorageStock::fingerprint), null,
                    PieceColor.of(item), null));
        }
        if (equipment != null) things.addAll(kept(Kind.CARRIED, equipment.items()));
        return things;
    }

    private List<Thing> sacks(SackStock stock) {
        var things = new ArrayList<Thing>();
        if (stock == null) return things;
        for (var entry : stock.entries()) {
            if (entry.amount() <= 0) continue;
            String id = entry.itemId().or(() -> prices.idForName(entry.name())).orElse("");
            things.add(new Thing(Kind.SACKS, id, id, entry.name(), List.of(entry.name()), entry.amount(), entry.exact(),
                    entry.sack(), 1, false, entry.readMillis(), Optional.empty()));
        }
        return things;
    }

    private static Thing shard(HuntingBoxStock.Entry entry) {
        String name = entry.name() + " Shard";
        return new Thing(Kind.HUNTING_BOX, entry.itemId(), entry.itemId(), name, List.of(name), entry.amount(), entry.exact(),
                "Hunting Box", 1, false, entry.readMillis(), Optional.empty());
    }

    private List<Thing> wardrobe(Dressed clothes) {
        if (clothes.wardrobe == null) return List.of();
        return kept(Kind.WARDROBE, clothes.wardrobe.items().stream()
                .filter(item -> !item.worn() || !(item.armor() ? clothes.armor : clothes.equipment)).toList());
    }

    private List<Thing> kept(Kind kind, List<KeptItems.Item> items) {
        return items.stream().map(item -> {
            String name = item.name().isEmpty() ? ShoppingListBook.name(prices, item.id()) : item.name();
            return new Thing(kind, item.id(), item.id(), name, item.tip().isEmpty() ? List.of(name) : item.tip(), 1, true,
                    item.spot(), item.page(), item.armor(), item.seenMillis(), item.fingerprint(), null, item.color(), null);
        }).toList();
    }

    private static List<Thing> chests(IslandChestStock stock) {
        var things = new ArrayList<Thing>();
        if (stock == null) return things;
        for (var chest : stock.chests()) {
            for (var entry : chest.entries()) {
                things.add(new Thing(Kind.CHESTS, entry.id(), entry.priceKey(), entry.name(), List.of(entry.name()),
                        entry.count(), true, "", 1, false, chest.seenMillis(), entry.fingerprint(), chest, entry.color(), entry));
            }
        }
        return things;
    }

    /** Whether this very item was seen somewhere else since that page was open. */
    boolean moved(PageId page, StoragePage.Slot slot) {
        var id = slot.details().flatMap(StoragePage.Details::fingerprint);
        return id.isPresent() && !page.equals(latest().getOrDefault(id.get(), page));
    }

    /** Everything known by now, each item with an id of its own only where it was seen last. */
    List<Thing> things() {
        return shelves.values().stream().flatMap(shelf -> shelf.items.stream()).flatMap(same -> same.things.stream())
                .filter(thing -> !moved(thing)).toList();
    }

    /**
     * What opens the place a thing lies in. The commands are those of quick navigation, the wardrobe's page buttons and
     * the equipment card. Empty for what the player has at hand, for chests, and for the Huntaxe, which opens from its own menu.
     */
    static Optional<MenuButton> open(Thing thing) {
        return switch (thing.kind) {
            case SACKS -> open("Sacks", "MENU_SACKS", "sacks");
            case ACCESSORIES -> open("Accessory Bag", "MENU_ACCESSORY_BAG", "accessories");
            case TOOLKIT -> open("Hunting Toolkit", "minecraft:iron_hoe", "huntingtoolkit");
            case HUNTING_BOX -> open("Hunting Box", "minecraft:chest", "huntingbox");
            case WARDROBE -> thing.armor ? open("Wardrobe page " + thing.page, "minecraft:leather_chestplate", "wd " + thing.page)
                    : open("Equipment", "minecraft:iron_chestplate", "equipment");
            case CARRIED -> thing.seenMillis == NOW ? Optional.empty() : open("Equipment", "minecraft:iron_chestplate", "equipment");
            case HUNTAXE, CHESTS -> Optional.empty();
        };
    }

    private static Optional<MenuButton> open(String label, String icon, String command) {
        return Optional.of(new MenuButton("open_place", "Open " + label, icon, command, MenuButtons.State.NORMAL, false));
    }

    private boolean moved(Thing thing) {
        return thing.fingerprint.isPresent() && latest().getOrDefault(thing.fingerprint.get(), thing) != thing;
    }

    /** Where each item with an id of its own was seen last: a page or a thing. */
    private Map<String, Object> latest() {
        if (latestVersion == version && latestStore == store.version()) return latest;
        latestVersion = version;
        latestStore = store.version();
        latest = new HashMap<>();
        var seen = new HashMap<String, Long>();
        for (var shelf : shelves.values()) {
            for (var same : shelf.items) {
                for (var thing : same.things) {
                    thing.fingerprint.ifPresent(id -> latest(seen, id, thing.seenMillis, thing));
                }
            }
        }
        for (var page : store.pages()) {
            for (var slot : page.slots()) {
                slot.details().flatMap(StoragePage.Details::fingerprint)
                        .ifPresent(id -> latest(seen, id, page.seenMillis(), page.id()));
            }
        }
        return latest;
    }

    private void latest(Map<String, Long> seen, String id, long millis, Object where) {
        if (seen.getOrDefault(id, Long.MIN_VALUE) >= millis) return;
        seen.put(id, millis);
        latest.put(id, where);
    }

    Elsewhere find(String words) {
        Vec3 feet = atHome() ? player.feet().orElse(null) : null;
        Vec3 block = feet == null ? null : new Vec3(Math.floor(feet.x()), Math.floor(feet.y()), Math.floor(feet.z()));
        if (last != null && lastVersion == version && lastStore == store.version() && Objects.equals(lastFeet, block)
                && last.words.equals(words)) return last;
        lastFeet = block;
        lastVersion = version;
        lastStore = store.version();
        var filter = search.filter(words);
        var sections = new ArrayList<Section>();
        int spots = 0;
        long items = 0;
        double worth = 0;
        boolean exact = true;
        for (Kind kind : Kind.values()) {
            var shelf = shelves.get(kind);
            if (shelf == null) continue;
            var matches = matches(kind, shelf, filter, feet);
            if (matches.isEmpty()) continue;
            matches.sort(Comparator.comparing((Match match) -> !match.named)
                    .thenComparingDouble(match -> feet == null ? 0 : match.distance)
                    .thenComparing(Comparator.comparingLong((Match match) -> match.count).reversed()));
            long count = 0;
            boolean sure = true;
            Set<Vec3> chests = new HashSet<>();
            for (var match : matches) {
                count += match.count;
                worth += match.worth();
                sure &= match.thing.exact;
                if (kind == Kind.CHESTS) chests.add(match.thing.chest.min());
            }
            sections.add(new Section(kind, matches, count, sure, matches.getFirst().named));
            spots += kind == Kind.CHESTS ? chests.size() : 1;
            items += count;
            exact &= sure;
        }
        return last = new Elsewhere(words, List.copyOf(sections), spots, items, worth, exact);
    }

    private List<Match> matches(Kind kind, Shelf shelf, MenuSearch.Filter filter, Vec3 feet) {
        var matches = new ArrayList<Match>();
        var merged = new HashMap<Spot, Match>();
        boolean[] asked = {false};
        for (var same : shelf.items) {
            if (same.each == null) same.each = same.priceKey.isEmpty() ? OptionalDouble.empty()
                    : prices.worthOf(StorageStock.copyKey(same.priceKey, same.things.getFirst().name));
            // Only words about worth make a difference between two stacks of the same.
            asked[0] = false;
            boolean every = filter.matches(same.text, () -> {
                asked[0] = true;
                return worth(same, same.things.getFirst());
            });
            if (!every && !asked[0]) continue;
            boolean named = filter.names(same.text);
            for (var thing : same.things) {
                if (asked[0] && !filter.matches(same.text, () -> worth(same, thing)) || moved(thing)) continue;
                Match match;
                if (kind == Kind.CHESTS) {
                    match = new Match(thing, named, same.each, feet == null ? -1 : thing.chest.center().distanceTo(feet));
                    matches.add(match);
                } else {
                    match = merged.computeIfAbsent(new Spot(thing.spot, thing.priceKey, thing.name), spot -> {
                        var first = new Match(thing, named, same.each, -1);
                        matches.add(first);
                        return first;
                    });
                }
                match.count += thing.count;
            }
        }
        return matches;
    }

    private static OptionalDouble worth(Same same, Thing thing) {
        return same.each.isEmpty() ? same.each : OptionalDouble.of(same.each.getAsDouble() * thing.count);
    }

    /** Names that begin like this, for the command's suggestions. */
    List<String> names() {
        var names = new HashSet<String>();
        for (var shelf : shelves.values()) for (var same : shelf.items) names.add(same.things.getFirst().name);
        return List.copyOf(names);
    }
}
