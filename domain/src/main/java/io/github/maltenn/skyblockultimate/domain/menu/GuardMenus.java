package io.github.maltenn.skyblockultimate.domain.menu;

import static io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns.CRAFT_CLICK;
import static io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns.CRAFT_EMPTY;
import static io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns.CRAFT_ITEM_SLOTS;
import static io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns.OFFER;
import static io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns.SHOP;

import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Match live container slots only. An item in the player's inventory cannot identify a shop. */
public final class GuardMenus {
    /** Source: SkyHanni HideNotClickableItemsFeature.kt, Skyblocker SalvageHelper.java; OBSERVED */
    static final TextPattern SALVAGE = TextPattern.of("menu.salvage", "Salvage Items?", "Salvage Items", "Salvage Item");
    /**
     * The trade menu title is both names padded with spaces ("You       Player"). Source: SkyHanni TradeValue.kt
     * (and HideNotClickableItemsFeature.kt); OBSERVED. The "Trading with" form has no reference.
     */
    static final TextPattern TRADE = TextPattern.of("menu.player_trade",
            "(?:You\\s{2,}|Trad(?:e|ing) with ).+", "You       Player", "You     1", "Trading with Player");
    /** Source: SkyHanni QuickCraftFeatures.kt, CraftableItemList.kt; OBSERVED */
    static final TextPattern CRAFT_ITEM = TextPattern.of("menu.craft_item", "Craft Item", "Craft Item");
    /** Source: SkyHanni QuickCraftFeatures.kt; OBSERVED */
    static final TextPattern QUICK_CRAFTING = TextPattern.of("menu.quick_crafting", "Quick Crafting", "Quick Crafting");
    /** Source: Skyblocker ItemProtection.java ("Sell Inventory"; "Sell All" has no reference); OBSERVED */
    private static final TextPattern ALL = TextPattern.of("menu.sell_all",
            "(?i)Sell (?:Inventory|All(?: Items)?)", "Sell Inventory", "Sell All");
    /** The salvage button, and what it is called while SkyBlock asks to confirm. Source: live recording 2026-12-29; OBSERVED */
    private static final TextPattern SALVAGE_BUTTON = TextPattern.of("menu.salvage_button",
            "(?i)(?:Confirm )?Salvage(?: (?:All |\\d+ )?Items?)?!?", "Salvage Items", "Confirm Salvage");
    /** Our own exclusion of Rift and visitor menus by title word. Source: no reference; UNVERIFIED */
    private static final TextPattern EXCLUDED = TextPattern.of("menu.protection_excluded",
            "(?i).*\\b(?:Rift|Visitors?)\\b.*", "Rift Shop", "Garden Visitor");
    public record Icon(String name, List<String> lore) {
    }

    private GuardMenus() {
    }

    static void registerButtons(PatternCatalog catalog) {
        catalog.observed("SkyHanni GuardianReminder.kt",
                io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns.EXPERIMENT_TABLE);
        catalog.observed("Skyblocker ItemProtection.java / SkyHanni ShiftClickNpcSell.kt", SHOP);
        catalog.observed("Skyblocker ItemProtection.java", ALL);
        catalog.observed("SkyHanni VisitorRewardWarning.kt, VisitorListener.kt", OFFER);
        catalog.observed("SkyHanni QuickCraftFeatures.kt", CRAFT_CLICK, CRAFT_EMPTY);
        catalog.observed("SkyHanni UtilsPatterns.kt", ItemReader.RARITY_LINE);
        catalog.observed("SkyHanni PetStoragePatterns.kt", ItemReader.PET_LEVEL);
        catalog.observed("live recording 2026-12-29", SALVAGE_BUTTON);
        catalog.unverified(EXCLUDED);
    }

    public static Optional<Action> classify(PatternCatalog catalog, String island, String title, List<Icon> icons) {
        if (island.equals("the_rift") || island.equals("rift") || matches(catalog, EXCLUDED, title)
                || icons.stream().anyMatch(icon -> matches(catalog, OFFER, icon.name()))) {
            return Optional.empty();
        }
        if (matches(catalog, SALVAGE, title)) {
            return Optional.of(Action.SALVAGE);
        }
        if (matches(catalog, TRADE, title)) {
            return Optional.of(Action.TRADE);
        }
        if (matches(catalog, CRAFT_ITEM, title) || matches(catalog, QUICK_CRAFTING, title)) {
            return Optional.of(Action.CRAFT);
        }
        if (icons.stream().anyMatch(icon -> matches(catalog, SHOP, icon.name())
                || icon.lore().stream().anyMatch(line -> matches(catalog, SHOP, line)))) {
            return Optional.of(Action.SELL);
        }
        return Optional.empty();
    }

    /**
     * What a click on one of the player's own items does in a menu, the most costly first. In a shop, a salvage
     * menu and a trade a plain click hands the item over just as a shift-click does (the shop's own button says
     * "Click items in your inventory to sell them"; Skyblocker's AbstractContainerScreenMixin stops both).
     *
     * @param kind what {@link #classify} found
     * @param takes whether the click takes the item: a shift-click, or a click with nothing on the cursor
     */
    public static List<Action> ownItemClick(Optional<Action> kind, boolean takes) {
        return takes && kind.isPresent() && kind.get() != Action.CRAFT
                ? List.of(kind.get(), Action.MOVE) : List.of(Action.MOVE);
    }

    public static boolean quickCraft(PatternCatalog catalog, String title, int slot, Icon icon) {
        boolean suggestion = matches(catalog, QUICK_CRAFTING, title)
                || CRAFT_ITEM_SLOTS.contains(slot) && matches(catalog, CRAFT_ITEM, title);
        return suggestion && !matches(catalog, CRAFT_EMPTY, icon.name())
                && icon.lore().stream().anyMatch(line -> matches(catalog, CRAFT_CLICK, line));
    }

    public static SkyblockItem iconItem(Icon icon, int count) {
        return ItemReader.read(Map.of("id", ItemGuard.MENU_ICON_ID), icon.name(), icon.lore(), count).orElseThrow();
    }

    public static boolean bulk(PatternCatalog catalog, Action action, String name) {
        return switch (action) {
            case SELL -> matches(catalog, ALL, name);
            case SALVAGE -> matches(catalog, SALVAGE_BUTTON, name);
            default -> false;
        };
    }

    private static boolean matches(PatternCatalog catalog, TextPattern pattern, String text) {
        return catalog.compiled(pattern).matcher(text.strip()).matches();
    }
}
