package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

/** One allocation of the shopping list. Reserve Kat's explicit shares before gear infers rows from the remainder. */
final class UpgradeList {
    static final Setting<Boolean> ENABLED = Setting.toggle("items.shopping_list.enabled", true);
    static final String FULL = "The shopping list holds " + ShoppingListBook.MOST + " items";
    private static final String SHARES = "kat_shares";

    private final Tracker tracker;
    private final Prices prices;
    private final String text;
    private final Map<String, Long> left = new HashMap<>();
    private final Map<String, Map<String, Long>> pets = new LinkedHashMap<>();

    static Tracker tracker(FeatureContext context) {
        return context.service(Trackers.class).tracker(Id.of("shopping_list"));
    }

    UpgradeList(Tracker tracker, Prices prices, String text) {
        this.tracker = tracker;
        this.prices = prices;
        this.text = text;
        // Each line stores a stable step key and its recipe in the shopping list's own format.
        tracker.label(SHARES).ifPresent(saved -> saved.lines().forEach(line -> {
            int split = line.indexOf('\t');
            if (split < 1) return;
            var recipe = PinList.parse(line.substring(split + 1), ShoppingListBook.MOST);
            if (recipe.errors() != 0) return;
            Map<String, Long> parts = new LinkedHashMap<>();
            for (var pin : recipe.pins()) parts.put(ShoppingListBook.keyOf(pin.query()), pin.goal().orElse(1));
            if (allot(parts)) pets.put(line.substring(0, split), parts);
        }));
    }

    boolean allot(Map<String, Long> needs) {
        if (needs.isEmpty()) return false;
        for (var part : needs.entrySet()) {
            long have = left.computeIfAbsent(part.getKey(),
                    id -> ShoppingListBook.amount(text, id, ShoppingListBook.name(prices, id)));
            if (have < part.getValue()) return false;
        }
        needs.forEach((id, count) -> left.put(id, left.get(id) - count));
        return true;
    }

    boolean listed(String pet, Map<String, Long> needs) {
        return needs.equals(pets.get(pet));
    }

    /** Publish once, only if the entire recipe fits. A null pet denotes a gear row. */
    boolean buy(Settings settings, String pet, Map<String, Long> needs, boolean off) {
        String updated = text;
        for (var part : needs.entrySet()) {
            var next = ShoppingListBook.adjust(updated, part.getKey(),
                    ShoppingListBook.name(prices, part.getKey()), off ? -part.getValue() : part.getValue());
            if (next.isEmpty()) return false;
            updated = next.get();
        }
        if (pet != null) {
            if (off) pets.remove(pet);
            else pets.put(pet, needs);
            save();
        }
        settings.set(ShoppingList.ITEMS, updated);
        return true;
    }

    /** Also called on manual edits so a deleted share cannot reappear when the player types the item again. */
    void save() {
        if (pets.isEmpty()) {
            tracker.removeLabel(SHARES);
            return;
        }
        var lines = new StringJoiner("\n");
        pets.forEach((key, parts) -> {
            var recipe = new StringJoiner(";");
            parts.forEach((id, amount) -> recipe.add(ShoppingListBook.targetKey(id) + ":" + amount));
            lines.add(key + "\t" + recipe);
        });
        tracker.setLabel(SHARES, lines.toString());
    }
}
