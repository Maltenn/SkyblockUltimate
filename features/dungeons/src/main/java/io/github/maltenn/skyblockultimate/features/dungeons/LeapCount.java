package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

/** How many of the team have leaped to you in the Floor 7 boss, for the Next card. It only looks at players the game draws anyway. */
@RegisterFeature(id = "dungeons.leap_count", islands = {"dungeon"})
public final class LeapCount implements Feature {
    private static final String ID = "dungeons.leap_count", PLAYER = "minecraft:player";
    public static final Setting<Boolean> ALERT = Setting.toggle(ID + ".alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);

    public static final ValueKey<Long> HERE = ValueKey.of("dungeon.leaped_to_you", Long.class);
    static final ValueKey<LeapGather.Count> COUNT = ValueKey.of("dungeon.leap_count", LeapGather.Count.class);

    private final LeapGather gather = new LeapGather();
    private Settings settings;
    private Values values;
    private Mobs mobs;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Long> here;
    private ValuePublisher<LeapGather.Count> count;
    private Subscription need, bodies;
    private LeapGather.Count shown;

    @Override public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        BossRoom.READING.join(context);
        TeamReading.READING.join(context);
        here = context.own(values.publish(HERE));
        count = context.own(values.publish(COUNT));
        context.own((Subscription) this::release);
        context.own(values.observe(BossRoom.PLACE, place -> {
            if (place.filter(p -> p.floor() == 7).isEmpty()) release();
            else if (need == null) {
                need = mobs.need();
                bodies = mobs.watchBodies(Set.of(PLAYER));
            }
        }));
        context.on(MobsUpdated.class, _ -> read());
    }

    private void read() {
        if (need == null) return;
        var feet = mobs.player().orElse(null);
        var team = values.get(MapMarks.ROSTER).map(MapMarks.Roster::mates).orElse(List.of());
        // A ghost can be neither waited for nor followed.
        boolean ghost = team.stream().anyMatch(m -> m.self() && m.state() == TeamBook.State.DEAD);
        var living = new TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
        for (var mate : team) if (!mate.self() && mate.living()) living.put(mate.name(), mate.name());
        if (feet == null || ghost || living.isEmpty()) {
            gather.reset();
            show(null);
            return;
        }
        var seen = new HashMap<String, Vec3>();
        for (var body : mobs.bodies()) {
            if (!body.type().equals(PLAYER) || !body.variant().equals("real")) continue;
            var name = mobs.profile(body.id()).map(p -> living.get(p.name())).orElse(null);
            if (name != null) seen.put(name, body.position());
        }
        var next = gather.update(feet, living.values(), seen, clock.millis());
        if (Objects.equals(next, shown)) return;
        if (next != null && next.all() && (shown == null || !shown.all())) complete(next.here().size());
        show(next);
    }

    private void complete(int team) {
        triggers.fire(Id.of("dungeon.all_leaped"), Map.of("players", (long) team));
        if (!settings.get(ALERT)) return;
        alerts.line(team == 1 ? "Your teammate is here" : "All " + team + " are here", 2);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private void show(LeapGather.Count next) {
        shown = next;
        if (next == null) {
            here.clear();
            count.clear();
        } else {
            here.set((long) next.here().size());
            count.set(next);
        }
    }

    private void release() {
        if (need != null) {
            bodies.close();
            need.close();
            bodies = need = null;
        }
        gather.reset();
        show(null);
    }
}
