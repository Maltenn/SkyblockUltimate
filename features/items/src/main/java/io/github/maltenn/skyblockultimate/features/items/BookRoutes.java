package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/** Two books of one level make the next at an Anvil: which level is the cheapest to start from. */
final class BookRoutes {
    /** Sixteen books at most. */
    private static final int STEPS = 4;

    record Book(String enchant, int level) {
        String key() { return "ENCHANTMENT_" + enchant + "_" + level; }
        Book at(int other) { return new Book(enchant, other); }
        /** Two of these make the next level. */
        boolean combines() { return EnchantTable.combines(enchant, level); }
    }

    /** @param saving against buying the book itself, empty when nobody offers it */
    record Route(int from, int copies, double cost, OptionalDouble saving) {}

    /** @param gain what selling the combined book pays over selling the copies, after tax */
    record Merge(int to, int copies, double gain) {}

    private BookRoutes() {}

    static Optional<Book> parse(String key) {
        int cut = key.lastIndexOf('_');
        if (!key.startsWith("ENCHANTMENT_") || cut <= 12) return Optional.empty();
        try {
            return Optional.of(new Book(key.substring(12, cut), Integer.parseInt(key.substring(cut + 1))));
        } catch (NumberFormatException notALevel) {
            return Optional.empty();
        }
    }

    /** The cheapest route if it saves enough, or the cheapest at all when the book itself is not offered. */
    static Optional<Route> buy(Book book, Prices prices, long minPercent, long minCoins) {
        Route best = null;
        for (int from = book.level() - 1; from >= book.level() - STEPS && book.at(from).combines(); from--) {
            int copies = 1 << (book.level() - from);
            var cost = buyCost(book.at(from).key(), copies, prices);
            if (cost.isPresent() && (best == null || cost.getAsDouble() < best.cost())) {
                best = new Route(from, copies, cost.getAsDouble(), OptionalDouble.empty());
            }
        }
        if (best == null) return Optional.empty();
        var direct = buyCost(book.key(), 1, prices);
        if (direct.isEmpty()) return best.cost() < minCoins ? Optional.empty() : Optional.of(best);
        double saving = direct.getAsDouble() - best.cost();
        return saving <= 0 || saving < minCoins || saving * 100 < minPercent * direct.getAsDouble() ? Optional.empty()
                : Optional.of(new Route(best.from(), best.copies(), best.cost(), OptionalDouble.of(saving)));
    }

    /** What instantly buying this many costs, up the ladder of offers. Empty when there are not enough. */
    private static OptionalDouble buyCost(String key, int count, Prices prices) {
        return prices.bazaarBook(key).map(book -> walk(book.sellOffers(), count))
                .orElseGet(() -> flat(prices.bazaarBuy(key), count));
    }

    private static OptionalDouble sellPay(String key, int count, Prices prices) {
        return prices.bazaarBook(key).map(book -> walk(book.buyOrders(), count))
                .orElseGet(() -> flat(prices.bazaarSell(key), count));
    }

    private static OptionalDouble flat(OptionalDouble unit, int count) {
        return unit.orElse(0) > 0 ? OptionalDouble.of(unit.getAsDouble() * count) : OptionalDouble.empty();
    }

    private static OptionalDouble walk(List<BazaarBook.Level> levels, int count) {
        double coins = 0;
        long left = count;
        for (var level : levels) {
            long taken = Math.min(left, level.amount());
            coins += taken * level.pricePerUnit();
            left -= taken;
            if (left == 0) return OptionalDouble.of(coins);
        }
        return OptionalDouble.empty();
    }

    /** Combining books the player holds before an instant sale. */
    static Optional<Merge> sell(Book book, int held, Prices prices, double tax, long minPercent, long minCoins) {
        Merge best = null;
        for (int to = book.level() + 1; to <= book.level() + STEPS && book.at(to - 1).combines(); to++) {
            int copies = 1 << (to - book.level());
            if (copies > held) break;
            var whole = sellPay(book.at(to).key(), 1, prices);
            var apart = sellPay(book.key(), copies, prices);
            if (whole.isEmpty() || apart.isEmpty()) continue;
            double gain = (whole.getAsDouble() - apart.getAsDouble()) * (1 - tax);
            if (gain <= 0 || gain < minCoins || gain * 100 < minPercent * whole.getAsDouble()) continue;
            if (best == null || gain / copies > best.gain() / best.copies()) best = new Merge(to, copies, gain);
        }
        return Optional.ofNullable(best);
    }
}
