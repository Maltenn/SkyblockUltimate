package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Chest;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import io.github.maltenn.skyblockultimate.features.items.StoragePlaces.Thing;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Compares a kit with what the player has and where it lies. Knows only what the storage search knows. */
final class KitFinder {
    /**
     * Where something lies.
     *
     * @param label as the player calls it, "Backpack 3"
     * @param open what opens it, empty where no command does
     * @param page the storage page, or null
     * @param chest the island chest, or null
     * @param sacks whether the sacks give it out by command
     */
    record Place(String label, Optional<MenuButton> open, long seenMillis, PageId page, Chest chest, boolean sacks) {}

    /** @param place null while the player has it with them */
    private record Stack(String id, String key, String name, String icon, Optional<String> print, long count, Place place) {
        boolean carried() { return place == null; }
    }

    /**
     * @param item as the kit has it, with its new name when it was changed since
     * @param have how many the player has with them
     * @param where the best place to get the rest from, null when none is known
     * @param stored how many lie there
     * @param exact it is this very item, not one of its kind
     * @param another the player has one of the same kind with them, but this very one lies elsewhere
     */
    record Found(Kit.Item item, long have, Place where, long stored, boolean exact, boolean another) {
        boolean missing() { return have < item.need(); }

        /** What to take. For a stack all that was there. */
        long left() { return item.any() ? 1 : item.count() - have; }
    }

    /** @param kit as it was given, but with items as they are called now */
    record Check(Kit kit, List<Found> items) {
        List<Found> missing() { return items.stream().filter(Found::missing).toList(); }
        /** Missing things of which a place is known. */
        List<Found> known() { return items.stream().filter(found -> found.missing() && found.where() != null).toList(); }
    }

    /** The summoned pet: empty while nobody knows, a blank name for none. */
    record Pet(String name, String rarity) {
        static final Pet NONE = new Pet("", "");

        Kit.Item item() {
            return new Kit.Item(Kit.PET, name + ";" + rarity, name,
                    "PET:" + name.toUpperCase(java.util.Locale.ROOT).replaceAll("[^A-Z0-9]+", "_") + "|minecraft:bone", Optional.empty(), 1, false, true);
        }

        boolean is(Kit.Item item) {
            String[] key = item.key().split(";", -1);
            return name.equals(key[0]) && (rarity.isEmpty() || key.length < 2 || key[1].isEmpty() || rarity.equals(key[1]));
        }
    }

    private static final Place PETS = new Place("Pets", Optional.of(new MenuButton("kit_pets", "Open Pets", "minecraft:bone",
            "pets", MenuButtons.State.NORMAL, false)), StoragePlaces.NOW, null, null, false);

    private final StorageStore store;
    private final StoragePlaces places;
    private List<Stack> stacks = List.of();
    private Map<String, Stack> byPrint = Map.of();
    private long placesVersion = -1, storeVersion = -1;
    private boolean wasRift;
    private long version;

    KitFinder(StorageStore store, StoragePlaces places) {
        this.store = store;
        this.places = places;
    }

    /** Changes with what lies where. */
    long version() { return version; }

    /** Pages of the storage that nobody has looked at: what is not found could be there. */
    List<PageId> unseen() { return List.copyOf(store.unseen()); }

    /** Takes in what changed. In the Rift no command opens a place. */
    void look(boolean rift) {
        places.look(true, rift);
        if (places.version() == placesVersion && store.version() == storeVersion && rift == wasRift) return;
        placesVersion = places.version();
        storeVersion = store.version();
        wasRift = rift;
        version++;
        stacks = new ArrayList<>();
        for (var thing : places.things()) stacks.add(stack(thing, rift));
        for (var page : store.pages()) {
            var place = place(page, rift);
            for (var slot : page.slots()) {
                if (slot.skyblockId().isEmpty() || places.moved(page.id(), slot)) continue;
                stacks.add(new Stack(slot.skyblockId().get(), slot.priceKey().orElse(""), slot.name(), slot.icon(),
                        slot.details().flatMap(StoragePage.Details::fingerprint), slot.count(), place));
            }
        }
        byPrint = new HashMap<>();
        for (var stack : stacks) stack.print().ifPresent(print -> byPrint.merge(print, stack, (a, b) -> a.carried() ? a : b));
    }

