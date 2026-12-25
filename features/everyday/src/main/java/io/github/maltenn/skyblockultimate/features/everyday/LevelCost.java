package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import java.util.List;
import java.util.Locale;

/** Your own experience level under a price in levels, and what is missing. Idea from SkyHanni XPInInventories.kt, no code. */
@RegisterFeature(id = "everyday.level_cost")
public final class LevelCost implements Feature {
    private Values values;
    private PlayerPosition player;
    private Prices prices;
    private SkillBook skills;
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
        prices = context.service(Prices.class);
        skills = new SkillBook(context.service(Trackers.class).tracker(Id.of("skill_levels")));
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
            var own = new MenuLine(line, new TooltipLine(String.format(Locale.ROOT, "You have %,d", have),
                    have >= cost ? TooltipLine.GREEN : TooltipLine.RED));
            lines = have >= cost ? List.of(own)
                    : List.of(own, new MenuLine(line, new TooltipLine(missing(have), TooltipLine.GRAY)));
        }
        return lines;
    }

    private String missing(int have) {
        long orbs = Math.round(orbs(cost) - orbs(have));
        String text = String.format(Locale.ROOT, "Missing %,d XP", orbs);
        int enchanting = skills.level("Enchanting");
        if (enchanting < 0) return text;
        // Each Enchanting level gives 5% more XP from a bottle.
        long grand = bottles(orbs, 1_500, enchanting);
        long titanic = bottles(orbs, 250_000, enchanting);
        double one = prices.bazaarBuy("GRAND_EXP_BOTTLE").orElse(0);
        double other = prices.bazaarBuy("TITANIC_EXP_BOTTLE").orElse(0);
        boolean big = one > 0 && other > 0 && titanic * other < grand * one;
        long count = big ? titanic : grand;
        return text + String.format(Locale.ROOT, " · %,d %s Bottle%s", count, big ? "Titanic" : "Grand", count == 1 ? "" : "s");
    }

    private static long bottles(long orbs, int each, int enchanting) {
        return Math.ceilDiv(orbs * 20, each * (20L + enchanting));
    }

    /** All experience from 0 up to a level, in Minecraft's own steps. */
    static double orbs(double level) {
        if (level <= 16) return level * level + 6 * level;
        if (level <= 31) return 2.5 * level * level - 40.5 * level + 360;
        return 4.5 * level * level - 162.5 * level + 2220;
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
