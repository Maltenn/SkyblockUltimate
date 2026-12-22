package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.fishing.TrophyCollection.Rank;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

final class FrogMenus {
    private final TextMemo<FrogCatalog.Frog> names = new TextMemo<>(name -> FrogCatalog.byName(name).orElse(null));

    private static boolean titled(Menu menu) {
        return FrogPatterns.TITLE.compiled().matcher(menu.title()).matches();
    }

    boolean relevant(Menu menu) {
        return titled(menu) || !read(menu).isEmpty();
    }

    Map<String, Map<TrophyTier, Long>> read(Menu menu) {
        if (menu.items().isEmpty()) return Map.of();
        names.begin();
        Map<String, Map<TrophyTier, Long>> result = new HashMap<>();
        for (MenuItem item : menu.items()) {
            // A complete row needs four distinct tier lines, even on an unknown menu.
            if (item.lore().size() < 4 || item.itemId().equals("minecraft:gray_dye")) continue;
            var frog = names.get(item.name());
            if (frog == null) continue;
            var row = new EnumMap<TrophyTier, Long>(TrophyTier.class);
            for (String line : item.lore()) {
                var match = TrophyMenus.TIER.compiled().matcher(line.strip());
                if (!match.matches()) continue;
                String count = match.group("count");
                long parsed = count == null ? 0 : FishingCounts.parse(count);
                if (parsed >= 0) row.put(TrophyTier.parse(match.group("tier")), parsed);
            }
            if (row.size() == 4) result.put(frog.key(), row);
        }
        return result.size() >= 3 || titled(menu) ? result : Map.of();
    }

    static Element panel(FrogBook book) {
        var rows = FrogCatalog.all().stream()
                .map(f -> TrophyMenus.row(f.name(), book.mask(f.key()), Rank.NONE)).toList();
        return Ui.card(Ui.header("Trophy frogs", Ui.value(book.cells() + "/48")), rows);
    }
}
