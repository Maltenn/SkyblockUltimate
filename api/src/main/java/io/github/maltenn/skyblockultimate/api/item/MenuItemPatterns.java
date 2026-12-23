package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Menu text read by both the item guard and features, registered by the domain session. */
@Experimental
public final class MenuItemPatterns {
    public static final TextPattern EXPERIMENT_TABLE = TextPattern.of("menu.experiment.table",
            "Experimentation Table", "Experimentation Table");

    private MenuItemPatterns() {}

    /** Suggestion slots beside the grid of the {@code craft_item} menu. Source: SkyHanni QuickCraftFeatures.kt. */
    public static final Set<Integer> CRAFT_ITEM_SLOTS = Set.of(16, 25, 34);

    /**
     * A quick-craft prompt can follow the rarity line on both real and id-less menu stacks.
     * Source: SkyHanni QuickCraftFeatures.kt; OBSERVED
     */
    public static final TextPattern CRAFT_CLICK = TextPattern.of("menu.quick_craft_click",
            "(?i)(?:(?:Ctrl|Cmd) ?\\+ ?)?Click to craft!?", "Click to craft!");
    /** Item name of an empty suggestion slot. Source: SkyHanni QuickCraftFeatures.kt; OBSERVED */
    public static final TextPattern CRAFT_EMPTY = TextPattern.of("menu.quick_craft_empty",
            "Quick Crafting Slot", "Quick Crafting Slot");
    /**
     * An NPC shop: the sell slot's name, or a lore line of the sell slot ("Click to buyback!" once something was
     * sold, "...them to this Shop!" before). Source: Skyblocker ItemProtection.java, SkyHanni ShiftClickNpcSell.kt; OBSERVED
     */
    public static final TextPattern SHOP = TextPattern.of("menu.npc_shop",
            "(?i)(?:Sell Items?|Sell (?:All(?: Items)?|Inventory)|.*\\bbuy ?back\\b.*|.*\\bthem to this Shop!)",
            "Sell Item", "Sell Inventory", "Click to buyback!", "them to this Shop!");
    /** Garden visitor buttons. Source: SkyHanni VisitorRewardWarning.kt, VisitorListener.kt; OBSERVED ("Decline" has no reference) */
    public static final TextPattern OFFER = TextPattern.of("menu.visitor_offer_button",
            "(?i)(?:Accept|Refuse|Decline) Offer",
            "Accept Offer", "Refuse Offer");

    /**
     * The rarity line: an optional obfuscated character on each side when recombobulated
     * ({@code a LEGENDARY DUNGEON SWORD a}), the rarity, then the item type.
     * Source: SkyHanni UtilsPatterns.kt; OBSERVED
     */
    public static final TextPattern RARITY_LINE = TextPattern.of("item.rarity_line",
            "^(?:Rarity: )?(?:\\S )?(?:SHINY )?(?<rarity>VERY SPECIAL|COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL|ULTIMATE|ADMIN)"
                    + "(?: (?<type>[A-Z][A-Z ]*?))?(?: \\S)?(?: \\(ID \\w\\d+\\))?$",
            "a SHINY MYTHIC DUNGEON CHESTPLATE a", "Rarity: RARE", "COMMON COMBAT SHARD (ID C9)", "a MYTHIC DRILL a",
            "RARE COSMETIC", "SPECIAL HATCESSORY", "EPIC FARMING TOOL");
    /** The rarity in a menu icon's lore, for icons without a SkyBlock id. */
    public static Optional<Rarity> rarity(List<String> lore) {
        for (int i = lore.size() - 1; i >= 0; i--) {
            var line = RARITY_LINE.compiled().matcher(lore.get(i).strip());
            if (line.matches()) return Rarity.parse(line.group("rarity"));
        }
        return Optional.empty();
    }

    /** Whether this slot of a crafting menu holds a result one click would craft. */
    public static boolean suggestion(Menu menu, MenuItem item) {
        boolean slot = menu.type().equals("quick_crafting")
                || menu.type().equals("craft_item") && CRAFT_ITEM_SLOTS.contains(item.slot());
        return slot && !matches(CRAFT_EMPTY, item.name()) && any(CRAFT_CLICK, item.lore());
    }

    /** Whether the menu buys items from the player: an NPC shop with a sell slot, and not a Garden visitor. */
    public static boolean shop(Menu menu) {
        boolean shop = false;
        for (MenuItem item : menu.items()) {
            if (matches(OFFER, item.name())) return false;
            shop |= matches(SHOP, item.name()) || any(SHOP, item.lore());
        }
        return shop;
    }

    private static boolean any(TextPattern pattern, List<String> lines) {
        for (String line : lines) {
            if (matches(pattern, line)) return true;
        }
        return false;
    }

    private static boolean matches(TextPattern pattern, String text) {
        return pattern.compiled().matcher(text.strip()).matches();
    }
}
