package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MenuSearch;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.KitFinder.Place;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/** The player's colored armor as far as the mod has seen it: with them, in the storage, the wardrobe and their chests. */
final class ColorStock {
    /**
     * @param row stays the same while it is the same piece
     * @param usual the color such a piece has, empty while the item list does not say
     * @param spot what the player has with them says where, everything else is named by its place
     */
    record Piece(String row, String id, String name, int rgb, ColorVerdict verdict, OptionalInt usual, long count, Place place,
                 String spot) {
        boolean seymour() { return ColorVerdict.SEYMOUR.contains(id); }
        String where() { return spot.isEmpty() ? place.label() : spot; }
    }

    private final Values values;
    private final ItemUpgrades upgrades;
    private final StorageStore store;
    private final StoragePlaces places;
    private List<Piece> pieces = List.of();
    private Map<ColorVerdict, Set<Integer>> owned = Map.of();
    private int unknown;
    private Object seen;
    private long version;

    /** @param upgrades null without an item list */
    ColorStock(FeatureContext context, ItemUpgrades upgrades) {
        this.upgrades = upgrades;
        values = context.service(Values.class);
        store = StorageStore.open(context, () -> { });
        places = new StoragePlaces(context, store, context.service(MenuSearch.class));
    }

    /** Takes in what changed since the last look. */
    void look() {
        places.look(!inRift(), inRift());
        var usual = upgrades == null ? Map.<String, Integer>of() : upgrades.defaultColors();
        var now = List.of(places.version(), store.version(), store.ready(), System.identityHashCode(usual), inRift());
        if (now.equals(seen)) return;
        seen = now;
        version++;
        unknown = 0;
        owned = new EnumMap<>(ColorVerdict.class);
        var all = new ArrayList<Piece>();
        var rows = new HashMap<String, Integer>();
        for (var thing : places.things()) {
            if (thing.color() == PieceColor.NONE) continue;
            boolean carried = thing.kind() == StoragePlaces.Kind.CARRIED;
            add(all, rows, thing.icon(), thing.name(), thing.color(), thing.fingerprint(), thing.count(),
                    KitFinder.place(thing, inRift()), carried ? thing.spot() : "");
        }
        for (var page : store.pages()) {
            var place = KitFinder.place(page, inRift());
            for (var slot : page.slots()) {
                if (slot.details().isEmpty() || places.moved(page.id(), slot)) continue;
                var item = ItemFacts.read(slot);
                if (item.isEmpty()) continue;
                int color = PieceColor.of(item.get());
                if (color != PieceColor.NONE) add(all, rows, item.get().id(), slot.name(), color,
                        slot.details().flatMap(StoragePage.Details::fingerprint), slot.count(), place, "");
            }
        }
        pieces = List.copyOf(all);
    }

    private void add(List<Piece> all, Map<String, Integer> rows, String id, String name, int color, Optional<String> print, long count,
            Place place, String spot) {
        // Leather from the crafting table can be dyed by anybody.
        if (id.startsWith("LEATHER_") || id.startsWith("minecraft:")) return;
        String plain = id.startsWith("STARRED_") ? id.substring(8) : id;
        var usual = upgrades == null ? OptionalInt.empty() : upgrades.defaultColor(id);
        if (usual.isEmpty() && upgrades != null) usual = upgrades.defaultColor(plain);
        int rgb = PieceColor.rgb(color);
        var verdict = ColorVerdict.classify(id, rgb, PieceColor.dyed(color), usual,
                PieceColor.late(color) ? Optional.of(ColorVerdict.BLACK_SINCE) : Optional.empty(),
                other -> upgrades == null ? OptionalInt.empty() : upgrades.defaultColor(other));
        boolean seymour = ColorVerdict.SEYMOUR.contains(plain) && verdict != ColorVerdict.DYED;
        if (verdict == ColorVerdict.UNKNOWN && !seymour) unknown++;
        if (!verdict.unusual() && !seymour) return;
        // Pieces that nobody can tell apart are counted through within their place.
        String key = print.map(own -> "own:" + own).orElseGet(() -> {
            String same = plain + PieceColor.hex(rgb) + '|' + place.label() + spot + (place.chest() == null ? "" : place.chest().min());
            return same + '|' + rows.merge(same, 1, Integer::sum);
        });
        if (verdict.collectible()) owned.computeIfAbsent(verdict, any -> new HashSet<>()).add(rgb);
        all.add(new Piece(key, plain, name, rgb, verdict, usual, count, place, spot));
    }

    List<Piece> pieces() { return pieces; }
    long version() { return version; }

    /** Which of its colors the player has. */
    Set<Integer> owned(ColorVerdict kind) { return owned.getOrDefault(kind, Set.of()); }

    /** Colored pieces of which the item list does not say what color they should have. */
    int unknown() { return unknown; }

    /** Whether the item list with the usual colors is there. */
    boolean ready() { return upgrades != null && !upgrades.defaultColors().isEmpty(); }

    int neverOpened() { return store.unseen().size(); }

    /** Whether every storage page there is was looked at, so that a color not found is really not there. */
    boolean whole() { return store.ready() && !store.pages().isEmpty() && store.unseen().isEmpty(); }

    boolean anything() { return !store.pages().isEmpty(); }

    boolean inRift() { return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals(Islands.id("rift")); }
    boolean atHome() { return places.atHome(); }

    void outline(Piece piece) {
        if (atHome() && piece.place().chest() != null) {
            ChestMarks.of(values).show(List.of(new ChestSearch.Hit(piece.place().chest(), piece.count())));
        }
    }

    static List<Integer> byLight(Collection<Integer> colors) {
        return colors.stream().sorted(Comparator.comparingDouble((Integer rgb) -> ColorDistance.Lab.of(rgb).l())
                .thenComparing(rgb -> rgb)).toList();
    }
}
