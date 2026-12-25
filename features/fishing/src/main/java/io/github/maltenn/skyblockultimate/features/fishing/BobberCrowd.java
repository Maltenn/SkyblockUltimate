package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Local;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Props;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyInfo;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Leaves other players at your bobber undrawn, and the name tags of Tadgangs. Party members always stay. */
final class BobberCrowd {
    /** Source: Feesh HideTadgangNametags.kt; OBSERVED */
    static final TextPattern TADGANG = TextPattern.anchored("nametag.fishing.tadgang", "Tadgang",
            ".*\\[Lv1\\].*Tadgang.*", "[Lv1] Tadgang 100/100❤", "[Lv1] ♆ Tadgang 100/100❤");
    private static final String BOBBER = "minecraft:fishing_bobber";

    private final Mobs mobs;
    private final Party party;
    private final SkyblockState state;
    private final InstantSource clock;
    private final RenderLimits.Handle crowd, tags;
    private Subscription need, bodies;
    private long radius, linger, until;
    private Vec3 bobber;
    private Local shown = Local.NONE;
    private Set<Integer> hidden = Set.of();
    private boolean names;

    BobberCrowd(FeatureContext context) {
        mobs = context.service(Mobs.class);
        party = context.service(Party.class);
        state = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        var limits = context.service(RenderLimits.class);
        crowd = context.own(limits.apply(Limits.NONE));
        tags = context.own(limits.apply(Limits.NONE));
        context.own((Subscription) () -> follow(0, 0, false));
        context.on(MobsUpdated.class, ignored -> read());
    }

    /**
     * @param radius blocks around the bobber, zero draws everyone
     * @param linger seconds they stay hidden after the bobber is gone, so a recast does not flicker
     */
    void follow(long radius, long linger, boolean names) {
        this.radius = radius;
        this.linger = linger;
        this.names = names;
        if (radius > 0 && bodies == null) bodies = mobs.watchBodies(Set.of(BOBBER));
        if (radius == 0 && bodies != null) {
            bodies.close();
            bodies = null;
        }
        if ((radius > 0 || names) && need == null) need = mobs.need();
        if (radius == 0 && !names && need != null) {
            need.close();
            need = null;
        }
        if (radius == 0) bobber = null;
        players();
        if (!names) hide(Set.of());
    }

    private void read() {
        if (radius > 0) {
            long now = clock.millis();
            var own = mobs.bodies().stream().filter(b -> BOBBER.equals(b.type()) && b.variant().equals("own"))
                    .findFirst();
            if (own.isPresent()) {
                until = now + linger * 1000;
                Vec3 at = own.get().position();
                // The bobber bobs. Only a real move changes the place.
                if (bobber == null || bobber.distanceTo(at) >= 1) bobber = at;
            } else if (bobber != null && now >= until) {
                bobber = null;
            }
            players();
        }
        if (names) {
            hide(mobs.nameTags().stream().filter(tag -> TADGANG.compiled().matcher(tag.text()).matches())
                    .map(tag -> tag.id()).collect(Collectors.toUnmodifiableSet()));
        }
    }

    private void players() {
        Local next = bobber == null || radius == 0 ? Local.NONE : Local.players(
                new Box(bobber.add(-radius, -radius, -radius), bobber.add(radius, radius, radius)), members());
        if (next.equals(shown)) return;
        shown = next;
        crowd.set(next.equals(Local.NONE) ? Limits.NONE : Limits.of(next));
    }

    private Set<String> members() {
        return state.party().map(PartyInfo::others).orElse(List.of()).stream().map(m -> party.name(m.uuid()))
                .flatMap(Optional::stream).collect(Collectors.toUnmodifiableSet());
    }

    private void hide(Set<Integer> ids) {
        if (ids.equals(hidden)) return;
        hidden = ids;
        tags.set(ids.isEmpty() ? Limits.NONE : Limits.of(new Props(ids, Set.of(), Set.of(), Set.of(), false)));
    }
}