    private static Stack stack(Thing thing, boolean rift) {
        // Pets share one id, which only the price key and the picture tell apart.
        String id = thing.icon().startsWith("PET:") ? Kit.PET : thing.icon();
        return new Stack(id, thing.priceKey(), thing.name(), thing.icon(), thing.fingerprint(), thing.count(),
                thing.kind() == StoragePlaces.Kind.CARRIED ? null : place(thing, rift));
    }

    static Place place(Thing thing, boolean rift) {
        String label = switch (thing.kind()) {
            case SACKS -> thing.spot().isEmpty() ? "Sacks" : thing.spot();
            case CHESTS -> "Island chest";
            case WARDROBE -> "Wardrobe, " + thing.spot().toLowerCase(java.util.Locale.ROOT);
            case ACCESSORIES -> "Accessory Bag " + thing.page();
            default -> thing.kind().label;
        };
        return new Place(label, rift ? Optional.empty() : StoragePlaces.open(thing), thing.seenMillis(), null, thing.chest(),
                thing.kind() == StoragePlaces.Kind.SACKS);
    }

    static Place place(StoragePage page, boolean rift) {
        return new Place(page.id().label(), rift ? Optional.empty() : page.id().open(), page.seenMillis(), page.id(), null, false);
    }

    /** @param pet the summoned one, empty while that is not known: then nothing is said about the kit's */
    Check check(Kit kit, Optional<Pet> pet) {
        var wanted = kit.wanted();
        Set<Stack> taken = Collections.newSetFromMap(new IdentityHashMap<>());
        var exact = new IdentityHashMap<Kit.Item, Stack>();
        var prints = new HashSet<String>();
        // The very item first, whatever became of its name, reforge or tier. Two of a kind never stand in for each other then.
        for (var item : wanted) {
            item.print().ifPresent(print -> {
                prints.add(print);
                var stack = byPrint.get(print);
                if (stack != null && taken.add(stack)) exact.put(item, stack);
            });
        }
        var found = new IdentityHashMap<Kit.Item, Found>();
        for (var item : wanted) {
            var stack = exact.get(item);
            if (item.pet()) {
                boolean here = pet.isEmpty() || pet.get().is(item);
                found.put(item, new Found(item, here ? 1 : 0, here ? null : PETS, 1, true, false));
            } else if (stack == null) {
                found.put(item, alike(item, taken, prints));
            } else {
                var now = item.called(stack.id(), stack.key(), stack.name());
                boolean another = !stack.carried() && stacks.stream().anyMatch(s -> s.carried() && !taken.contains(s) && alike(item, s));
                found.put(item, new Found(now, stack.carried() ? stack.count() : 0, stack.place(), stack.count(), true, another));
            }
        }
        var items = kit.items().stream().map(item -> found.containsKey(item) ? found.get(item).item() : item).toList();
        return new Check(items.equals(kit.items()) ? kit : kit.with(items), wanted.stream().map(found::get).toList());
    }

    private static boolean alike(Kit.Item item, Stack stack) {
        return Kit.kind(item.id(), item.key(), item.name(), stack.id(), stack.key(), stack.name());
    }

    private Found alike(Kit.Item item, Set<Stack> taken, Set<String> prints) {
        boolean single = item.count() < 2;
        long have = 0;
        for (var stack : stacks) {
            if (!stack.carried() || taken.contains(stack) || !alike(item, stack)) continue;
            taken.add(stack);
            have += stack.count();
            if (single) break;
        }
        if (have >= item.need()) return new Found(item, have, null, 0, false, false);
        Stack best = null;
        for (var stack : stacks) {
            if (stack.carried() || taken.contains(stack) || !alike(item, stack)
                    || stack.print().filter(prints::contains).isPresent()) continue;
            if (best == null || BEST.compare(stack, best) < 0) best = stack;
        }
        if (best == null) return new Found(item, have, null, 0, false, false);
        if (best.count() == 1) taken.add(best);
        return new Found(item, have, best.place(), best.count(), false, false);
    }

    /** What a command opens before what one has to walk to, then the most of it, then the freshest reading. */
    private static final Comparator<Stack> BEST = Comparator.comparing((Stack stack) -> stack.place().open().isEmpty())
            .thenComparing(Comparator.comparingLong(Stack::count).reversed())
            .thenComparing(Comparator.comparingLong((Stack stack) -> stack.place().seenMillis()).reversed());
}
