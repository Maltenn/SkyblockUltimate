package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.fishing.TrophyCollection.Rank;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

final class FrogMenus {
    private FrogMenus() {}

    private static boolean titled(Menu menu) {
        return FrogPatterns.TITLE.compiled().matcher(menu.title()).matches();
    }

    static boolean relevant(Menu menu) {
        return titled(menu) || !read(menu).isEmpty();
    }

    static Map<String, Map<TrophyTier, Long>> read(Menu menu) {
        Map<String, Map<TrophyTier, Long>> result = new HashMap<>();
        for (MenuItem item : menu.items()) {
            if (item.itemId().equals("minecraft:gray_dye")) continue;
            var frog = FrogCatalog.byName(item.name());
            if (frog.isEmpty()) continue;
            var row = new EnumMap<TrophyTier, Long>(TrophyTier.class);
            for (String line : item.lore()) {
                var match = TrophyMenus.TIER.compiled().matcher(line.strip());
                if (!match.matches()) continue;
                String count = match.group("count");
                long parsed = count == null ? 0 : FishingCounts.parse(count);
                if (parsed >= 0) row.put(TrophyTier.parse(match.group("tier")), parsed);
            }
            if (row.size() == 4) result.put(frog.get().key(), row);
        }
        return result.size() >= 3 || titled(menu) ? result : Map.of();
    }

    static Element panel(FrogBook book) {
        var rows = FrogCatalog.all().stream()
                .map(f -> TrophyMenus.row(f.name(), book.mask(f.key()), Rank.NONE)).toList();
        return Ui.card(Ui.header("Trophy frogs", Ui.value(book.cells() + "/48")), rows);
    }
}
