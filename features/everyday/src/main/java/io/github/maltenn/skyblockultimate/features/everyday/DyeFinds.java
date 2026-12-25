package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.util.ArrayList;
import java.util.List;

/** Keeps other players' dyes out: the announcement names the player, and only a read of the world names you. */
final class DyeFinds {
    private static final int WAIT_TICKS = 60;

    private record Find(String player, Runnable mine) {}

    private final FeatureContext context;
    private final List<Find> waiting = new ArrayList<>();
    /** Your name stays the same after a warp, so a dye found right after one or before one is known at once. */
    private static final class Self {
        String name = "";
    }

    private static final AcrossWarps<Self> SELF = new AcrossWarps<>(Self::new);
    private final Self self;
    private Subscription need;
    private boolean closed;

    DyeFinds(FeatureContext context) {
        this.context = context;
        self = SELF.of(context.service(Values.class));
        context.on(MobsUpdated.class, event -> known(event.self()));
        context.own((Subscription) this::release);
    }

    void found(String player, Runnable mine) {
        if (!self.name.isEmpty()) {
            if (self.name.equalsIgnoreCase(player)) mine.run();
            return;
        }
        if (closed) return;
        waiting.add(new Find(player, mine));
        if (need != null) return;
        need = context.service(Mobs.class).need();
        context.scheduler().after(WAIT_TICKS, () -> {
            waiting.clear();
            release();
        });
    }

    void close() {
        closed = true;
    }

    private void known(String name) {
        if (name.isBlank()) return;
        self.name = name;
        var finds = List.copyOf(waiting);
        waiting.clear();
        release();
        for (Find find : finds) if (name.equalsIgnoreCase(find.player)) find.mine.run();
    }

    private void release() {
        if (need != null) need.close();
        need = null;
    }
}
