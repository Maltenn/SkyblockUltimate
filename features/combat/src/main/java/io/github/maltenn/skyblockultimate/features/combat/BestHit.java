package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.HudMoments;
import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Kind;
import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Moment;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;

/**
 * The profile's best hit, large beside the crosshair for a moment (round 17, "Heavy"). A new weapon beats the old
 * best with nearly every hit, so it speaks at most twice a minute; the record itself always counts.
 */
@RegisterFeature(id = "combat.best_hit")
public final class BestHit implements Feature {
    /** {@code off} is what the Vanilla look starts with: the feature stays, nothing is drawn. */
    public static final Setting<String> LOOK = Setting.choice("combat.best_hit.look", "heavy", "off", "heavy");
    static final long QUIET_MILLIS = 30_000;
    private static final AcrossWarps<long[]> SHOWN = new AcrossWarps<>(() -> new long[] {Long.MIN_VALUE});

    @Override
    public void activate(FeatureContext context) {
        long[] shown = SHOWN.of(context.service(Values.class));
        InstantSource clock = context.service(InstantSource.class);
        Settings settings = context.service(Settings.class);
        HudMoments moments = context.service(HudMoments.class);
        HitReading.BEST.open(context, (amount, previous) -> {
            long now = clock.millis();
            if ("off".equals(settings.get(LOOK))) {
                return;
            }
            if (shown[0] == Long.MIN_VALUE || now - shown[0] >= QUIET_MILLIS) {
                shown[0] = now;
                moments.show(new Moment(Kind.BEST_HIT, "Your best hit", "", HealthLabel.number(amount)));
            }
        });
        HitReading.READING.join(context);
    }
}
