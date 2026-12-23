package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Local;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyMember;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.world.Box;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Leaves other players in one puzzle room undrawn while you are in it. Party members always stay: with
 * a party request on its way nobody is hidden until the answer, or two seconds have passed.
 */
final class RoomPlayers {
    private static final int WAIT_TICKS = 40, NAMES_EVERY = 20;

    private final FeatureContext context;
    private final Setting<Boolean> setting;
    private final Party party;
    private final RenderLimits.Handle limits;
    private Subscription wait, names;
    private List<PartyMember> members = List.of();
    private Set<String> keep = Set.of();
    private Box room;
    private boolean hiding, rosterKnown;

    RoomPlayers(FeatureContext context, Setting<Boolean> setting) {
        this.context = context;
        this.setting = setting;
        party = context.service(Party.class);
        limits = context.own(context.service(RenderLimits.class).apply(Limits.NONE));
        context.own((Subscription) this::leave);
        context.on(PartyChanged.class, event -> {
            rosterKnown = true;
            members = event.party().others();
            if (room != null) hiding = true;
            keep = resolve();
            if (wait != null) hide();
            else apply();
        });
        context.own(context.service(Settings.class).onChange(setting, ignored -> apply()));
    }

    /** Moving race window. Use only the party information already received in this lobby. */
    void follow(Box box) {
        if (room == null) {
            context.service(SkyblockState.class).party().ifPresent(info -> {
                members = info.others();
                rosterKnown = true;
            });
            keep = resolve();
            names = context.scheduler().every(NAMES_EVERY, this::names);
            hiding = rosterKnown || !party.available();
        }
        if (box.equals(room)) return;
        room = box;
        apply();
    }

    /** You are in this room now. Cheap to repeat with the same box. */
    void enter(Box box) {
        if (box.equals(room)) return;
        boolean first = room == null;
        room = box;
        if (!first) {
            apply();
            return;
        }
        names = context.scheduler().every(NAMES_EVERY, this::names);
        // Asks Hypixel's own party packet, never chat.
        if (party.available() && party.refresh()) wait = context.scheduler().after(WAIT_TICKS, this::hide);
        else hide();
    }

    void leave() {
        if (room == null) return;
        room = null;
        hiding = false;
        if (wait != null) wait.close();
        if (names != null) names.close();
        wait = names = null;
        limits.set(Limits.NONE);
    }

    private void hide() {
        if (wait != null) wait.close();
        wait = null;
        hiding = room != null;
        apply();
    }

    /** A member who joins this lobby later gets a name only then. */
    private void names() {
        if (members.isEmpty()) return;
        var next = resolve();
        if (next.equals(keep)) return;
        keep = next;
        apply();
    }

    private Set<String> resolve() {
        var found = new HashSet<String>();
        for (var member : members) party.name(member.uuid()).ifPresent(found::add);
        return found;
    }

    private void apply() {
        boolean on = hiding && context.service(Settings.class).get(setting);
        limits.set(on ? Limits.of(Local.players(room, keep)) : Limits.NONE);
    }
}
