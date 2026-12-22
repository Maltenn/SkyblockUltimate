package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.item.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Matcher;
import static io.github.maltenn.skyblockultimate.features.foraging.CouponPatterns.*;

record CouponRead(String shop, List<Trade> trades, int unread) {
    record Material(String name, long amount) {}
    record Trade(SkyblockItem item, long coupons, double coins, List<Material> materials,
                 boolean available, boolean bound) {}

    String id() { return shop.toUpperCase(Locale.ROOT) + "_COUPON"; }

    static Optional<CouponRead> read(MenuContents contents) {
        var title = SHOP.compiled().matcher(contents.menu().map(m -> m.title()).orElse(""));
        if (!title.matches()) return Optional.empty();
        String shop = title.group("shop");
        var trades = new ArrayList<Trade>();
        int unread = 0;
        for (var item : contents.items()) {
            try {
                trade(shop, item).ifPresent(trades::add);
            } catch (NumberFormatException badCost) {
                unread++;
            }
        }
        return Optional.of(new CouponRead(shop.toLowerCase(Locale.ROOT), List.copyOf(trades), unread));
    }

    private static long amount(Matcher m) {
        String before = m.group("before"), after = m.group("after");
        if (before != null && after != null) throw new NumberFormatException();
        String text = before == null ? after : before;
        long n = text == null ? 1 : Long.parseLong(text.replace(",", ""));
        if (n == 0) throw new NumberFormatException();
        return n;
    }

    private static Optional<Trade> trade(String shop, SkyblockItem item) {
        var lore = item.lore();
        int header = lore.size() - 1;
        while (header >= 0 && !EssencePatterns.LABEL.compiled().matcher(lore.get(header).strip()).matches()) header--;
        if (header < 0) return Optional.empty();
        long coupons = 0;
        var coins = BigDecimal.ZERO;
        var extras = new ArrayList<Material>();
        boolean available = false;
        boolean ended = false;
        for (int i = header + 1; i < lore.size(); i++) {
            String line = lore.get(i).strip();
            var click = CLICK.compiled().matcher(line);
            if (click.matches()) {
                available = click.group("blocked") == null;
                break;
            }
            if (line.isEmpty()) ended = true;
            if (ended) continue;
            var coupon = COST.compiled().matcher(line);
            var money = COINS.compiled().matcher(line);
            var extra = MATERIAL.compiled().matcher(line);
            if (coupon.matches()) {
                if (!shop.equals(coupon.group("shop")) || coupons != 0) throw new NumberFormatException();
                coupons = amount(coupon);
            } else if (money.matches()) {
                coins = coins.add(new BigDecimal(money.group("amount").replace(",", "")));
                if (coins.compareTo(BigDecimal.valueOf(Long.MAX_VALUE)) > 0) throw new NumberFormatException();
            } else if (extra.matches()) {
                extras.add(new Material(extra.group("name"), amount(extra)));
            } else {
                throw new NumberFormatException();
            }
        }
        if (coupons == 0) return Optional.empty();
        boolean bound = lore.stream().anyMatch(line -> BOUND.compiled().matcher(line.strip()).matches());
        return Optional.of(new Trade(item, coupons, coins.doubleValue(), List.copyOf(extras), available, bound));
    }
}
