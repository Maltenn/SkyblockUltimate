package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.features.items.OrderLore.OrderLine;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

final class CancelMatch {
    private static final TitleMatch OPTIONS_TITLE = new TitleMatch(ReorderPatterns.OPTIONS);
    private List<OrderLine> snapshot = List.of();
    private long missing, readAt;
    private Pending pending;

    private record Pending(List<OrderLine> candidates, long amount, double refund, long at) {}
    // Fills can advance between the two menus. Only stable fields identify an order.
    private record Key(String product, double price, long amount, Optional<String> owner) {
        Key(OrderLine line) {
            this(line.product(), line.unitPrice(), line.amount(), line.owner());
        }
    }

    Optional<CancelledOrder> menu(Menu menu, long now) {
        if (OPTIONS_TITLE.test(menu.title())) {
            missing = CancelRead.read(menu).filter(CancelRead::buy).map(CancelRead::amount).orElse(0L);
            readAt = now;
        }
        if (!OrderPatterns.MENU_TITLE.test(menu.title()) || menu.items().isEmpty())
            return Optional.empty();
        var lines = menu.items().stream().map(CancelMatch::line).flatMap(Optional::stream)
                .limit(OrderBook.LIMIT + 1).toList();
        snapshot = lines.size() > OrderBook.LIMIT ? List.of() : lines;
        var prior = pending;
        pending = null;
        if (prior == null || now - prior.at() > 60_000 || snapshot.isEmpty()) return Optional.empty();

        var counts = new HashMap<Key, Integer>();
        for (var line : snapshot) if (line.buy()) counts.merge(new Key(line), 1, Integer::sum);
        OrderLine gone = null;
        for (var line : prior.candidates()) {
            if (counts.merge(new Key(line), -1, Integer::sum) >= 0) continue;
            if (gone != null) return Optional.empty();
            gone = line;
        }
        return gone == null ? Optional.empty() : Optional.of(recover(gone, prior));
    }

    // OrderLore requires a price. Reuse its amount and fill patterns when the price is absent.
    private static Optional<OrderLine> line(MenuItem item) {
        var normal = OrderLore.read(item);
        if (normal.isPresent()) return normal;
        var name = OrderPatterns.NAME.compiled().matcher(item.name().strip());
        if (!name.matches()) return Optional.empty();
        long amount = 0, filled = 0;
        boolean full = false;
        for (String raw : item.lore()) {
            var match = OrderPatterns.AMOUNT.compiled().matcher(raw.strip());
            if (match.matches()) amount = Math.round(OrderPatterns.number(match.group("amount")));
            else if (match.usePattern(OrderPatterns.FILLED.compiled()).matches()) {
                filled = Math.round(OrderPatterns.number(match.group("filled")));
                full = match.group("full") != null;
            }
        }
        return amount == 0 ? Optional.empty() : Optional.of(new OrderLine(name.group("side").equals("BUY"),
                name.group("product"), item.skyblockId().filter(OrderLore::exact), amount, filled, full, 0, 0, 0, Optional.empty(),
                OrderLore.Expiry.NONE, 0));
    }

    private static boolean fits(OrderLine line, long amount) {
        long tolerance = line.filled() >= 1_000_000 ? 50_000 : line.filled() >= 1000 ? 50 : 0;
        return !line.full() && amount <= line.amount()
                && Math.abs(line.amount() - line.filled() - amount) <= tolerance;
    }

    Optional<CancelledOrder> buy(double refund, long now) {
        long amount = missing;
        missing = 0;
        pending = null;
        if (amount == 0 || now - readAt > 60_000 || refund <= 0) return Optional.empty();
        var candidates = snapshot.stream().filter(l -> l.buy() && fits(l, amount))
                .filter(l -> l.unitPrice() == 0 || Math.abs(amount * l.unitPrice() - refund) <= refund * .01)
                .toList();
        if (candidates.isEmpty()) return Optional.empty();
        var match = new Pending(candidates, amount, refund, now);
        var first = recover(candidates.getFirst(), match);
        if (candidates.stream().allMatch(l -> first.product().equalsIgnoreCase(l.product())
                && first.price().equals(recover(l, match).price()))) return Optional.of(first);
        pending = match;
        return Optional.empty();
    }

    private static CancelledOrder recover(OrderLine line, Pending match) {
        double price = line.unitPrice() > 0 ? line.unitPrice() : Math.round(match.refund() / match.amount() * 10) / 10.0;
        return new CancelledOrder(true, line.product(), line.skyblockId().orElse(""), match.amount(),
                price > 0 ? OptionalDouble.of(price) : OptionalDouble.empty(), match.at());
    }

    Optional<CancelledOrder> sell(String product, long amount, long now) {
        missing = 0;
        pending = null;
        if (amount <= 0 || product.isBlank()) return Optional.empty();
        var offers = snapshot.stream().filter(l -> !l.buy() && l.product().equalsIgnoreCase(product)
                && fits(l, amount)).toList();
        var prices = offers.stream().mapToDouble(OrderLine::unitPrice).distinct().toArray();
        String id = offers.isEmpty() ? "" : offers.getFirst().skyblockId().orElse("");
        return Optional.of(new CancelledOrder(false, product, id, amount,
                prices.length == 1 && prices[0] > 0 ? OptionalDouble.of(prices[0]) : OptionalDouble.empty(), now));
    }
}
