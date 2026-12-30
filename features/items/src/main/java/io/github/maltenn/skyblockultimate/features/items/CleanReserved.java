package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ItemLocks;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.features.items.CleanStock.Held;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** What the player promised to something: locks, kits, the shopping list with everything its crafts take, pins and tags. */
final class CleanReserved {
    /** Steps down from a goal. Deeper there are only raw materials anyway. */
    private static final int DEEP = 6;

    private record KitItem(String kit, Kit.Item item) {}

    private final Set<String> locked = new HashSet<>();
    private final Set<String> slots = new HashSet<>();
    private final Set<String> named = new HashSet<>();
    private final Set<String> pinned = new HashSet<>();
    private final Set<String> tagged;
    private final Map<String, String> goals = new HashMap<>();
    private final Map<String, String> kitPrints = new HashMap<>();
    private final List<KitItem> kitKinds = new ArrayList<>();
    private final Prices prices;

    /**
     * @param shopping the shopping list as it is saved
     * @param lockedSlots inventory slots nothing may leave
     */
    CleanReserved(Settings settings, Prices prices, Recipes recipes, List<Kit> kits, String shopping, SlotSet lockedSlots,
            Map<Integer, SkyblockItem> inventory, List<Held> all) {
        this.prices = prices;
        for (String key : ItemLocks.parse(settings.get(ItemLocks.LOCKED))) {
            locked.add(key);
            locked.add(StorageStock.fingerprint(key));
        }
        inventory.forEach((slot, item) -> {
            if (lockedSlots.contains(slot)) slots.add(item.uuid().filter(id -> !id.isBlank()).map(StorageStock::fingerprint)
                    .orElseGet(() -> prices.priceKey(item)));
        });
        NameList.parse(settings.get(BulkSell.KEEP)).forEach(name -> named.add(name.toLowerCase(Locale.ROOT)));
        for (var pin : PinList.parse(settings.get(SackPins.ITEMS)).pins()) pinned.add(pin.query().toLowerCase(Locale.ROOT));
        tagged = StorageTags.parse(settings.get(StorageBrowser.TAGS)).keySet();
        for (var goal : ShoppingListBook.resolve(shopping, prices, recipes).goals()) {
            promise(recipes, goal.key(), prices.nameForId(goal.key()).orElse(goal.key()), 0);
        }
        var here = new HashSet<String>();
        for (var held : all) held.print().ifPresent(here::add);
        for (var kit : kits) for (var item : kit.wanted()) {
            item.print().ifPresent(print -> kitPrints.putIfAbsent(print, kit.name()));
            // Its own copy was never seen: any of its kind could be the one.
            if (item.print().filter(here::contains).isEmpty()) kitKinds.add(new KitItem(kit.name(), item));
        }
    }

    private void promise(Recipes recipes, String key, String goal, int depth) {
        if (depth > DEEP || goals.putIfAbsent(key, goal) != null) return;
        for (var recipe : recipes.producing(key)) {
            if (recipe.kind() != RecipeKind.CRAFTING && recipe.kind() != RecipeKind.FORGE) continue;
            long in = recipe.inputs().stream().mapToLong(RecipeStack::count).sum();
            long out = recipe.outputs().stream().mapToLong(RecipeStack::count).sum();
            // Taking a block apart is no way to a material.
            if (in < out && recipe.inputs().size() == 1) continue;
            recipe.inputs().forEach(input -> promise(recipes, input.key(), goal, depth + 1));
        }
    }

    Optional<String> of(Held held) {
        String id = held.id(), print = held.print().orElse("");
        if (locked.contains(print) || locked.contains(id)) return Optional.of("Locked");
        if (slots.contains(print.isEmpty() ? held.key() : print)) return Optional.of("In a locked slot");
        String kit = kitPrints.get(print);
        if (kit == null) kit = kitKinds.stream().filter(k -> Kit.kind(k.item().id(), k.item().key(), k.item().name(), id, held.key(), held.name()))
                .map(KitItem::kit).findFirst().orElse(null);
        if (kit != null) return Optional.of("In your kit " + kit);
        String goal = goals.get(held.key());
        if (goal == null) goal = goals.get(id);
        if (goal != null) return Optional.of("For " + goal);
        if (tagged.contains(id)) return Optional.of("You tagged it");
        String name = held.name().toLowerCase(Locale.ROOT), called = prices.nameForId(held.key()).orElse("").toLowerCase(Locale.ROOT);
        String key = held.key().toLowerCase(Locale.ROOT);
        if (pinned.contains(name) || pinned.contains(key) || pinned.contains(called)) return Optional.of("A pinned sack item");
        if (named.contains(name) || named.contains(called)) return Optional.of("On your keep list");
        return Optional.empty();
    }
}
