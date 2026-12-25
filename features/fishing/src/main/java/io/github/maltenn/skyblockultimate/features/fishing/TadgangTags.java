package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Props;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.util.Set;
import java.util.stream.Collectors;

/** Leaves the name tags of Tadgangs undrawn. The creatures stay. */
final class TadgangTags {
    /** Source: Feesh HideTadgangNametags.kt; OBSERVED */
    static final TextPattern TADGANG = TextPattern.anchored("nametag.fishing.tadgang", "Tadgang",
            ".*\\[Lv1\\].*Tadgang.*", "[Lv1] Tadgang 100/100❤", "[Lv1] ♆ Tadgang 100/100❤");

    private final Mobs mobs;
    private final RenderLimits.Handle limits;
    private Subscription need;
    private Set<Integer> hidden = Set.of();

    TadgangTags(FeatureContext context) {
        mobs = context.service(Mobs.class);
        limits = context.own(context.service(RenderLimits.class).apply(Limits.NONE));
        context.own((Subscription) () -> hide(false));
        context.on(MobsUpdated.class, ignored -> read());
    }

    void hide(boolean on) {
        if (on && need == null) need = mobs.need();
        if (on || need == null) return;
        need.close();
        need = null;
        apply(Set.of());
    }

    private void read() {
        if (need == null) return;
        apply(mobs.nameTags().stream().filter(tag -> TADGANG.compiled().matcher(tag.text()).matches())
                .map(tag -> tag.id()).collect(Collectors.toUnmodifiableSet()));
    }

    private void apply(Set<Integer> ids) {
        if (ids.equals(hidden)) return;
        hidden = ids;
        limits.set(ids.isEmpty() ? Limits.NONE : Limits.of(new Props(ids, Set.of(), Set.of(), Set.of(), false)));
    }
}
