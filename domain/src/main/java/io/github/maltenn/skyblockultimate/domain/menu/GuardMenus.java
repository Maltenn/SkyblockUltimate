package io.github.maltenn.skyblockultimate.domain.menu;

import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import java.util.Optional;

/** Match live container slots only. An item in the player's inventory cannot identify a shop. */
public final class GuardMenus {
    static final String SOURCE = "Item protection, pending menu capture";
    static final TextPattern SALVAGE = TextPattern.of("menu.salvage", "Salvage Items?", "Salvage Items");
    static final TextPattern TRADE = TextPattern.of("menu.player_trade",
            "(?:You\\s{2,}|Trad(?:e|ing) with ).+", "You       Player", "Trading with Player");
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
        for (TextPattern pattern : List.of(SHOP, ALL, SALVAGE_BUTTON, EXCLUDED, OFFER)) {
            catalog.add(pattern, Confidence.UNVERIFIED, SOURCE);
        }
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
        if (icons.stream().anyMatch(icon -> matches(catalog, SHOP, icon.name())
                || icon.lore().stream().anyMatch(line -> matches(catalog, SHOP, line)))) {
            return Optional.of(Action.SELL);
        }
        return Optional.empty();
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
