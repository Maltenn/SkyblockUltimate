package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.Optional;

final class MenuFocusRules {
    private MenuFocusRules() {}

    interface PriceFacts {
        boolean loaded();
        boolean product(String id);
        /** The Bazaar product a stack sells as: books trade per enchantment and level, not by item id. */
        default String key(SkyblockItem item) { return item.id(); }
    }

    enum Reason {
        AUCTION_BOUND("Soulbound: can't be auctioned"),
        TRADE_BOUND("Soulbound: can't be traded"),
        AUCTION_PRODUCT("Bazaar items can't be auctioned"),
        AUCTION_SACK("Sacks can't be auctioned"),
        TRADE_SACK("Sacks can't be traded"),
        NON_PRODUCT("Not sold at the Bazaar"),
        NON_ACCESSORY("Not an accessory"),
        NON_SACK("Not a sack"),
        MENU("The SkyBlock Menu stays put");

        final String text;

        Reason(String text) {
            this.text = text;
        }
    }

    enum Group { AUCTION, BAZAAR, TRADE, ACCESSORY_BAG, SACK_OF_SACKS, OTHER }

    static Group group(String menuType, String title) {
        return switch (menuType) {
            case "auction_house", "create_bin_auction", "create_auction" -> Group.AUCTION;
            case "bazaar_category", "bazaar_item" -> Group.BAZAAR;
            case "player_trade" -> Group.TRADE;
            case "accessory_bag" -> Group.ACCESSORY_BAG;
            case "sack" -> MenuFocusPatterns.SACK_OF_SACKS.compiled().matcher(title).matches()
                    ? Group.SACK_OF_SACKS : Group.OTHER;
            default -> Group.OTHER;
        };
    }

    static Optional<Reason> reason(SkyblockItem item, String menuType, String title, PriceFacts prices) {
        return reason(item, group(menuType, title), prices);
    }

    static Optional<Reason> reason(SkyblockItem item, Group group, PriceFacts prices) {
        String id = item.id();
        if (id.isBlank() || group == Group.OTHER) return Optional.empty();
        if (id.equals("SKYBLOCK_MENU")) return Optional.of(Reason.MENU);
        boolean sack = id.endsWith("_SACK");
        switch (group) {
            case AUCTION, TRADE -> {
                boolean auction = group == Group.AUCTION;
                for (String line : item.lore()) {
                    if (ItemPatterns.SOULBOUND.compiled().matcher(line).matches()) {
                        return Optional.of(auction ? Reason.AUCTION_BOUND : Reason.TRADE_BOUND);
                    }
                }
                if (sack) return Optional.of(auction ? Reason.AUCTION_SACK : Reason.TRADE_SACK);
                if (auction && prices.loaded() && prices.product(id)) return Optional.of(Reason.AUCTION_PRODUCT);
            }
            case BAZAAR -> {
                // A shard's item id does not say which product it is, so it stays unknown.
                if (prices.loaded() && !id.equals("ATTRIBUTE_SHARD") && !prices.product(prices.key(item))) return Optional.of(Reason.NON_PRODUCT);
            }
            case ACCESSORY_BAG -> {
                String type = item.type();
                if (!type.isBlank() && !type.endsWith("ACCESSORY") && !type.endsWith("HATCESSORY")) {
                    return Optional.of(Reason.NON_ACCESSORY);
                }
            }
            case SACK_OF_SACKS -> {
                if (!sack) return Optional.of(Reason.NON_SACK);
            }
            case OTHER -> { }
        }
        return Optional.empty();
    }
}
