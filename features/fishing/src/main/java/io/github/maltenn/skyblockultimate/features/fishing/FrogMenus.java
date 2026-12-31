package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.fishing.TrophyCollection.Rank;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class FrogMenus {
    private static final int LIMIT = 512;
    /** Item names seen in menus and the frog each one is. The catalogue never changes, so no answer goes stale. */
    private final Map<String, Optional<FrogCatalog.Frog>> names = new HashMap<>();

    private FrogCatalog.Frog frog(String name) {
        var known = names.get(name);
        if (known == null) {
            if (names.size() >= LIMIT) names.clear();
            known = FrogCatalog.byName(name);
            names.put(name, known);
        }
        return known.orElse(null);
    }

    static boolean titled(Menu menu) {
        return FrogPatterns.TITLE.compiled().matcher(menu.title()).matches();
    }

    boolean relevant(Menu menu) {
        return titled(menu) || !read(menu).isEmpty();
    }

    Map<String, Map<TrophyTier, Long>> read(Menu menu) {
        if (menu.items().isEmpty()) return Map.of();
        Map<String, Map<TrophyTier, Long>> result = Map.of();
        for (MenuItem item : menu.items()) {
            // A complete row needs four distinct tier lines, even on an unknown menu.
            if (item.lore().size() < 4 || item.itemId().equals("minecraft:gray_dye")) continue;
            var frog = frog(item.name());
            if (frog == null) continue;
            var row = new EnumMap<TrophyTier, Long>(TrophyTier.class);
            for (String line : item.lore()) {
                var match = TrophyMenus.TIER.compiled().matcher(line.strip());
                if (!match.matches()) continue;
                String count = match.group("count");
                long parsed = count == null ? 0 : FishingCounts.parse(count);
                if (parsed >= 0) row.put(TrophyTier.parse(match.group("tier")), parsed);
            }
            if (row.size() < 4) continue;
            if (result.isEmpty()) result = new HashMap<>();
            result.put(frog.key(), row);
        }
        return result.isEmpty() || result.size() >= 3 || titled(menu) ? result : Map.of();
    }

    private static final int SHOWN = 6;

    static Element panel(FrogBook book) {
        List<Element> rows = new ArrayList<>();
        book.pity().ifPresent(pity -> rows.add(Ui.row("Next pity", pity.display())));
        // The menu itself shows every frog: here is what is missing, the next one with the way to get it.
        var missing = book.missing(FrogCatalog.all().size());
        if (missing.isEmpty()) rows.add(Ui.row("Collection", "Complete", Tone.SUCCESS));
        int shown = Ui.shown(missing.size(), SHOWN);
        for (var frog : missing.subList(0, shown)) {
            rows.add(TrophyMenus.row(frog.name(), book.mask(frog.key()), Rank.NONE));
            if (frog == missing.getFirst()) rows.add(Ui.hint(FrogGuide.how(frog)));
        }
        if (missing.size() > shown) rows.add(Ui.hint("+" + (missing.size() - shown) + " more"));
        return Ui.card(Ui.header("Trophy Frogs", Ui.value(book.cells() + "/48 tiers")), rows);
    }
}
