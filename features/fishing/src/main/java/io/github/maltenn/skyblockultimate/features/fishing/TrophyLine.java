package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Insert;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.ToLongFunction;

/** What a Trophy Fish or Trophy Frog line in chat gets: a count behind it, or nothing at all for a repeat. */
final class TrophyLine {
    private static final int GREY = 0xAAAAAA, GREEN = 0x7BE87B;

    private TrophyLine() {}

    /** The line keeps its own colours and gets " (#12 · duplicate)" with the tiers under the mouse. */
    static Decision decide(String mode, String line, TrophyTier tier, long after, boolean fresh, String hover) {
        if (mode.equals("off")) return Decision.KEEP;
        if (!fresh && (tier == TrophyTier.BRONZE && !mode.equals("count")
                || tier == TrophyTier.SILVER && mode.equals("silver"))) return Decision.HIDE;
        var span = new Span(" (#" + after + (fresh ? " · new)" : " · duplicate)"), fresh ? GREEN : GREY, false);
        return Decision.insert(List.of(new Insert(line.length(), List.of(span), Optional.of(hover))));
    }

    /** One row per tier, highest first. The count with this catch is given for its own tier. */
    static String tiers(String name, ToLongFunction<TrophyTier> count, TrophyTier caught, long after) {
        var text = new StringBuilder(name);
        for (var tier : List.of(TrophyTier.DIAMOND, TrophyTier.GOLD, TrophyTier.SILVER, TrophyTier.BRONZE)) {
            String word = tier.name();
            text.append('\n').append(word.charAt(0)).append(word.substring(1).toLowerCase(Locale.ROOT)).append(": ")
                    .append(tier == caught ? after : count.applyAsLong(tier));
        }
        return text.toString();
    }
}
