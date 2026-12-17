package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.FishingFocus;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.OtherHooks;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

final class CrowdLimits {
    private static final Limits WATCH = build(false, false, new OtherHooks(true, Set.of(), 0, Set.of()));

    private CrowdLimits() {
    }

    static Limits watching() {
        return WATCH;
    }

    static Limits on(Settings settings) {
        Set<String> owners = Set.copyOf(Arrays.asList(settings.get(FishingCrowd.KEEP_PLAYERS).split(",")));
        Set<String> ids = Arrays.stream(settings.get(FishingCrowd.PARTICLE_IDS).split(","))
                .map(s -> s.strip().toLowerCase(Locale.ROOT)).filter(s -> !s.isEmpty())
                .map(s -> s.contains(":") ? s : "minecraft:" + s).collect(Collectors.toSet());
        return build(settings.get(FishingCrowd.BOBBERS), settings.get(FishingCrowd.CHUM),
                new OtherHooks(true, owners, settings.get(FishingCrowd.HOOK_PARTICLE_RADIUS), ids));
    }

    private static Limits build(boolean bobbers, boolean chum, OtherHooks hooks) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, bobbers, chum,
                FishingFocus.NONE, hooks);
    }
}
