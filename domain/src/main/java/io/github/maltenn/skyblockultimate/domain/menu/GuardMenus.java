package io.github.maltenn.skyblockultimate.domain.menu;

import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Match live container slots only. An item in the player's inventory cannot identify a shop. */
public final class GuardMenus {
    static final TextPattern SALVAGE = TextPattern.of("menu.salvage", "Salvage Items?", "Salvage Items");
    static final TextPattern TRADE = TextPattern.of("menu.player_trade",
            "(?:You\\s{2,}|Trad(?:e|ing) with ).+", "You       Player", "Trading with Player");
    static final TextPattern CRAFT_ITEM = TextPattern.of("menu.craft_item", "Craft Item", "Craft Item");
    static final TextPattern QUICK_CRAFTING = TextPattern.of("menu.quick_crafting", "Quick Crafting", "Quick Crafting");
    private static final Set<Integer> CRAFT_ITEM_SLOTS = Set.of(16, 25, 34);
    private static final TextPattern CRAFT_EMPTY = TextPattern.of("menu.quick_craft_empty",
            "Quick Crafting Slot", "Quick Crafting Slot");
    private static final TextPattern SHOP = TextPattern.of("menu.npc_shop",
            "(?i)(?:Sell Items?|Sell (?:All(?: Items)?|Inventory)|.*\\bbuy ?back\\b.*)",
            "Sell Item", "Sell Inventory", "Click to buyback!");
    private static final TextPattern ALL = TextPattern.of("menu.sell_all",
            "(?i)Sell (?:Inventory|All(?: Items)?)", "Sell Inventory", "Sell All");
    private static final TextPattern SALVAGE_BUTTON = TextPattern.of("menu.salvage_button",
            "(?i)(?:Confirm )?Salvage(?: (?:All |\\d+ )?Items?)?!?", "Salvage Items", "Salvage Item!");
    private static final TextPattern EXCLUDED = TextPattern.of("menu.protection_excluded",
            "(?i).*\\b(?:Rift|Visitors?)\\b.*", "Rift Shop", "Garden Visitor");
    private static final TextPattern OFFER = TextPattern.of("menu.visitor_offer_button",
            "(?i)(?:Accept|Refuse|Decline) Offer",
            "Accept Offer", "Refuse Offer");

    public record Icon(String name, List<String> lore) {
    }

    private GuardMenus() {
    }

    static void registerButtons(PatternCatalog catalog) {
        catalog.add(SHOP, Confidence.OBSERVED, "Skyblocker ItemProtection.java");
        catalog.add(ALL, Confidence.OBSERVED, "Skyblocker ItemProtection.java");
        catalog.add(OFFER, Confidence.OBSERVED, "SkyHanni VisitorRewardWarning.kt");
        catalog.add(CRAFT_EMPTY, Confidence.OBSERVED, "SkyHanni QuickCraftFeatures.kt");
        catalog.add(ItemReader.CRAFT_CLICK, Confidence.OBSERVED, "SkyHanni QuickCraftFeatures.kt");
        catalog.add(SALVAGE_BUTTON, Confidence.UNVERIFIED, "no reference");
        catalog.add(EXCLUDED, Confidence.UNVERIFIED, "no reference");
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

    public static boolean quickCraft(PatternCatalog catalog, String title, int slot, Icon icon) {
        boolean suggestion = matches(catalog, QUICK_CRAFTING, title)
                || CRAFT_ITEM_SLOTS.contains(slot) && matches(catalog, CRAFT_ITEM, title);
        return suggestion && !matches(catalog, CRAFT_EMPTY, icon.name())
                && icon.lore().stream().anyMatch(line -> matches(catalog, ItemReader.CRAFT_CLICK, line));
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
