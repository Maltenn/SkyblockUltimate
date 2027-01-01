package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.ToNumberPolicy;
import com.google.gson.reflect.TypeToken;
import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * What was put into a piece of gear, as text beside a remembered storage page: only an open menu has the item itself,
 * and without its upgrades nobody can say later what it is worth. Holds fields that say something about its worth and
 * nothing else, so no id and no player's name is ever kept.
 */
final class ItemFacts {
    private static final Gson JSON = new GsonBuilder().disableHtmlEscaping()
            .setObjectToNumberStrategy(ToNumberPolicy.LONG_OR_DOUBLE).create();
    private static final int MOST_CHARS = 3_000;
    private static final Set<String> KEPT = kept();

    private ItemFacts() {}

    private static Set<String> kept() {
        var keys = new HashSet<>(Set.of("baseStatBoostPercentage", "item_tier", "is_shiny", "donated_museum", "new_years_cake",
                "gem_types", "winning_bid", "additional_coins", "edition", "dyed_color", "timestamp"));
        for (var row : UpgradeTable.load().rows()) keys.addAll(row.fields());
        return keys;
    }

    /** Empty for a stack and for a pet: their price key says it all. Old armor can have a color and no id of its own. */
    static String of(SkyblockItem item) {
        if (item.uuid().filter(id -> !id.isBlank()).isEmpty() && item.number(PieceColor.FIELD).isEmpty() || item.pet().isPresent()) return "";
        var out = new JsonObject();
        // A long tooltip is kept without its last line, which says these two.
        if (!item.type().isEmpty()) out.addProperty("type", item.type());
        item.rarity().ifPresent(rarity -> out.addProperty("rarity", rarity.name()));
        if (item.recombobulated()) out.addProperty("recomb", true);
        item.reforge().ifPresent(reforge -> out.addProperty("reforge", reforge));
        if (item.stars() != 0) out.addProperty("stars", item.stars());
        if (item.hotPotatoBooks() != 0) out.addProperty("books", item.hotPotatoBooks());
        if (item.artOfWar()) out.addProperty("war", true);
        if (!item.enchantments().isEmpty()) out.add("enchants", JSON.toJsonTree(new TreeMap<>(item.enchantments())));
        if (!item.gems().isEmpty()) out.add("gems", JSON.toJsonTree(new TreeMap<>(item.gems())));
        if (!item.unlockedGemSlots().isEmpty()) out.add("slots", JSON.toJsonTree(item.unlockedGemSlots()));
        var more = new TreeMap<String, Object>();
        item.attributes().forEach((key, value) -> {
            if (KEPT.contains(key)) more.put(key, value);
        });
        if (!more.isEmpty()) out.add("more", JSON.toJsonTree(more));
        String text = JSON.toJson(out);
        return text.length() > MOST_CHARS ? "" : text;
    }

    /** The item as far as its worth goes. Empty for one whose upgrades were never noted. */
    static Optional<SkyblockItem> read(StoragePage.Slot slot) {
        String facts = slot.details().map(StoragePage.Details::facts).orElse("");
        if (facts.isEmpty() || slot.skyblockId().isEmpty()) return Optional.empty();
        var plain = plain(slot.skyblockId().get(), slot.name(), slot.tip(), slot.count());
        try {
            var in = JSON.fromJson(facts, JsonObject.class);
            return Optional.of(new SkyblockItem(plain.id(), Optional.empty(), plain.name(), plain.lore(), plain.count(),
                    in.has("rarity") ? Optional.of(Rarity.valueOf(in.get("rarity").getAsString())) : plain.rarity(),
                    in.has("type") ? in.get("type").getAsString() : plain.type(), in.has("recomb"),
                    in.has("reforge") ? Optional.of(in.get("reforge").getAsString()) : Optional.empty(),
                    in.has("stars") ? in.get("stars").getAsInt() : 0, in.has("books") ? in.get("books").getAsInt() : 0, in.has("war"),
                    in.has("enchants") ? JSON.fromJson(in.get("enchants"), new TypeToken<Map<String, Integer>>() {}) : Map.of(),
                    in.has("gems") ? JSON.fromJson(in.get("gems"), new TypeToken<Map<String, String>>() {}) : Map.of(),
                    in.has("slots") ? JSON.fromJson(in.get("slots"), new TypeToken<List<String>>() {}) : List.of(), Optional.empty(),
                    in.has("more") ? JSON.fromJson(in.get("more"), new TypeToken<Map<String, Object>>() {}) : Map.of()));
        } catch (JsonParseException | IllegalStateException | IllegalArgumentException | NullPointerException damaged) {
            return Optional.empty();
        }
    }

    /** An item of which only its words are known. */
    static SkyblockItem plain(String id, String name, List<String> tip, int count) {
        var lore = tip.stream().skip(1).map(line -> line.replaceAll("\u00a7.", "")).toList();
        Optional<Rarity> rarity = Optional.empty();
        String type = "";
        for (String line : lore.reversed()) {
            var match = MenuItemPatterns.RARITY_LINE.compiled().matcher(line.strip());
            if (!match.matches()) continue;
            rarity = Rarity.parse(match.group("rarity"));
            type = match.group("type") == null ? "" : match.group("type").strip();
            break;
        }
        return new SkyblockItem(id, Optional.empty(), name, lore, count, rarity, type, false, Optional.empty(), 0, 0, false,
                Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }
}
