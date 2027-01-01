package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import java.util.ArrayList;
import java.util.HashMap;
import io.github.maltenn.skyblockultimate.api.estimate.UpgradeValue;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Function;

record StoragePage(PageId id, String title, int size, List<Slot> slots, long seenMillis) {
    /** A tooltip longer than this is cut, so one odd item cannot fill the file. */
    private static final int TIP_LINES = 80;
    private static final int TIP_CHARS = 6_000;

    /**
     * @param details what only the full item tells, empty until it was read
     * @param glint whether the game drew it with the enchantment glint
     * @param tip the tooltip as the game wrote it, with colour codes and the name first; empty on pages
     *     saved before tooltips were kept
     */
    record Slot(int index, String itemId, Optional<String> skyblockId, int count, String name, boolean soulbound,
            boolean glint, Optional<Details> details, List<String> tip) {
        Slot(int index, String itemId, Optional<String> skyblockId, int count, String name) {
            this(index, itemId, skyblockId, count, name, false, Optional.empty(), List.of());
        }

        Slot(int index, String itemId, Optional<String> skyblockId, int count, String name, boolean soulbound,
                Optional<Details> details, List<String> tip) {
            this(index, itemId, skyblockId, count, name, soulbound, false, details, tip);
        }

        Slot {
            tip = cut(tip);
            if (name.length() > 64) {
                name = name.substring(0, Character.isHighSurrogate(name.charAt(63)) ? 63 : 64);
            }
        }

        Optional<String> priceKey() {
            return details.map(Details::priceKey).or(this::skyblockId);
        }

        /** What to ask for its worth: two pets of a kind can be worth very different amounts. */
        Optional<String> copyKey() {
            return priceKey().map(key -> StorageStock.copyKey(key, name));
        }

        Slot with(Optional<Details> details) {
            return new Slot(index, itemId, skyblockId, count, name, soulbound, glint, details, tip);
        }

        /**
         * What to draw it with: pets share the id {@code PET}, their price key tells which one it is. The
         * plain item follows, for one the item list does not know.
         */
        String icon() {
            String known = known();
            String icon = known.equals(itemId) ? known : known + "|" + itemId;
            return glint ? Element.ItemIcon.GLINT + icon : icon;
        }

        private String known() {
            return details.map(Details::priceKey).filter(key -> skyblockId.filter("PET"::equals).isPresent()
                            && key.indexOf(';') > 0).map(key -> "PET:" + key.substring(0, key.indexOf(';')))
                    .or(this::skyblockId).orElse(itemId);
        }

        /** The name in its colours. */
        String title() {
            return tip.isEmpty() ? name : tip.getFirst();
        }

        List<String> lore() {
            return tip.isEmpty() ? tip : tip.subList(1, tip.size());
        }

        private static List<String> cut(List<String> lines) {
            int chars = 0;
            for (int i = 0; i < lines.size(); i++) {
                chars += lines.get(i).length();
                if (i == TIP_LINES || chars > TIP_CHARS) return List.copyOf(lines.subList(0, i));
            }
            return List.copyOf(lines);
        }

        boolean sameItem(Slot other) {
            return index == other.index && count == other.count && itemId.equals(other.itemId)
                    && skyblockId.equals(other.skyblockId) && name.equals(other.name);
        }
    }

    /** @param facts what was put into it ({@link ItemFacts}), empty for a stack and for what was seen before they were kept */
    record Details(String priceKey, Optional<String> fingerprint, String facts, UpgradeValue upgrades) {
        Details(String priceKey, Optional<String> fingerprint, String facts) {
            this(priceKey, fingerprint, facts, UpgradeValue.NONE);
        }

        Details(String priceKey, Optional<String> fingerprint) {
            this(priceKey, fingerprint, "");
        }

        Details {
            if (priceKey.isBlank()) throw new IllegalArgumentException("No price key");
        }
    }

    StoragePage {
        slots = List.copyOf(slots);
    }

    StoragePage seenAt(long millis) {
        return new StoragePage(id, title, size, slots, millis);
    }

    int used() { return slots.size(); }
    int free() { return size - used(); }
    boolean full() { return free() == 0; }
    /** Whether {@link #free} can be told: the Personal Vault's locked slots look like empty ones. */
    boolean counted() { return id.kind() != StorageLayout.Kind.VAULT || full(); }
    /** "Full", "12 free", or how many items lie in a vault. */
    String room() {
        return full() ? "Full" : counted() ? free() + " free" : used() + (used() == 1 ? " item" : " items");
    }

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
            slot.details.ifPresent(d -> result.put(slot.index + id.kind().first(), d));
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
                    slot.details.flatMap(Details::fingerprint), slot.name, slot.count, slot.soulbound,
                    slot.details.map(Details::upgrades).orElse(UpgradeValue.NONE))));
        }
        return new StorageStock.Page(id.kind().id, id.number(), seenMillis, entries);
    }

    record Value(double coins, boolean partial) {}

    Value value(Function<String, OptionalDouble> prices) {
        double coins = 0;
        boolean partial = false;
        for (Slot slot : slots) {
            var key = slot.copyKey();
            if (key.isEmpty()) continue;
            OptionalDouble price = prices.apply(key.get());
            if (price.isEmpty()) partial = true;
            else coins += price.getAsDouble() * slot.count();
        }
        return new Value(coins, partial);
    }
}
