package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Distances;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.FishingFocus;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.OtherHooks;
import io.github.maltenn.skyblockultimate.features.performance.IslandRules.Rule;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

final class DistancePlan {
    record Options(int players, int mobs, int stands, int frames, int items, int nameTags, String keepNames) {}

    private DistancePlan() {}

    static Limits build(Options options, Rule rule, Set<Integer> keepIds, Set<String> keepPlayers) {
        if (rule.equals(IslandRules.OFF)) return Limits.NONE;
        int players = range(rule.players(), options.players());
        int mobs = range(rule.mobs(), options.mobs());
        Distances distances = new Distances(players, mobs, range(rule.stands(), options.stands()),
                range(rule.frames(), options.frames()), range(rule.items(), options.items()),
                players > 0 ? keepPlayers : Set.of(), keepIds);
        int tags = range(true, options.nameTags());
        if (!distances.active() && tags == 0) return Limits.NONE;
        List<String> names = List.of();
        if (tags > 0) {
            names = new ArrayList<>(List.of("✯", "\uE01A", "☠", "slayer boss", "slayer miniboss", "spawned by"));
            names.addAll(Exceptions.entries(options.keepNames()));
        }
        return new Limits(false, tags, 0, names, 0, 0, false, Set.of(), 100, false, false, false,
                FishingFocus.NONE, OtherHooks.NONE, distances.active() ? distances : Distances.NONE);
    }

    private static int range(boolean allowed, int blocks) {
        return allowed && blocks > 0 ? Math.max(8, blocks) : 0;
    }
}
