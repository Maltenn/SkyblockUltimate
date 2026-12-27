package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.*;

/** The gift tracker owns no logs. Reprice confirmed counts when the market or price choice changes. */
final class GiftLoot {
    // Fig, Mangrove and Helix Tree Gift rows in items/sources.tsv. Special ids are absent
    // from the ordinary display-name index, or ambiguous (a shard and the creature itself). Shards sell on the
    // Bazaar under their creature's name (ShardIds), not under the ATTRIBUTE_SHARD_ ids of that file:
    // Reptiloid is the Chameleon's and Chop the Hummingbird's (NotEnoughUpdates-REPO, attribute_shards.json).
    private static final Map<String, String> IDS = Map.ofEntries(
            Map.entry("Forest Essence", "ESSENCE_FOREST"),
            Map.entry("Tender Wood", "TENDER_WOOD"), Map.entry("Vinesap", "VINESAP"),
            Map.entry("Stretching Sticks", "STRETCHING_STICKS"), Map.entry("Deep Root", "DEEP_ROOT"),
            Map.entry("Sweep Booster", "SWEEP_BOOSTER"), Map.entry("Signal Enhancer", "SIGNAL_ENHANCER"),
            Map.entry("Foraging Wisdom Booster", "FORAGING_WISDOM_BOOSTER"),
            Map.entry("First Impression I", "ENCHANTMENT_ULTIMATE_FIRST_IMPRESSION_1"),
            Map.entry("Missile I", "ENCHANTMENT_ULTIMATE_MISSILE_1"), Map.entry("Karma I", "ENCHANTMENT_KARMA_1"),
            Map.entry("Chameleon", ShardIds.productId("Chameleon")),
            Map.entry("Hummingbird", ShardIds.productId("Hummingbird")), Map.entry("Tree the Fish", "TREE_THE_FISH"),
            Map.entry("Fading White Rune I", "AXE_FADING_WHITE_RUNE;1"),
            Map.entry("Fading Green Rune I", "AXE_FADING_GREEN_RUNE;1"),
            Map.entry("Fading Blue Rune I", "AXE_FADING_BLUE_RUNE;1"),
            Map.entry("Forest's Favor", "FORESTS_FAVOR"), Map.entry("Mango Dye", "DYE_MANGO"));

    private final Tracker tracker;
    private final Prices prices;
    private record Gain(long at, int count) {}
    private record Range(long at, int max) {}
    private final Map<String, Gain> recent = new HashMap<>();
    private final Map<String, Range> waiting = new HashMap<>();

    GiftLoot(Tracker tracker, Prices prices) {
        this.tracker = tracker;
        this.prices = prices;
    }

    private String id(String name) {
        String known = IDS.get(name);
        return known != null ? known : prices.idForName(name).orElse("");
    }

    boolean rare(String tree, String name) {
        // Base chances only. The displayed roll can include bonuses.
        return switch (id(name)) {
            case "SWEEP_BOOSTER" -> tree.equals("fig");
            case "FORAGING_WISDOM_BOOSTER", "ENCHANTMENT_ULTIMATE_FIRST_IMPRESSION_1",
                    "ENCHANTMENT_ULTIMATE_MISSILE_1", "AXE_FADING_GREEN_RUNE;1", "AXE_FADING_WHITE_RUNE;1" ->
                    tree.equals("fig") || tree.equals("mangrove");
            case "ENCHANTMENT_KARMA_1", "PET_ITEM_FORAGING_SKILL_BOOST_EPIC", "FORESTS_FAVOR",
                    "AXE_FADING_BLUE_RUNE;1" -> tree.equals("helix");
            case "SHARD_HUMMINGBIRD", "SHARD_CHAMELEON", "DYE_MANGO", "TREE_THE_FISH" ->
                    tree.equals("helix") || tree.equals("fig") || tree.equals("mangrove");
            default -> false;
        };
    }

    void reset() {
        recent.clear();
        waiting.clear();
    }

    boolean inventory(ItemGained item, long now, String source) {
        String name = switch (item.id()) {
            case "TENDER_WOOD" -> "Tender Wood";
            case "VINESAP" -> "Vinesap";
            default -> item.name();
        };
        return gain(name, item.count(), now, 4000, true, source);
    }

    boolean sacks(ChatReceived chat, long now, boolean open, String source) {
        if (!open && waiting.isEmpty()) return false;
        if (chat.hover().isEmpty() || !SackPatterns.SUMMARY.compiled().matcher(chat.text()).matches()) return false;
        boolean changed = false;
        for (String part : chat.hover()) for (String line : part.split("\n")) {
            var row = SackPatterns.ROW.compiled().matcher(line);
            if (!row.matches()) continue;
            long count = Long.parseLong(row.group("delta").replace(",", ""));
            if (count > 0 && count <= Integer.MAX_VALUE)
                changed |= gain(row.group("item").strip(), (int) count, now, 30_000, open, source);
        }
        return changed;
    }

    private boolean gain(String name, int count, long now, long window, boolean keepEarly, String source) {
        if (count <= 0) return false;
        var range = waiting.remove(name);
        if (range != null && now - range.at <= window && count <= range.max) {
            found(name, count, source);
            return true;
        }
        // Only keep early evidence briefly. A sack summary can cover unrelated earlier cuts.
        if (keepEarly) {
            if (recent.size() >= 64) recent.clear();
            recent.put(name, new Gain(now, count));
        }
        return false;
    }

    /** Coins at the price of this moment, for the Earnings card. Without a price they stay unknown. */
    private double found(String name, int count, String source) {
        double coins = price(name, source) * count;
        tracker.count("item:" + name, count);
        if (coins > 0) tracker.count("coins", coins);
        return coins;
    }

    double record(TreeGiftBlock.Gift gift, long now, String source) {
        waiting.values().removeIf(range -> now - range.at > 30_000);
        Map<String, Integer> bonus = new HashMap<>();
        gift.bonuses.forEach(name -> bonus.merge(name, 1, Integer::sum));
        bonus.forEach((name, n) -> gift.amounts.merge(name, n, Math::max));
        gift.ranges.forEach((name, max) -> {
            waiting.remove(name);
            if (gift.amounts.containsKey(name) || log(name)) return;
            Gain gain = recent.get(name);
            if (gain != null && now - gain.at <= 4000 && gain.count <= max) gift.amounts.put(name, gain.count);
            else waiting.put(name, new Range(now, max));
        });
        recent.clear();
        double value = 0;
        for (var entry : gift.amounts.entrySet()) {
            String name = entry.getKey();
            int count = entry.getValue();
            switch (name) {
                case "Forest Whispers", "Desert Whispers" -> tracker.count("whispers", count);
                case "HOTF Experience" -> tracker.count("hotf", count);
                case "Foraging Experience" -> tracker.count("foraging_xp", count);
                default -> {
                    if (log(name)) continue;
                    value += found(name, count, source);
                }
            }
        }
        return value;
    }

    private boolean log(String name) {
        return Woods.byName(name).isPresent() || Woods.byId(id(name)).isPresent();
    }

    double price(String name, String source) {
        String key = id(name);
        if (key.isEmpty()) return 0;
        if (source.equals("npc")) return prices.npcSell(key).orElse(0);
        var market = source.equals("sell_order") ? prices.bazaarBuy(key) : prices.bazaarSell(key);
        if (market.isEmpty()) market = prices.lowestBin(key);
        return market.isPresent() ? market.getAsDouble() : prices.npcSell(key).orElse(0);
    }
}
