package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import java.util.List;
import java.util.Locale;

/** Your own experience level under a price in levels. Idea from SkyHanni XPInInventories.kt, no code. */
@RegisterFeature(id = "everyday.level_cost")
public final class LevelCost implements Feature {
    private Values values;
    private PlayerPosition player;
    /** The icon under the mouse: a tooltip asks every frame. */
    private MenuItem icon;
    private int line;
    private long cost;
    private int shown;
    private List<MenuLine> lines = List.of();

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        player = context.service(PlayerPosition.class);
        icon = null;
        context.own(context.service(Tooltips.class).addMenu(context.featureId(), (menu, item) -> lines(item)));
    }

    private List<MenuLine> lines(MenuItem item) {
        if (item != icon) {
            icon = item;
            shown = -1;
            read(item);
        }
        if (line < 0) return List.of();
        var level = player.experienceLevel();
        // In the Rift the green number is the time left there.
        if (level.isEmpty() || values.get(SkyblockValues.ISLAND).filter("rift"::equals).isPresent()) return List.of();
        int have = level.getAsInt();
        if (have != shown) {
            shown = have;
            lines = List.of(new MenuLine(line, new TooltipLine(String.format(Locale.ROOT, "You have %,d", have),
                    have >= cost ? TooltipLine.GREEN : TooltipLine.RED)));
        }
        return lines;
    }

    private void read(MenuItem item) {
        line = -1;
        var lore = item.lore();
        for (int i = 0; i < lore.size(); i++) {
            if (!lore.get(i).contains("Levels")) continue;
            var match = MenuItemPatterns.EXP_LEVELS.compiled().matcher(lore.get(i).strip());
            // A book's own "Apply Cost" is no price of this click.
            if (!match.matches() || match.group("apply") != null) continue;
            try {
                cost = Long.parseLong(match.group("levels").replace(",", ""));
                line = i;
                return;
            } catch (NumberFormatException ignored) {
                // Not a number of levels.
            }
        }
    }
}
