package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/** The relics between Necron's last words and the hands that pick them up. */
final class RelicSpots {
    /** Source: NoammAddons M7Relics.kt relicPickUpRegex; OBSERVED */
    static final TextPattern PICKED = TextPattern.anchored("chat.dungeon.m7.relic_picked", "picked the Corrupted",
            "^\\w{1,16} picked the Corrupted (?<colour>Green|Purple|Blue|Orange|Red) Relic!$",
            "Notch picked the Corrupted Green Relic!");
    /** They wait until taken. After this long nobody needs the marks. */
    static final int LIMIT = 600;

    private final Set<RelicKind> waiting = EnumSet.noneOf(RelicKind.class);
    private long spawn;
    private double elapsed;

    void start(long spawnTicks) {
        waiting.addAll(EnumSet.allOf(RelicKind.class));
        spawn = spawnTicks;
        elapsed = 0;
    }

    void update(double ticks) {
        elapsed = ticks;
        if (ticks >= spawn + LIMIT) clear();
    }

    void picked(String colour) { waiting.remove(RelicKind.valueOf(colour.toUpperCase(Locale.ROOT))); }

    void picked(RelicKind kind) { waiting.remove(kind); }

    void clear() { waiting.clear(); }

    Set<RelicKind> waiting() { return waiting; }

    long left() { return Math.max(0, (long) Math.ceil(spawn - elapsed)); }
}
