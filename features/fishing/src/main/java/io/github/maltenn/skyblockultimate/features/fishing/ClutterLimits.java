package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.FishingFocus;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

final class ClutterLimits {
    private ClutterLimits() {
    }

    static Limits from(boolean bobbers, boolean chum, boolean ownChum, boolean particles, int radius,
            String particleIds, boolean sounds, int gap, String soundIds) {
        Set<String> drops = particles ? ids(particleIds) : Set.of();
        Set<String> muted = sounds ? ids(soundIds) : Set.of();
        FishingFocus focus = drops.isEmpty() && muted.isEmpty() && !ownChum ? FishingFocus.NONE
                : new FishingFocus(drops, radius, muted, muted.isEmpty() ? 0 : gap, ownChum);
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, bobbers, chum, focus);
    }

    private static Set<String> ids(String list) {
        return Arrays.stream(list.split(",")).map(String::strip).filter(id -> !id.isEmpty())
                .map(id -> id.toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
    }
}
