package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

/** Retains only the last inventory and held readings, plus the selected count while away. */
final class VacuumBag {
    // UNVERIFIED: docs/game/farming-garden.md (wiki).
    static final long LIMIT = 40;
    private static final int SLOTS = 36;
    private static final long PER_PEST = 5;

    static long fortune(long pests) {
        return Math.min(pests, LIMIT) * PER_PEST;
    }

    private record Reading(String key, List<String> lore, OptionalLong pests) {}

    private final Map<Integer, Reading> slots = new HashMap<>();
    private Reading held;
    private Reading selected;
    private boolean snapshotAfterHeld;
    private boolean away;

    OptionalLong pests() {
        return selected == null ? OptionalLong.empty() : selected.pests();
    }

    boolean away() {
        return away;
    }

    void clear() {
        slots.clear();
        held = selected = null;
        snapshotAfterHeld = false;
        away = false;
    }

    private Reading read(SkyblockItem item, Reading previous) {
        String key = item.uuid().orElse(item.id());
        if (previous != null && previous.key().equals(key) && previous.lore().equals(item.lore())) return previous;
        if (selected != null && selected.key().equals(key) && selected.lore().equals(item.lore())) return selected;
        return new Reading(key, item.lore(), VacuumRead.pests(item));
    }

    void held(Optional<SkyblockItem> item) {
        held = item.filter(VacuumRead::vacuum).map(i -> read(i, held)).orElse(null);
        // Switching tools must not restore an older inventory count.
        if (held == null) {
            if (snapshotAfterHeld && !slots.isEmpty()) choose();
            return;
        }
        snapshotAfterHeld = false;
        if (held.pests().isPresent()) {
            selected = held;
            away = false;
        } else {
            slots.values().removeIf(reading -> reading.key().equals(held.key()));
            choose();
        }
    }

    void inventory(Map<Integer, SkyblockItem> items) {
        snapshotAfterHeld = true;
        for (int slot = 0; slot < SLOTS; slot++) {
            var item = items.get(slot);
            if (item != null && VacuumRead.vacuum(item)) slots.put(slot, read(item, slots.get(slot)));
            else slots.remove(slot);
        }
        if (slots.isEmpty()) {
            away = true;
        } else if (held == null || held.pests().isEmpty()) {
            choose();
        } else {
            away = false;
        }
    }

    private void choose() {
        away = false;
        Reading best = null;
        for (Reading candidate : slots.values()) {
            if (candidate.pests().isEmpty()) continue;
            if (selected != null && selected.key().equals(candidate.key())) {
                best = candidate;
                break;
            }
            if (best == null || candidate.pests().getAsLong() > best.pests().getAsLong()) best = candidate;
        }
        selected = best;
    }
}
