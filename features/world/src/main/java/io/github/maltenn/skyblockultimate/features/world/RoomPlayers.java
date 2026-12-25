package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Local;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Veil;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyMember;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Leaves other players in one room or place undrawn, or fades them, while you are in it. Party members always stay: with
 * a party request on its way nobody is hidden until the answer, or two seconds have passed.
 */
final class RoomPlayers {
    private static final String PLAYER = "minecraft:player";
    private static final int WAIT_TICKS = 40, NAMES_EVERY = 20;

    private final FeatureContext context;
    private final Setting<Boolean> setting;
    /** Null where players are only ever left out. */
    private final Setting<String> look;
    private final Setting<Long> opacity;
    private final Settings settings;
    private final Mobs mobs;
    private RenderLimits.VeilHandle veil;
    private Veil shown = Veil.NONE;
    /** Bodies are read only while somebody may fade. */
    private Subscription bodies;
    private final Party party;
    private final RenderLimits.Handle limits;
    private Subscription wait, names;
    private List<PartyMember> members = List.of();
    private Set<String> keep = Set.of();
    private Box room;
    private boolean hiding, rosterKnown;

    RoomPlayers(FeatureContext context, Setting<Boolean> setting) {
        this(context, setting, null, null);
    }

    /** @param look a choice with {@code fade}  @param opacity percent of a faded player that stays */
    RoomPlayers(FeatureContext context, Setting<Boolean> setting, Setting<String> look, Setting<Long> opacity) {
        this.context = context;
        this.setting = setting;
        this.look = look;
        this.opacity = opacity;
        settings = context.service(Settings.class);
        mobs = context.service(Mobs.class);
        party = context.service(Party.class);
        limits = context.own(context.service(RenderLimits.class).apply(Limits.NONE));
        if (look != null) veil = context.own(context.service(RenderLimits.class).veil());
        context.own((Subscription) this::leave);
        context.on(PartyChanged.class, event -> {
            rosterKnown = true;
            members = event.party().others();
            if (room != null) hiding = true;
            keep = resolve();
            if (wait != null) hide();
            else apply();
        });
        context.own(settings.onChange(setting, ignored -> apply()));
        if (look == null) return;
        context.own(settings.onChange(look, ignored -> apply()));
        context.own(settings.onChange(opacity, ignored -> fade()));
        context.on(MobsUpdated.class, ignored -> fade());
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
        apply();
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
        boolean on = hiding && settings.get(setting);
        boolean fading = on && look != null && settings.get(look).equals("fade");
        limits.set(on && !fading ? Limits.of(Local.players(room, keep)) : Limits.NONE);
        if (fading && bodies == null) bodies = mobs.watchBodies(Set.of(PLAYER));
        if (!fading && bodies != null) {
            bodies.close();
            bodies = null;
        }
        fade();
    }

    /** Only real players whose name and account are known, so that nothing of the server's own fades. */
    private void fade() {
        if (bodies == null) {
            show(Veil.NONE);
            return;
        }
        var ids = new HashSet<Integer>();
        for (BodySeen body : mobs.bodies()) {
            if (!body.type().equals(PLAYER) || !body.variant().equals("real") || !room.contains(body.position())) continue;
            var profile = mobs.profile(body.id()).orElse(null);
            if (profile != null && !member(profile.uuid())) ids.add(body.id());
        }
        int percent = settings.get(opacity).intValue();
        // Most reads change nothing: no new rule then.
        if (ids.equals(shown.bodies()) && (ids.isEmpty() || percent == shown.opacity())) return;
        show(ids.isEmpty() ? Veil.NONE : new Veil(ids, percent, Set.of()));
    }

    private boolean member(String uuid) {
        for (PartyMember member : members) if (member.uuid().equals(uuid)) return true;
        return false;
    }

    private void show(Veil next) {
        if (veil == null || next.equals(shown)) return;
        shown = next;
        veil.set(next);
    }
}
