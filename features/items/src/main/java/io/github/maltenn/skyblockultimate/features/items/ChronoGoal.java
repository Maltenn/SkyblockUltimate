package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.*;

final class ChronoGoal {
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
