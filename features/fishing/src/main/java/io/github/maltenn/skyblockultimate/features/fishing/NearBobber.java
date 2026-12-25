package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Local;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyMember;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Leaves strangers around your bobber undrawn. Party members always stay: until the roster is known, or
 * a request for it had two seconds, nobody is hidden.
 */
final class NearBobber {
    private static final int EVERY = 5, WAIT_TICKS = 40, LINGER_TICKS = 60, ASK_TICKS = 1200;

    private final Settings settings;
    private final Party party;
    private final PlayerPosition position;
    private final RenderLimits.Handle limits;
    private List<PartyMember> members = List.of();
    private boolean roster;
    private int waited, gone, sinceAsked = ASK_TICKS;
    private Vec3 spot;
    private Limits applied = Limits.NONE;

    NearBobber(FeatureContext context) {
        settings = context.service(Settings.class);
        party = context.service(Party.class);
        position = context.service(PlayerPosition.class);
        limits = context.own(context.service(RenderLimits.class).apply(Limits.NONE));
        context.own((Subscription) this::clear);
        context.service(SkyblockState.class).party().ifPresent(info -> {
            roster = true;
            members = info.others();
        });
        context.on(PartyChanged.class, event -> {
            roster = true;
            members = event.party().others();
        });
        context.scheduler().every(EVERY, this::tick);
    }

    private void clear() {
        if (spot == null) return;
        spot = null;
        apply(Limits.NONE);
    }

    private void tick() {
        if (sinceAsked < ASK_TICKS) sinceAsked += EVERY;
        if (!settings.get(FishingClutter.PLAYERS)) {
            clear();
            return;
        }
        var bobber = position.bobber();
        if (bobber.isPresent()) {
            gone = 0;
            // Somebody can have joined the party since the last answer, also while you cast without a break.
            if (sinceAsked >= ASK_TICKS && party.available()) {
                sinceAsked = 0;
                party.refresh();
            }
            // A bobbing float must not make a new plan every time.
            if (spot == null || spot.distanceTo(bobber.get()) > .5) spot = bobber.get();
        } else if (spot != null && (gone += EVERY) >= LINGER_TICKS) {
            clear();
        }
        if (spot == null || !known()) return;
        double radius = settings.get(FishingClutter.PLAYER_RADIUS);
        var box = new Box(spot.add(-radius, -radius, -radius), spot.add(radius, radius, radius));
        var keep = members.stream().flatMap(m -> party.name(m.uuid()).stream()).collect(Collectors.toSet());
        apply(Limits.of(Local.players(box, keep)));
    }

    private void apply(Limits next) {
        if (next.equals(applied)) return;
        applied = next;
        limits.set(next);
    }

    private boolean known() {
        if (roster || !party.available()) return true;
        return waited >= WAIT_TICKS || (waited += EVERY) >= WAIT_TICKS;
    }
}
