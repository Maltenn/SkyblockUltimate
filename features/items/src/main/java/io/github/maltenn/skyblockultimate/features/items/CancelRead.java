package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.ReorderPatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.Optional;

record CancelRead(boolean buy, long amount, boolean blocked) {
    static Optional<CancelRead> read(Menu menu) {
        if (!OPTIONS.compiled().matcher(menu.title()).matches()) return Optional.empty();
        for (var item : menu.items()) {
            if (!BUTTON.compiled().matcher(item.name()).matches()) continue;
            for (String raw : item.lore()) {
                String line = raw.strip();
                if (BLOCKED.compiled().matcher(line).matches()) return Optional.of(new CancelRead(false, 0, true));
                var match = MISSING.compiled().matcher(line);
                boolean buy = match.matches();
                if (!buy && !match.usePattern(ITEMS.compiled()).matches()) continue;
                long amount = Math.round(OrderPatterns.number(match.group("amount")));
                if (amount > 0) return Optional.of(new CancelRead(buy, amount, false));
            }
        }
        return Optional.empty();
    }
}
