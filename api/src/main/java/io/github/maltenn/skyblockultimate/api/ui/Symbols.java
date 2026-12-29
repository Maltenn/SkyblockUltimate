package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.annotation.Internal;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The picture each currency has in the game, by the word Hypixel writes beside its number. One table for the scoreboard,
 * the player list and every card, so that no currency stands as a bare word next to one with a picture. From the live
 * menus where we have seen them there, else from the community wiki's currency list.
 */
@Experimental
public final class Symbols {
    private static final Map<String, String> ICONS = Map.ofEntries(
            Map.entry("purse", Ui.COIN), Map.entry("piggy", Ui.COIN), Map.entry("coins", Ui.COIN),
            Map.entry("bank", "PERSONAL_BANK_ITEM|minecraft:gold_block"),
            Map.entry("bits", Element.ItemIcon.GLINT + "minecraft:diamond"),
            Map.entry("gems", "minecraft:emerald"),
            Map.entry("brass", "minecraft:brick"), Map.entry("copper", "minecraft:brick"),
            Map.entry("sowdust", Ui.SOWDUST),
            Map.entry("motes", "minecraft:pink_dye"),
            Map.entry("north stars", "minecraft:nether_star"),
            Map.entry("pelts", "minecraft:rabbit_hide"),
            Map.entry("pests", "SKYBLOCK_PEST"),
            Map.entry("bingo points", "minecraft:orange_dye"),
            Map.entry("chocolate", "minecraft:cocoa_beans"),
            Map.entry("carnival tokens", "minecraft:sunflower"), Map.entry("carnival tickets", "CARNIVAL_TICKET|minecraft:name_tag"),
            Map.entry("jacob's tickets", "JACOBS_TICKET|minecraft:paper"),
            Map.entry("gold medals", "minecraft:gold_ingot"), Map.entry("silver medals", "minecraft:iron_ingot"),
            Map.entry("bronze medals", "minecraft:brick"),
            Map.entry("whispers", "minecraft:cyan_dye"), Map.entry("forest whispers", "minecraft:cyan_dye"), Map.entry("desert whispers", "minecraft:orange_dye"),
            Map.entry("mithril powder", "minecraft:lime_dye"), Map.entry("mithril", "minecraft:lime_dye"),
            Map.entry("gemstone powder", "minecraft:magenta_dye"), Map.entry("gemstone", "minecraft:magenta_dye"),
            Map.entry("glacite powder", "minecraft:light_blue_dye"), Map.entry("glacite", "minecraft:light_blue_dye"),
            Map.entry("fossil dust", "SKYBLOCK_FOSSIL_DUST"),
            Map.entry("soulflow", "SOULFLOW"),
            Map.entry("kernels", "minecraft:wheat"));

    private static volatile boolean only;

    private Symbols() {}

    /** The icon id for {@link Element.ItemIcon}, or empty for a word without a symbol of its own. */
    public static Optional<String> of(String word) {
        return Optional.ofNullable(ICONS.get(key(word)));
    }

    /** Whether {@code word} is left out because its symbol says it: the player asked for symbols alone. */
    public static boolean wordless(String word) {
        return only && ICONS.containsKey(key(word));
    }

    /** The bare word: Hypixel writes some currencies with their sign in front. */
    private static String key(String word) {
        int start = 0;
        while (start < word.length() && !Character.isAlphabetic(word.charAt(start))) {
            start++;
        }
        return word.substring(start).strip().toLowerCase(Locale.ROOT);
    }

    /** Follows the setting "Symbols without words". */
    @Internal
    public static void only(boolean symbols) {
        only = symbols;
    }

    /** Every word and its icon, for the tests. */
    public static Map<String, String> all() {
        return ICONS;
    }
}
