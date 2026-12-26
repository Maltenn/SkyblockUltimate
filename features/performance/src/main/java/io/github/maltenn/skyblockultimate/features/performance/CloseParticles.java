package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.features.performance.ParticleProfiles.Profile;
import java.util.Set;

/** Clear the camera while leaving particle clues visible to the player. */
@RegisterFeature(id = "performance.close_particles", enabledByDefault = false)
public final class CloseParticles implements Feature {
    public static final Setting<Double> DISTANCE = Setting.number("performance.close_particles.distance", 1.5, 0.5, 4);
    public static final Setting<String> NEVER_HIDE = Setting.text("performance.close_particles.never_hide", "");

    private Set<String> watched = Set.of();
    private boolean combat;
    private Subscription handle;

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var limits = context.service(RenderLimits.class);
        var particles = context.service(Particles.class);
        var values = context.service(Values.class);
        context.own((Subscription) this::release);
        Runnable update = () -> {
            watched = Set.copyOf(particles.watched());
            combat = inCombat(values);
            var keep = PerformanceLimits.particles(settings.get(NEVER_HIDE));
            keep.addAll(watched);
            if (combat) {
                keep.addAll(ParticleCategory.DUST.ids);
                keep.addAll(ParticleCategory.SPELLS.ids);
            }
            release();
            handle = limits.clearView(RenderLimits.ClearView.allExcept(keep, settings.get(DISTANCE)));
        };
        update.run();
        context.own(settings.onChange(DISTANCE, ignored -> update.run()));
        context.own(settings.onChange(NEVER_HIDE, ignored -> update.run()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            if (combat != inCombat(values)) update.run();
        }));
        context.scheduler().every(10, () -> {
            if (!watched.equals(particles.watched())) update.run();
        });
    }

    private static boolean inCombat(Values values) {
        return Profile.of(values.get(SkyblockValues.ISLAND).orElse("")) == Profile.COMBAT;
    }

    private void release() {
        if (handle != null) handle.close();
        handle = null;
    }
}
