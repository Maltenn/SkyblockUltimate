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
    /** What a click costs in experience levels. Source: SkyHanni XPInInventories.kt (misc.xp-in-inventory.exp-levels.new),
     * Skyblocker ItemUtilsTest.java, 2026-12-14-menus.jsonl.gz ("Apply Cost: 25 Exp Levels"); OBSERVED.
     * Group apply marks a book's own cost. */
    public static final TextPattern EXP_LEVELS = TextPattern.of("lore.items.exp_levels",
            "(?:(?<apply>Apply Cost: )|Starting cost: )?(?<levels>[0-9][0-9,]*) (?:Exp|XP) Levels",
            "0 Exp Levels", "10 XP Levels", "Starting cost: 350 XP Levels", "Apply Cost: 140 Exp Levels",
            "Apply Cost: 25 Exp Levels", "Apply Cost: 200 Exp Levels");

    /** Source: SkyHanni ExperimentationTableApi.kt; OBSERVED */
    public static final TextPattern EXPERIMENT_TABLE = TextPattern.of("menu.experiment.table",
            "Experimentation Table", "Experimentation Table");

    /** Source: Skyblocker PetCache.java, SkyHanni PetStorageApi.kt, live recording 2026-12-17; OBSERVED */
    public static final TextPattern PET_ACTIVE = TextPattern.of("menu.pet.active",
            "Click to despawn!?", "Click to despawn!", "Click to despawn");

    /** Source: Skyblocker DateCalculatorTooltip.java, SkyHanni CalendarApi.kt, live recording 2026-12-14; VERIFIED */
    public static final TextPattern CALENDAR_MONTH = TextPattern.of("menu.calendar_month",
            "(?<month>(?:Early |Late )?(?:Spring|Summer|Autumn|Winter)), Year (?<year>[1-9]\\d{0,5})",
            "Early Spring, Year 473", "Summer, Year 498", "Late Summer, Year 498", "Early Autumn, Year 498",
            "Autumn, Year 498", "Late Autumn, Year 498", "Early Winter, Year 498", "Winter, Year 498", "Late Winter, Year 498");
    /** Source: live recording 2026-12-14, SkyHanni CalendarApi.kt; OBSERVED */
    public static final TextPattern CALENDAR_DAY = TextPattern.of("menu.calendar.day",
            "Day (?<day>[1-9]|[12]\\d|3[01])", "Day 1", "Day 2", "Day 3", "Day 31");
    /** Source: Skyblocker DateCalculatorTooltip.java, SkyHanni CalendarApi.kt, live recording 2026-12-14; OBSERVED */
    public static final TextPattern CALENDAR_TIMER = TextPattern.of("menu.calendar.timer",
            "(?:(?<kind>Starts|Ends) in: |.+ \\()(?=\\d)(?:(?<days>\\d{1,6})d ?)?(?:(?<hours>\\d{1,6})h ?)?"
                    + "(?:(?<minutes>\\d{1,6})m ?)?(?:(?<seconds>\\d{1,6})s)?(?<close>\\))?",
            "Starts in: 44h", "Ends in: 23h", "Starts in: 1h 58m 40s", "Starts in: 58m 40s", "Starts in: 40s",
            "Starts in: 1d 2h 58m 40s", "All day: Traveling Zoo (40h)", "All day: Bonus Fishing Festival (30h)",
            "12:00 am-11:59 pm: Jacob's Farming Contest (41h)", "12:00 am-12:41 am: 61,711th Dark Auction (30h)");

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
        // One matcher for the whole page: this reads every lore line of every unknown menu.
        var offer = OFFER.compiled().matcher("");
        var sells = SHOP.compiled().matcher("");
        for (MenuItem item : menu.items()) {
            if (offer.reset(item.name().strip()).matches()) return false;
            if (shop) continue;
            shop = sells.reset(item.name().strip()).matches();
            for (int i = 0; !shop && i < item.lore().size(); i++) {
                shop = sells.reset(item.lore().get(i).strip()).matches();
            }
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
