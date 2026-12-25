package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.Set;

record MinionStorageReading(String name, int tier, Map<String, Long> stored, long storedTotal,
                            OptionalLong capacity, OptionalDouble actionSeconds) {
    // Provisional five-column storage area, pending a live menu capture.
    private static final Set<Integer> STORAGE = Set.of(
            21, 22, 23, 24, 25,
            30, 31, 32, 33, 34,
            39, 40, 41, 42, 43);
    private static final int HOPPER = 28;
    /** Source: SkyHanni MinionFeatures.kt (MINION_FUEL_SLOT); not in a recording. */
    private static final int FUEL = 19;
    /** Source: no reference; UNVERIFIED */
    static final TextPattern LOCKED = TextPattern.of("menu.minion_storage.locked",
            "(?i)(?:Storage Slot )?Locked", "Locked", "Storage Slot Locked");

    /** The icon of an empty fuel slot. Source: no reference; UNVERIFIED. Another name only means no fuel advice. */
    static final TextPattern NO_FUEL = TextPattern.of("menu.minion.no_fuel",
            "(?i)(?:Minion )?Fuel(?: Slot)?", "Fuel", "Minion Fuel");

    MinionStorageReading {
        stored = Map.copyOf(stored);
    }

    static Optional<String> storageId(MenuItem item) {
        if (!STORAGE.contains(item.slot()) || item.count() <= 0
                || LOCKED.compiled().matcher(item.name().strip()).matches()) return Optional.empty();
        return item.skyblockId().filter(id -> !id.isBlank());
    }

    static Optional<MinionStorageReading> read(Menu menu) {
        return MinionMenuReading.read(menu).map(info -> {
            var stored = new HashMap<String, Long>();
            for (var item : menu.items()) {
                storageId(item).ifPresent(id -> stored.merge(id, (long) item.count(), Long::sum));
            }
            return new MinionStorageReading(info.name(), info.tier(), stored,
                    stored.values().stream().mapToLong(Long::longValue).sum(),
                    info.current().storage(), info.current().time());
        });
    }

    /** Only true when the menu says so: fuel that burns has an item ID, and a slot we cannot read is no empty one. */
    static boolean noFuel(Menu menu) {
        return menu.item(FUEL).filter(item -> item.skyblockId().isEmpty()
                && NO_FUEL.compiled().matcher(item.name().strip()).matches()).isPresent();
    }

    /** What the hopper of this minion holds, or {@link PlacedMinion#NONE} without one. */
    static long heldCoins(Menu menu) {
        return menu.item(HOPPER).stream().flatMap(item -> item.lore().stream())
                .map(line -> MinionPatterns.HELD_COINS.compiled().matcher(line)).filter(java.util.regex.Matcher::matches)
                .flatMapToLong(match -> MinionPatterns.coins(match.group("coins")).stream()).findFirst().orElse(PlacedMinion.NONE);
    }

    Optional<String> mainItem() {
        return stored.entrySet().stream().min(Map.Entry.<String, Long>comparingByValue().reversed()
                .thenComparing(Map.Entry.comparingByKey())).map(Map.Entry::getKey);
    }

    boolean full() {
        return capacity.isPresent() && storedTotal >= capacity.getAsLong();
    }
}
