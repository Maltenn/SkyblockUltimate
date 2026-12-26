package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.ToLongFunction;

/**
 * The catches left until the game gives a Gold or Diamond for certain. After {@code limit} catches of one kind without
 * the tier, the next one is it. The mod may have missed catches, never invented any, so what is left is always "within".
 */
final class TrophyPity {
    /** The tiers that have one, the closer first. */
    static final List<TrophyTier> TIERS = List.of(TrophyTier.GOLD, TrophyTier.DIAMOND);

    private TrophyPity() {}

    /** Catches left, the certain one included. 0 when more were seen than the rule allows: then we know nothing. */
    static long left(long limit, long since) {
        return Math.max(0, limit - since + 1);
    }

    static String name(TrophyTier tier) {
        return TrophyMenus.title(tier.name().toLowerCase(Locale.ROOT));
    }

    static String within(TrophyTier tier, long left) {
        return name(tier) + (left == 1 ? " next catch" : " within " + left);
    }

    /** "Gold within 37 · Diamond within 412", without a tier that has nothing left; empty when neither has. */
    static String both(ToLongFunction<TrophyTier> left) {
        var parts = new ArrayList<String>();
        for (var tier : TIERS) {
            long n = left.applyAsLong(tier);
            if (n > 0) parts.add(within(tier, n));
        }
        return String.join(" · ", parts);
    }

    /** The same as one line under an icon in the game's own list. */
    static List<MenuLine> under(int loreLines, String both) {
        return both.isEmpty() ? List.of()
                : List.of(new MenuLine(loreLines - 1, new TooltipLine(both + " catches", TooltipLine.GRAY)));
    }
}
