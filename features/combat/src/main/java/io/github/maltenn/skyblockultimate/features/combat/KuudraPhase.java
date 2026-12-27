package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextLeaving;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.time.InstantSource;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * How far this Kuudra run is, for every Kuudra feature: {@link KuudraSupplies#PHASE}, the supplies brought in and
 * your own name. Not part of the supplies helper, because the ballista, the danger warnings, Fresh Tools and the
 * overview need the phase also when the player has switched that one off.
 */
final class KuudraPhase implements Feature {
    static final SharedReading<KuudraPhase> READING = new SharedReading<>(KuudraPhase::new);
    /** Everything known about the run, for the supplies helper. */
    static final ValueKey<SupplyRun.Snapshot> STATE = ValueKey.of("combat.kuudra_run", SupplyRun.Snapshot.class);

    /** What the next reader goes on from when the first one is switched off in the middle of a run. */
    private static final class Session {
        private final SupplyRun.Arena arena = new SupplyRun.Arena(CrateSpot.drops());
        private SupplyRun run;
        private SupplyRun.Phase last;
        private String server = "";
        private boolean left;

        private void begin() {
            run = new SupplyRun(arena);
        }
    }

    private static final Map<Values, Session> SESSIONS = new WeakHashMap<>();

    /**
     * Before the first line of a run nobody knows whether it has begun or the player came late. The supplies helper
     * looks for crates then and calls it the arrival. With it off the phase stays unknown, and the ballista card goes
     * by the name tags.
     */
    private static final Setting<Boolean> HELPER = Setting.toggle("combat.kuudra_supplies.enabled", true);

    private Values values;
    private Settings settings;
    private Triggers triggers;
    private Mobs mobs;
    private Session session;
    private Subscription watch;
    private ValuePublisher<String> phase;
    private ValuePublisher<Long> done, total, piles;
    private ValuePublisher<Boolean> carrying;
    private ValuePublisher<SupplyRun.Snapshot> state;
    private String self = "";

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        mobs = context.service(Mobs.class);
        var clock = context.service(InstantSource.class);
        session = SESSIONS.computeIfAbsent(values, ignored -> new Session());
        String server = values.get(SkyblockValues.SERVER).orElse("");
        if (session.run == null || session.left || !session.server.equals(server)) {
            session.begin();
            session.last = SupplyRun.Phase.ARRIVAL;
            session.left = false;
        }
        session.server = server;
        context.on(GameContextLeaving.class, ignored -> session.left = true);
        context.own(mobs.need());
        context.own((Subscription) this::stopWatching);
        phase = context.own(values.publish(KuudraSupplies.PHASE));
        done = context.own(values.publish(KuudraSupplies.DONE));
        total = context.own(values.publish(KuudraSupplies.TOTAL));
        piles = context.own(values.publish(KuudraSupplies.PILES));
        carrying = context.own(values.publish(KuudraSupplies.CARRYING));
        state = context.own(values.publish(STATE));
        var name = context.own(values.publish(KuudraSupplies.SELF));
        context.on(MobsUpdated.class, event -> {
            if (!event.self().equals(self)) {
                self = event.self();
                name.set(self);
            }
            mobs.player().ifPresent(player -> session.run.scan(
                    mobs.blocks(), mobs::holderYaw, mobs.nameTags(), player, clock.instant()));
            publish();
        });
        context.own(settings.onChange(HELPER, ignored -> publish()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), KuudraPatterns.ELLE, match -> {
            String line = match.group("text");
            if (session.last == SupplyRun.Phase.DONE
                    && KuudraPrePatterns.START.compiled().matcher(line).matches()) session.begin();
            session.run.elle(line, KuudraPatterns.tier(values));
            publish();
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.DOWN, match -> {
            session.run.finish();
            publish();
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.PICKED, match -> {
            session.run.picked(clock.instant());
            publish();
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.SLIPPED, match -> {
            session.run.emptyHands();
            publish();
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.CELL, match -> {
            if (!KuudraPatterns.fuelTier(values)) return;
            session.run.picked(clock.instant());
            publish();
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.FUEL, match -> {
            if (!KuudraPatterns.fuelTier(values) || !match.group("player").equalsIgnoreCase(self)) return;
            session.run.emptyHands();
            publish();
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.RECOVERED, match -> {
            session.run.recovered(match.group("player"), match.number("count"), match.number("total"), self);
            publish();
        }));
        publish();
    }

    private void stopWatching() {
        if (watch != null) watch.close();
        watch = null;
    }

    private void publish() {
        var now = session.run.snapshot();
        var current = now.phase();
        if (current.hauling() || current == SupplyRun.Phase.ARRIVAL) {
            if (watch == null) watch = mobs.watchBlocks(SupplyRun.PILE_BLOCKS);
        } else stopWatching();
        if (current != SupplyRun.Phase.ARRIVAL || settings.get(HELPER)) phase.set(current.id);
        else phase.clear();
        done.set(now.delivered());
        total.set(now.total());
        piles.set((long) now.piles().size());
        carrying.set(now.carrying());
        state.set(now);
        if (current != session.last) {
            session.last = current;
            triggers.fire(Id.of("combat.kuudra_phase"), Map.of("phase", current.id));
        }
    }
}
