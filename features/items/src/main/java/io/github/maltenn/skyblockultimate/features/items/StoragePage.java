package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Function;

record StoragePage(PageId id, String title, int size, List<Slot> slots, long seenMillis) {
    /**
     * @param details what only the full item tells, empty until it was read
     */
    record Slot(int index, String itemId, Optional<String> skyblockId, int count, String name, boolean soulbound,
            Optional<Details> details) {
        Slot(int index, String itemId, Optional<String> skyblockId, int count, String name) {
            this(index, itemId, skyblockId, count, name, false, Optional.empty());
        }

        Slot {
            if (name.length() > 64) {
                name = name.substring(0, Character.isHighSurrogate(name.charAt(63)) ? 63 : 64);
            }
        }

        Optional<String> priceKey() {
            return details.map(Details::priceKey).or(this::skyblockId);
        }

        Slot with(Optional<Details> details) {
            return new Slot(index, itemId, skyblockId, count, name, soulbound, details);
        }

        boolean sameItem(Slot other) {
            return index == other.index && count == other.count && itemId.equals(other.itemId)
                    && skyblockId.equals(other.skyblockId) && name.equals(other.name);
        }
    }

    record Details(String priceKey, Optional<String> fingerprint) {
        Details {
            if (priceKey.isBlank()) throw new IllegalArgumentException("No price key");
        }
    }

    StoragePage {
        slots = List.copyOf(slots);
    }

    int used() { return slots.size(); }
    int free() { return size - used(); }
    boolean full() { return free() == 0; }

    /** The same slots with the same items, whatever else is known about them. */
    boolean sameItems(StoragePage other) {
        if (size != other.size || slots.size() != other.slots.size()) return false;
        for (int i = 0; i < slots.size(); i++) if (!slots.get(i).sameItem(other.slots.get(i))) return false;
        return true;
    }

    /** By menu slot. */
    Map<Integer, Details> details() {
        var result = new HashMap<Integer, Details>();
        for (Slot slot : slots) {
            slot.details.ifPresent(d -> result.put(slot.index + StorageLayout.CONTENT_FIRST_SLOT, d));
        }
        return result;
    }

    /** What an earlier reading knew about items that have not moved. */
    StoragePage keepDetails(StoragePage old) {
        var known = new HashMap<Integer, Slot>();
        for (Slot slot : old.slots) if (slot.details.isPresent()) known.put(slot.index, slot);
        return new StoragePage(id, title, size, slots.stream().map(slot -> {
            Slot before = known.get(slot.index);
            return slot.details.isPresent() || before == null || !slot.sameItem(before) ? slot : slot.with(before.details);
        }).toList(), seenMillis);
    }

    StorageStock.Page stock() {
        var entries = new ArrayList<StorageStock.Entry>();
        for (Slot slot : slots) {
            slot.priceKey().ifPresent(key -> entries.add(new StorageStock.Entry(key,
                    slot.details.flatMap(Details::fingerprint), slot.name, slot.count, slot.soulbound)));
        }
        return new StorageStock.Page(id.kind().id, id.number(), seenMillis, entries);
    }

    record Value(double coins, boolean partial) {}

    Value value(Function<String, OptionalDouble> prices) {
        double coins = 0;
        boolean partial = false;
        for (Slot slot : slots) {
            if (slot.priceKey().isEmpty()) continue;
            OptionalDouble price = prices.apply(slot.priceKey().get());
            if (price.isEmpty()) partial = true;
            else coins += price.getAsDouble() * slot.count();
        }
        return new Value(coins, partial);
    }
}
