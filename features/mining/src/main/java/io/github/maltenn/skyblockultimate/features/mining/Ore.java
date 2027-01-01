package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Raw units per craft in bundled recipes.json. Forge products are claims, never mined drops. */
enum Ore {
    MITHRIL("Mithril", "MITHRIL_ORE", "ENCHANTED_MITHRIL"),
    TITANIUM("Titanium", "TITANIUM_ORE", "ENCHANTED_TITANIUM"),
    GLACITE("Glacite", "GLACITE", "ENCHANTED_GLACITE"),
    TUNGSTEN("Tungsten", "TUNGSTEN", "ENCHANTED_TUNGSTEN"),
    UMBER("Umber", "UMBER", "ENCHANTED_UMBER"),
    HARD_STONE("Hard Stone", "HARD_STONE", "ENCHANTED_HARD_STONE", 576, "CONCENTRATED_STONE", "Concentrated Stone"),
    GOLD("Gold Ingot", "GOLD_INGOT", "ENCHANTED_GOLD", 160, "ENCHANTED_GOLD_BLOCK", "Enchanted Gold Block"),
    IRON("Iron Ingot", "IRON_INGOT", "ENCHANTED_IRON", 160, "ENCHANTED_IRON_BLOCK", "Enchanted Iron Block"),
    COAL("Coal", "COAL", "ENCHANTED_COAL", 160, "ENCHANTED_COAL_BLOCK", "Enchanted Coal Block"),
    COBBLESTONE("Cobblestone", "COBBLESTONE", "ENCHANTED_COBBLESTONE"),
    EMERALD("Emerald", "EMERALD", "ENCHANTED_EMERALD", 160, "ENCHANTED_EMERALD_BLOCK", "Enchanted Emerald Block"),
    ICE("Ice", "ICE", "ENCHANTED_ICE", 160, "ENCHANTED_PACKED_ICE", "Enchanted Packed Ice"),
    DIAMOND("Diamond", "DIAMOND", "ENCHANTED_DIAMOND", 160, "ENCHANTED_DIAMOND_BLOCK", "Enchanted Diamond Block"),
    LAPIS("Lapis Lazuli", "INK_SACK:4", "ENCHANTED_LAPIS_LAZULI", 160, "ENCHANTED_LAPIS_LAZULI_BLOCK", "Enchanted Lapis Block"),
    REDSTONE("Redstone", "REDSTONE", "ENCHANTED_REDSTONE", 160, "ENCHANTED_REDSTONE_BLOCK", "Enchanted Redstone Block"),
    QUARTZ("Nether Quartz", "QUARTZ", "ENCHANTED_QUARTZ", 160, "ENCHANTED_QUARTZ_BLOCK", "Enchanted Quartz Block"),
    OBSIDIAN("Obsidian", "OBSIDIAN", "ENCHANTED_OBSIDIAN");

    record Form(Ore ore, long units) {}

    static final Ore[] ALL = values();
    private static final Map<String, Form> FORMS = new HashMap<>();
    static {
        for (Ore ore : ALL) {
            register(ore.raw, ore.label, new Form(ore, 1));
            register(ore.enchanted, "Enchanted " + ore.label, new Form(ore, ore.ratio));
            if (ore.block != null) register(ore.block, ore.blockName, new Form(ore, ore.ratio * ore.ratio));
        }
        FORMS.put("Enchanted Gold", FORMS.get(GOLD.enchanted));
        FORMS.put("Enchanted Iron", FORMS.get(IRON.enchanted));
        FORMS.put("Enchanted Quartz", FORMS.get(QUARTZ.enchanted));
        // The item names of Hypixel's own list, which sack messages use.
        FORMS.put("Redstone Dust", FORMS.get(REDSTONE.raw));
        FORMS.put("Enchanted Redstone Dust", FORMS.get(REDSTONE.enchanted));
        FORMS.put("Enchanted Lapis Lazuli Block", FORMS.get("Enchanted Lapis Block"));
    }

    final String label, raw, enchanted, counter, coinCounter;
    final long ratio;
    private final String block, blockName;

    Ore(String label, String raw, String enchanted) {
        this(label, raw, enchanted, 160, null, null);
    }

    Ore(String label, String raw, String enchanted, long ratio, String block, String blockName) {
        this.label = label;
        this.raw = raw;
        this.enchanted = enchanted;
        this.ratio = ratio;
        this.block = block;
        this.blockName = blockName;
        counter = name().toLowerCase(Locale.ROOT);
        coinCounter = counter + "_coins";
    }

    private static void register(String id, String name, Form form) {
        FORMS.put(id, form);
        FORMS.put(name, form);
    }

    static Form find(String key) {
        return FORMS.get(key);
    }

    double price(Prices prices, String source) {
        double npc = prices.npcSell(raw).orElse(0);
        if (source.equals("npc") || source.equals("auto") && prices.valuation() == Valuation.NPC) return npc;
        boolean order = source.equals("sell_order");
        double compact = (order ? prices.bazaarBuy(enchanted) : prices.bazaarSell(enchanted)).orElse(0) / ratio;
        double loose = order ? (compact > 0 ? 0 : prices.bazaarBuy(raw).orElse(0)) : prices.bazaarSell(raw).orElse(0);
        return Math.max(npc, Math.max(loose, compact));
    }
}
