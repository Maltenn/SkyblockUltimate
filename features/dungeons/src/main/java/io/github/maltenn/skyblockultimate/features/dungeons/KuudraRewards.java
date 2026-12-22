package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** One comparison per open reward menu. Names and slots do not affect the net price. */
final class KuudraRewards {
    private final Prices prices;
    private final Map<List<String>, Optional<CroesusLore.Profit>> profits = new HashMap<>();
    private Menu current;
    private Valuation valuation;
    private List<Pattern> patterns;
    private long best;

    KuudraRewards(Prices prices) {
        this.prices = prices;
    }

    void clear() {
        current = null;
        profits.clear();
    }

    Optional<SlotDecoration> mark(List<String> lore, Menu menu) {
        var live = List.of(CroesusLore.CONTENTS.compiled(), CroesusLore.COST.compiled(),
                CroesusLore.FREE.compiled(), CroesusLore.DROP.compiled(), CroesusLore.ESSENCE.compiled());
        if (menu != current || valuation != prices.valuation() || !live.equals(patterns)) {
            clear();
            best = Long.MIN_VALUE;
            for (var item : menu.items()) {
                var profit = profits.computeIfAbsent(item.lore(), lines -> CroesusLore.profit(lines, prices));
                if (profit.isPresent() && profit.get().complete()) best = Math.max(best, profit.get().coins());
            }
            current = menu;
            patterns = live;
            valuation = prices.valuation();
        }
        // The icon provider can also be asked for lore outside the captured menu.
        var answer = profits.get(lore);
        if (answer == null) answer = CroesusLore.profit(lore, prices);
        return answer.map(profit -> profit.decoration(profit.complete() && profit.coins() >= best));
    }
}
