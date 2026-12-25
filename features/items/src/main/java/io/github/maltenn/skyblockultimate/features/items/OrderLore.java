package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.OrderPatterns.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;

final class OrderLore {
    private OrderLore() {}

    enum Expiry { NONE, SOON, EXPIRED }

    record OrderLine(boolean buy, String product, Optional<String> skyblockId, long amount, long filled,
            boolean full, long claimItems, long claimCoins, double unitPrice, Optional<String> owner,
            Expiry expiry, long countdownMillis) {}

    static Optional<OrderLine> read(MenuItem item) {
        return read(item.name(), item.skyblockId(), item.lore());
    }

    static Optional<OrderLine> read(SkyblockItem item) {
        // Asked for every stack in every menu.
        if (!named(item.name().strip())) return Optional.empty();
        return read(item.name(), Optional.of(item.id()).filter(id -> !id.isBlank()), item.lore());
    }

    /** False only where the built-in wording cannot match; a remote correction may start differently. */
    private static boolean named(String title) {
        return title.startsWith("BUY ") || title.startsWith("SELL ") || !NAME.compiled().pattern().equals(NAME.regex());
    }

    /** Every book and every shard has the same id, which is no product: those orders go by their name. */
    static boolean exact(String id) {
        return !id.isBlank() && !id.equals("ENCHANTED_BOOK") && !id.equals("ATTRIBUTE_SHARD");
    }

    private static Optional<OrderLine> read(String title, Optional<String> id, List<String> lore) {
        var name = NAME.compiled().matcher(title.strip());
        if (!name.matches()) return Optional.empty();
        long amount = 0, total = 0, filled = 0, items = 0, coins = 0, countdown = 0;
        double price = 0;
        boolean full = false;
        Expiry expiry = Expiry.NONE;
        String owner = null;
        for (String raw : lore) {
            var line = AMOUNT.compiled().matcher(raw.strip());
            if (line.matches()) {
                amount = Math.round(number(line.group("amount")));
            } else if (line.usePattern(FILLED.compiled()).matches()) {
                filled = Math.round(number(line.group("filled")));
                total = Math.round(number(line.group("total")));
                full = line.group("full") != null;
            } else if (line.usePattern(PRICE.compiled()).matches()) {
                price = number(line.group("price"));
            } else if (line.usePattern(CLAIM.compiled()).matches()) {
                long count = Math.round(number(line.group("claim")));
                if (line.group("unit").strip().regionMatches(true, 0, "coin", 0, 4)) coins = count;
                else items = count;
            } else if (line.usePattern(OWNER.compiled()).matches()) {
                owner = line.group("owner");
            } else if (line.usePattern(EXPIRY.compiled()).matches()) {
                expiry = line.group("expired") == null ? Expiry.SOON : Expiry.EXPIRED;
                countdown = Math.round(1000 * (number(line.group("days")) * 86400
                        + number(line.group("hours")) * 3600 + number(line.group("minutes")) * 60
                        + number(line.group("seconds"))));
            }
        }
        if (amount == 0) amount = total;
        if (amount == 0 || price == 0) return Optional.empty();
        return Optional.of(new OrderLine(name.group("side").equals("BUY"), name.group("product"), id.filter(OrderLore::exact),
                amount, full ? amount : Math.min(amount, filled), full, items, coins, price,
                Optional.ofNullable(owner), expiry, countdown));
    }
}
