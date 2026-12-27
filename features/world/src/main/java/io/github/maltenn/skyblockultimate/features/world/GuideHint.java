package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Tells a new player once that there are guides, not again on the next profile. It waits for a minute of walking on the first two islands:
 * nobody walks while the setup, a menu or the settings are open, and nobody reads chat in the first seconds.
 */
final class GuideHint {
    /** From this SkyBlock Level on a player has found their way. */
    private static final int LEVEL = 5;
    static final int SECONDS = 60;
    private static final Set<String> HOME = Set.of("private_island", "hub");

    private static final class Walk {
        int seconds;
    }

    private static final Kept<Walk> WALKED = new Kept<>(Walk::new);

    private final FeatureContext context;
    private final Values values;
    private final PlayerPosition player;
    private final SkyblockState state;
    private final BooleanSupplier known;
    private final Runnable tell;
    private Subscription timer;
    private Vec3 last;

    /**
     * @param known whether the player has met the guides
     * @param tell says it; {@code known} is true from then on
     */
    GuideHint(FeatureContext context, BooleanSupplier known, Runnable tell) {
        this.context = context;
        this.known = known;
        this.tell = tell;
        values = context.service(Values.class);
        player = context.service(PlayerPosition.class);
        state = context.service(SkyblockState.class);
        WALKED.open(context);
    }

    /** The profile or its level is known now. */
    void look() {
        boolean wanted = values.get(SkyblockValues.PROFILE_ID).isPresent()
                && values.get(SkyblockValues.SKYBLOCK_LEVEL).filter(level -> level < LEVEL).isPresent() && !known.getAsBoolean();
        if (wanted && timer == null) timer = context.scheduler().every(20, this::check);
        else if (!wanted && timer != null) {
            timer.close();
            timer = null;
        }
    }

    private void check() {
        Vec3 before = last;
        last = player.feet().orElse(null);
        if (before == null || last == null || last.equals(before) || !calm()) return;
        look();
        if (timer == null || ++WALKED.of(values).seconds < SECONDS) return;
        tell.run();
        look();
    }

    private boolean calm() {
        return HOME.contains(values.get(SkyblockValues.ISLAND).map(Islands::id).orElse(""))
                && !values.get(SkyblockValues.GUEST).orElse(false)
                // The Alpha network can have other places, and a Stranded profile never sees the Hub.
                && !values.get(SkyblockValues.ALPHA).orElse(false)
                && values.get(SkyblockValues.PROFILE_MODE).filter("Stranded"::equals).isEmpty()
                && state.menu().isEmpty();
    }
}
