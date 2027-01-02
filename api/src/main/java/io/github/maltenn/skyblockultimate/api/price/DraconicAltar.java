package io.github.maltenn.skyblockultimate.api.price;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.Map;
import java.util.Set;

/** Guaranteed Dragon Essence only. Personal averages and bonus drops belong to the sacrifice tracker. */
@Experimental
public final class DraconicAltar {
    private DraconicAltar() {}

    /** Published while the detailed sacrifice tooltip is active on this island. */
    public static final ValueKey<Boolean> TOOLTIP = ValueKey.of("combat.altar_tooltip", Boolean.class);

    // Amounts: Hypixel SkyBlock Wiki, Draconic Altar (docs/game/guides/dragons-and-the-end.md).
    // UNVERIFIED, no reference mod holds them. Live lines seen by SkyHanni agree for Ender pieces (3) and dragon helmets (25).
    private static final Map<String, Integer> PIECES = Map.of("HELMET", 25, "CHESTPLATE", 40, "LEGGINGS", 35, "BOOTS", 20);
    private static final Set<String> KINDS = Set.of("OLD", "WISE", "YOUNG", "STRONG", "UNSTABLE", "PROTECTOR",
            "SUPERIOR", "HOLY");
    private static final Set<String> ENDER = Set.of("END_HELMET", "END_CHESTPLATE", "END_LEGGINGS", "END_BOOTS",
            "ENDER_NECKLACE", "ENDER_CLOAK", "ENDER_BELT", "ENDER_GAUNTLET");
    private static final Set<String> OTHER_SMALL = Set.of("ENDER_MONOCLE", "END_STONE_BOW", "OBSIDIAN_CHESTPLATE");

    /** Armor and equipment that are co-op soulbound even when freshly dropped (The End guide). */
    public static boolean enderGear(String id) {
        return ENDER.contains(id);
    }

    public static boolean small(String id) {
        return enderGear(id) || OTHER_SMALL.contains(id);
    }

    public static long essence(String id) {
        if (small(id)) return 3;
        if (id.equals("ASPECT_OF_THE_DRAGON")) return 60;
        String kind = kind(id);
        if (kind == null) return 0;
        int amount = PIECES.get(id.substring(id.lastIndexOf('_') + 1));
        return switch (kind) {
            case "SUPERIOR" -> amount * 2;
            case "HOLY" -> amount + 10;
            default -> amount;
        };
    }

    public static String kind(String id) {
        int split = id.indexOf("_DRAGON_");
        if (split < 0 || !KINDS.contains(id.substring(0, split)) || !PIECES.containsKey(id.substring(split + 8)))
            return null;
        return id.substring(0, split);
    }

    /** Proceeds per piece at instant sell after tax, zero without a usable quote. */
    public static double proceeds(String id, Prices prices, SaleFees fees) {
        return proceeds(essence(id), prices, fees);
    }

    /** Also used for the player's own observed yield in the sacrifice preview. */
    public static double proceeds(long amount, Prices prices, SaleFees fees) {
        if (amount <= 0 || prices.valuation() == Valuation.NPC) return 0;
        double coins = fees.afterBazaar(amount * prices.bazaarSell("ESSENCE_DRAGON").orElse(0));
        return Double.isFinite(coins) && coins > 0 ? coins : 0;
    }
}
