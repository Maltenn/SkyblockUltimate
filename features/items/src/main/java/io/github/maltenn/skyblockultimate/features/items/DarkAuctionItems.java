package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;

final class DarkAuctionItems {
    private DarkAuctionItems() {}

    static String key(String item, Prices prices) {
        if (item.endsWith(" Book")) {
            int end = item.length() - 5;
            int space = item.lastIndexOf(' ', end - 1);
            if (space > 0) {
                String level = item.substring(space + 1, end);
                for (int i = 1; i <= 12; i++) {
                    if (Format.roman(i).equals(level)) level = Integer.toString(i);
                }
                if (!level.isEmpty() && level.length() < 4 && level.chars().allMatch(Character::isDigit)) {
                    return ProductNames.book(item.substring(0, space), Integer.parseInt(level));
                }
            }
        }
        if (item.endsWith(" Pet")) return null;
        return prices.idForName(item).orElse(null);
    }

    static Long value(String item, String key, Prices prices) {
        if (key == null || prices.valuation() == Valuation.NPC || item.startsWith("Midas'")
                || item.equals("Midas Staff") || key.equals("MIDAS_SWORD") || key.equals("MIDAS_STAFF")
                || key.equals("PET") || key.startsWith("PET:") || key.startsWith("PET_") || key.contains(";")) return null;
        double coins = prices.bazaarSell(key).orElse(0);
        if (!(coins > 0)) coins = prices.averageBin(key, 1).orElse(0);
        if (!(coins > 0)) coins = prices.lowestBin(key).orElse(0);
        return Double.isFinite(coins) && Math.round(coins) > 0 ? Math.round(coins) : null;
    }
}
