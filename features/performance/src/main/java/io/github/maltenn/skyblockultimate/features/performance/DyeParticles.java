package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Keeps the particles of the player's own dyed armor out of their eyes. Others still see them. */
@RegisterFeature(id = "performance.dye_particles", enabledByDefault = false)
public final class DyeParticles implements Feature {
    public static final Setting<Long> DISTANCE = Setting.wholeNumber("performance.dye_particles.distance", 2, 1, 5);

    /** What each dye gives off, as SkyHanni's open pull request 6697 names them. Not seen live by us. */
    static final Map<String, String> DYES = Map.of("DYE_SLUDGE", "minecraft:copper_fire_flame",
            "DYE_SPIRIT", "minecraft:bubble", "DYE_SPOOKY", "minecraft:sculk_soul");

    private Set<String> particles = Set.of();
    private Subscription handle;

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var limits = context.service(RenderLimits.class);
        particles = Set.of();
        context.own((Subscription) this::release);
        context.on(WornSnapshot.class, worn -> {
            var next = given(worn);
            if (next.equals(particles)) return;
            particles = next;
            apply(settings, limits);
        });
        context.own(settings.onChange(DISTANCE, ignored -> apply(settings, limits)));
    }

    static Set<String> given(WornSnapshot worn) {
        var found = new HashSet<String>();
        for (int slot = 36; slot <= 39; slot++) {
            var piece = worn.slots().get(slot);
            if (piece == null) continue;
            piece.attribute("dye_item").map(dye -> DYES.get(dye.toString())).ifPresent(found::add);
        }
        return found;
    }

    private void apply(Settings settings, RenderLimits limits) {
        release();
        if (!particles.isEmpty()) handle = limits.clearView(new RenderLimits.ClearView(particles, settings.get(DISTANCE)));
    }

    private void release() {
        if (handle != null) handle.close();
        handle = null;
    }
}
