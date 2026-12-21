package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.item.EssencePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.math.BigDecimal;
import java.util.*;

final class KeyShop {
    private KeyShop() {}

    record Reading(KeyFaction faction, Map<KeyTier, Offer> offers) {}
    record Offer(long coins, long material, long stars, boolean materialsRead) {
        boolean readable() { return coins > 0; }
    }
    private static final Offer UNREADABLE = new Offer(0, 0, 0, false);

    static Optional<Reading> read(Menu menu) {
        var title = KuudraKeyPatterns.SHOP.compiled().matcher(menu.title());
        if (!title.matches()) return Optional.empty();
        var faction = KeyFaction.fromName(title.group("faction"));
        var offers = new EnumMap<KeyTier, Offer>(KeyTier.class);
        for (var item : menu.items()) {
            var tier = KeyTier.byId(item.skyblockId().orElse(""));
            if (tier != null) offers.put(tier, parse(item.lore(), faction));
        }
        return offers.isEmpty() ? Optional.empty() : Optional.of(new Reading(faction, Map.copyOf(offers)));
    }

    private static Offer parse(List<String> lore, KeyFaction faction) {
        int start = 0;
        for (int i = 0; i < lore.size(); i++) {
            if (EssencePatterns.LABEL.compiled().matcher(lore.get(i).strip()).matches()) {
                start = i + 1;
                break;
            }
        }
        long coins = 0, material = 0, stars = 0;
        try {
            for (String raw : lore.subList(start, lore.size())) {
                String line = raw.strip();
                if (start > 0 && line.isEmpty()) break;
                var price = KuudraKeyPatterns.COINS.compiled().matcher(line);
                if (price.matches()) {
                    if (coins != 0) return UNREADABLE;
                    coins = new BigDecimal(price.group("coins").replace(",", ""))
                            .setScale(0, java.math.RoundingMode.CEILING).longValueExact();
                    if (start == 0) break;
                } else if (start > 0) {
                    var item = KuudraKeyPatterns.ITEM.compiled().matcher(line);
                    if (!item.matches()) return UNREADABLE;
                    String amount = item.group("amount");
                    long count = amount == null ? 1 : Long.parseLong(amount.replace(",", ""));
                    if (count <= 0) return UNREADABLE;
                    String name = item.group("name");
                    if (faction.material.equalsIgnoreCase(name) && material == 0) material = count;
                    else if (KeyTier.STAR_NAME.equalsIgnoreCase(name) && stars == 0) stars = count;
                    else return UNREADABLE;
                }
            }
        } catch (ArithmeticException | NumberFormatException ignored) {
            return UNREADABLE;
        }
        return new Offer(coins, material, stars, material > 0 && stars > 0);
    }
}
