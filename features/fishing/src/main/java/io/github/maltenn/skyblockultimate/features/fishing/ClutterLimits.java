package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.FishingClutter.*;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.FishingFocus;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.OtherHooks;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

final class ClutterLimits {
    /** Hides nothing and counts the bobbers around you. */
    static final Limits WATCH = build(false, false, FishingFocus.NONE, new OtherHooks(true, Set.of(), 0, Set.of()));

    private ClutterLimits() {
    }

    static Limits from(Settings settings) {
        Set<String> particles = ids(settings.get(PARTICLE_IDS));
        Set<String> far = settings.get(PARTICLES) ? particles : Set.of();
        Set<String> muted = settings.get(SOUNDS) ? ids(settings.get(SOUND_IDS)) : Set.of();
        boolean ownChum = settings.get(OWN_CHUM);
        FishingFocus focus = far.isEmpty() && muted.isEmpty() && !ownChum ? FishingFocus.NONE
                : new FishingFocus(far, settings.get(PARTICLE_RADIUS).intValue(), muted,
                        muted.isEmpty() ? 0 : settings.get(SOUND_GAP_MS).intValue(), ownChum);
        return build(settings.get(OTHER_BOBBERS), settings.get(CHUM), focus,
                new OtherHooks(true, Set.copyOf(Arrays.asList(settings.get(KEEP_PLAYERS).split(","))),
                        settings.get(HOOK_PARTICLE_RADIUS), particles));
    }

    /** Whether anything goes away with these. Splashes only go beside a bobber that is hidden itself. */
    static boolean hides(Limits limits) {
        return limits.hideOtherBobbers() || limits.hideChum() || !limits.fishingFocus().equals(FishingFocus.NONE);
    }

    private static Limits build(boolean bobbers, boolean chum, FishingFocus focus, OtherHooks hooks) {
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, bobbers, chum, focus, hooks);
    }

    private static Set<String> ids(String list) {
        return Arrays.stream(list.split(",")).map(id -> id.strip().toLowerCase(Locale.ROOT)).filter(id -> !id.isEmpty())
                .map(id -> id.contains(":") ? id : "minecraft:" + id).collect(Collectors.toUnmodifiableSet());
    }
}
