package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

final class ChronoGoal {
    // docs/game/guides/enchanting.md, Add-ons. The current round still has to be repeated.
    enum AddOn {
        CHRONO(15, "about "), ULTRA(20, "~");

        private final int xpLimit;
        private final String estimate;

        AddOn(int xpLimit, String estimate) {
            this.xpLimit = xpLimit;
            this.estimate = estimate;
        }

        Element row(int round, int clicks, boolean observed) {
            if (round <= clicks) return Ui.row("Goal", (observed ? "" : estimate) + clicks);
            return Ui.row("Goal", round <= xpLimit ? "XP until " + xpLimit : "Clicks and XP full", Tone.SUCCESS);
        }
    }

    private final Map<SuperpairsTier, Integer> goals = new EnumMap<>(SuperpairsTier.class);

    ChronoGoal(Menu menu) {
        this(menu, ChronomatronPatterns.CHAIN);
    }

    ChronoGoal(Menu menu, TextPattern line) {
        for (var item : menu.items()) {
            var tiers = EnumSet.noneOf(SuperpairsTier.class);
            collect(item.name(), tiers);
            int last = 0;
            for (String text : item.lore()) {
                collect(text, tiers);
                var match = line.compiled().matcher(text);
                if (match.find()) last = ChronoFrame.number(match.group("chain")).orElse(last);
            }
            if (last > 0 && tiers.size() == 1) goals.put(tiers.iterator().next(), last);
        }
    }

    private static void collect(String line, Set<SuperpairsTier> tiers) {
        var words = new StringTokenizer(line, " ()[]:,-.!?");
        while (words.hasMoreTokens()) {
            var tier = SuperpairsTier.of(words.nextToken());
            if (tier != SuperpairsTier.UNKNOWN) tiers.add(tier);
        }
    }

    static int fallback(SuperpairsTier tier) { return tier == SuperpairsTier.METAPHYSICAL ? 12 : 9; }
    int goal(SuperpairsTier tier) { return goals.getOrDefault(tier, fallback(tier)); }
    boolean observed(SuperpairsTier tier) { return goals.containsKey(tier); }
}
