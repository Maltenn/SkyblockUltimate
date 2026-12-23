package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.ServerChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;

/** One activation only. Start the five-minute grace period when the bobber leaves liquid. */
final class RecentFishing {
    private final InstantSource clock;
    private boolean inLiquid;
    private long until;
    private String profile;

    RecentFishing(FeatureContext ctx, Runnable changed, Runnable reset) {
        clock = ctx.service(InstantSource.class);
        Values values = ctx.service(Values.class);
        inLiquid = values.get(SkyblockValues.BOBBER_TENTHS).isPresent();
        ctx.own(values.observe(SkyblockValues.BOBBER_TENTHS, value -> {
            if (inLiquid == value.isPresent()) return;
            inLiquid = value.isPresent();
            if (!inLiquid) until = clock.millis() + 300_000;
            changed.run();
        }));
        profile = values.get(SkyblockValues.PROFILE_ID).orElse(null);
        ctx.on(ServerChanged.class, ignored -> clear(reset));
        ctx.own(values.observe(SkyblockValues.ISLAND, ignored -> clear(reset)));
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, next -> {
            if (profile != null) clear(reset);
            profile = next.orElse(null);
        }));
        ctx.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) clear(reset);
        });
    }

    private void clear(Runnable reset) {
        inLiquid = false;
        until = 0;
        reset.run();
    }

    boolean active() {
        return inLiquid || clock.millis() < until;
    }
}
