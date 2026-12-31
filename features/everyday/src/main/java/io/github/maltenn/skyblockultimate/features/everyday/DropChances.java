package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import java.util.HashSet;
import java.util.Set;

/**
 * Drop chances with the player's own Magic Find, in the recipe book and the collection log (docs/drop-chances.md). It
 * shows nothing itself: it reads the Magic Find and counts the player's kills of mobs with a rare drop, by name.
 */
@RegisterFeature(id = "everyday.drop_odds")
public final class DropChances implements Feature {
    /** Below 0: what the stats menu or the tab list said last. */
    public static final Setting<Double> MAGIC_FIND = MagicFind.YOURS;
    private static final Set<String> COUNTED = counted();

    @Override
    public void activate(FeatureContext context) {
        MagicFind.READING.join(context);
        var kills = context.service(Trackers.class).tracker(DropOdds.KILLS);
        context.on(KillCredited.class, kill -> {
            String name = DropOdds.counter(kill.death().name());
            // Not for profit but to know how many there were, so it goes on while trackers are paused.
            if (COUNTED.contains(name)) kills.add(name, 1);
        });
    }

    /** Mobs of the log whose drops Magic Find decides, which leaves out players, pets and slayer bosses. */
    private static Set<String> counted() {
        var names = new HashSet<String>();
        for (var tab : CollectionCatalog.bundled().tabs()) {
            for (var source : tab.sources()) {
                for (var item : source.items()) {
                    for (var mob : item.mobs()) {
                        if (DropOdds.luck(mob.name(), mob.place(), item.id()) == DropOdds.Luck.MAGIC_FIND) names.add(DropOdds.counter(mob.name()));
                    }
                }
            }
        }
        return Set.copyOf(names);
    }
}
