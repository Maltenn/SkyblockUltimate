package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.features.items.DepthBook.Depth;
import io.github.maltenn.skyblockultimate.features.items.DepthBook.Level;
import java.util.ArrayList;
import java.util.Optional;

final class TopOrdersReader {
    private TopOrdersReader() {}

    static Optional<Depth> read(Menu menu, String productId, boolean buySide, long now) {
        var levels = new ArrayList<Level>();
        for (var item : menu.items()) {
            if (item.slot() >= menu.slots() || !(buySide ? ItemPatterns.CREATE_BUY : ItemPatterns.CREATE_SELL).compiled().matcher(item.name().strip()).matches()) continue;
            for (String line : item.lore()) {
                var match = FillPatterns.TOP.compiled().matcher(line.strip());
                if (!match.matches()) continue;
                double price = OrderPatterns.number(match.group("price"));
                long amount = Math.round(OrderPatterns.number(match.group("amount")));
                long count = Math.round(OrderPatterns.number(match.group("orders")));
                if (price > 0 && amount > 0 && count > 0 && count <= Integer.MAX_VALUE)
                    levels.add(new Level(price, amount, (int) count));
            }
        }
        return levels.isEmpty() ? Optional.empty() : Optional.of(new Depth(productId, buySide, levels, now));
    }
}
