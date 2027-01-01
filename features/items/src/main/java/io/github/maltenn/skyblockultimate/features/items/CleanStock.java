package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.IslandChestStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.features.items.KitFinder.Place;
import io.github.maltenn.skyblockultimate.features.items.StoragePlaces.Kind;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

/** Everything the mod remembers the player owns, equal stacks as one. The Rift's own pages are left out: nothing there can be sold here. */
final class CleanStock {
    private static final int STACK = 64;

    /**
     * One place with some of it.
     *
     * @param kind null for a storage page
     * @param slots how many slots it takes there, none in sacks
     */
    record Spot(Place place, Kind kind, String where, long count, int slots, IslandChestStock.Entry entry) {
        Spot(Place place, Kind kind, String where, long count, int slots) {
            this(place, kind, where, count, slots, null);
        }
        boolean chest() { return kind == Kind.CHESTS; }
        boolean carried() { return kind == Kind.CARRIED; }
        boolean vault() { return place.page() != null && place.page().kind() == StorageLayout.Kind.VAULT; }
    }

    /**
     * @param row stays the same while it is the same thing
     * @param print of the very item, empty for stacks and older chests
     * @param words what its name and lore say
     * @param item with what was put into it, empty when nobody noted that
     */
    record Held(String row, String key, String icon, Optional<String> print, SkyblockItem words, Optional<SkyblockItem> item,
                boolean bound, List<Spot> spots) {
        String id() { return words.id(); }
        String name() { return words.name(); }
        long count() { return spots.stream().mapToLong(Spot::count).sum(); }
        int slots() { return spots.stream().mapToInt(Spot::slots).sum(); }
        boolean in(Kind kind) { return spots.stream().anyMatch(spot -> spot.kind() == kind); }
        /** An item of its own, not a stack. Only tools, weapons, armor and the like have an id of their own. */
        boolean gear() {
            var entry = spots.getFirst().entry();
            return print.isPresent() || !GearFacts.kind(words).isEmpty() || entry != null && entry.upgrades() != null
                    && (entry.upgrades().coins() > 0 || entry.upgrades().missing() > 0);
        }
    }

    private CleanStock() {}

    static List<Held> of(StoragePlaces places, StorageStore store) {
        var all = new LinkedHashMap<String, Held>();
        for (var thing : places.things()) {
            boolean pet = thing.icon().startsWith("PET:");
            String id = pet ? Kit.PET : thing.icon();
            if (id.isEmpty() || KitSort.button(ItemFacts.plain(id, thing.name(), List.of(), 1))) continue;
            var words = ItemFacts.plain(id, thing.name(), thing.tip(), 1);
            int slots = switch (thing.kind()) {
                case CARRIED -> thing.spot().equals("Inventory") ? 1 : 0;
                // A chest is remembered as sums. Fewer slots than it takes is the safe guess.
                case CHESTS -> (int) Math.min(StorageLayout.MOST_SLOTS, (thing.count() + STACK - 1) / STACK);
                default -> 0;
            };
            var entry = thing.chestEntry();
            add(all, thing.priceKey().isEmpty() ? id : thing.priceKey(), thing.icon(), thing.fingerprint(), words, Optional.empty(),
                    entry != null ? entry.soulbound() : MuseumTooltip.bound(words),
                    new Spot(KitFinder.place(thing, false), thing.kind(), thing.spot(), thing.count(), slots, entry));
        }
        for (var page : store.pages()) {
            if (page.id().kind() == StorageLayout.Kind.RIFT) continue;
            var place = KitFinder.place(page, false);
            for (var slot : page.slots()) {
                if (slot.skyblockId().isEmpty() || places.moved(page.id(), slot)) continue;
                add(all, slot.priceKey().orElseThrow(), slot.icon(), slot.details().flatMap(StoragePage.Details::fingerprint),
                        ItemFacts.plain(slot.skyblockId().get(), slot.name(), slot.tip(), 1), ItemFacts.read(slot), slot.soulbound(),
                        new Spot(place, null, "", slot.count(), 1));
            }
        }
        return List.copyOf(all.values());
    }

    private static void add(LinkedHashMap<String, Held> all, String key, String icon, Optional<String> print, SkyblockItem words,
            Optional<SkyblockItem> item, boolean bound, Spot spot) {
        // An item of its own that nobody can tell apart keeps its name: two reforges are two rows.
        boolean own = !GearFacts.kind(words).isEmpty() || words.id().equals(Kit.PET);
        String row = print.map(id -> "own:" + id).orElse("all:" + key + (own ? "|" + words.name() : "") + (bound ? "|bound" : ""));
        // An upgraded piece without a fingerprint must never lend its price to a bare twin.
        var entry = spot.entry();
        if (print.isEmpty() && entry != null && entry.upgrades() != null
                && (entry.upgrades().coins() > 0 || entry.upgrades().missing() > 0)) {
            row += "|" + entry.name() + "|" + entry.upgrades();
        }
        var known = all.get(row);
        if (known == null) {
            all.put(row, new Held(row, key, icon, print, words, item, bound, List.of(spot)));
            return;
        }
        // The same item twice: worn and in its wardrobe set.
        if (print.isPresent()) return;
        var spots = new ArrayList<>(known.spots());
        for (int i = 0; i < spots.size(); i++) {
            var same = spots.get(i);
            if (same.kind() != spot.kind() || !same.place().label().equals(spot.place().label()) || same.place().chest() != spot.place().chest()
                    || !same.where().equals(spot.where())) continue;
            spots.set(i, new Spot(same.place(), same.kind(), same.where(), same.count() + spot.count(), same.slots() + spot.slots(), same.entry()));
            spot = null;
            break;
        }
        if (spot != null) spots.add(spot);
        // The words of a chest or a sack are only a name.
        var better = known.words().lore().size() >= words.lore().size() ? known.words() : words;
        all.put(row, new Held(row, key, known.icon(), print, better, known.item(), bound, List.copyOf(spots)));
    }
}
