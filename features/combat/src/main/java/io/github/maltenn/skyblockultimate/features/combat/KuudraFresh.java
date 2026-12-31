package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.Map;

@RegisterFeature(id = "combat.kuudra_fresh", islands = {"kuudras_hollow", "kuudra"})
public final class KuudraFresh implements Feature {
    private static final String PREFIX = "combat.kuudra_fresh.";
    public static final Setting<Boolean> ROW = Setting.toggle(PREFIX + "row", true);
    public static final Setting<Boolean> PARTY = Setting.toggle(PREFIX + "party", true);
    public static final Setting<Long> DURATION = Setting.wholeNumber(PREFIX + "duration_seconds", 10, 3, 30).onlyIf(PARTY);
    public static final Setting<Boolean> ALERT_SELF = Setting.toggle(PREFIX + "alert_self", false);

    public static final ValueKey<Long> COUNT = ValueKey.of("combat.kuudra_fresh_count", Long.class);
    public static final ValueKey<Long> SECONDS = ValueKey.of("combat.kuudra_fresh_seconds", Long.class);
    public static final ValueKey<Long> PARTY_SECONDS = ValueKey.of("combat.kuudra_fresh_party_seconds", Long.class);
    public static final ValueKey<String> LIST = ValueKey.of("combat.kuudra_fresh_list", String.class);
    static final ValueKey<Boolean> VISIBLE = ValueKey.of(PREFIX + "visible", Boolean.class);
    private static final Id STARTED = Id.of("combat.kuudra_fresh_started");
    private static final Id ENDED = Id.of("combat.kuudra_fresh_ended");

    private final FreshTimers timers = new FreshTimers();
    private FeatureContext context;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private Triggers triggers;
    private Subscription ticker;
    private String phase;
    private ValuePublisher<Long> count, seconds, partySeconds;
    private ValuePublisher<String> list;

    @Override
    public void activate(FeatureContext context) {
        KuudraPhase.READING.join(context);
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        count = context.own(values.publish(COUNT));
        seconds = context.own(values.publish(SECONDS));
        partySeconds = context.own(values.publish(PARTY_SECONDS));
        list = context.own(values.publish(LIST));
        var visible = context.own(values.publish(VISIBLE));
        visible.set(settings.get(ROW));
        context.own(settings.onChange(ROW, visible::set));
        phase = values.get(KuudraSupplies.PHASE).orElse("");
        context.own(values.observe(KuudraSupplies.PHASE, next -> phaseChanged(next.orElse(""))));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), KuudraFreshPatterns.SELF,
                match -> start("", match.number("seconds"))));
        context.own(chat.on(context.featureId(), KuudraFreshPatterns.PARTY, match -> {
            if (settings.get(PARTY)) start(match.group("player"), timers.partyDuration(settings.get(DURATION)));
        }));
    }

    private void phaseChanged(String next) {
        if (next.equals(phase)) return;
        if (next.equals("arrival") || next.equals("supplies") && phase.equals("done")) {
            reset();
        } else if (phase.equals("build")) {
            timers.endBuild();
            stop();
        }
        phase = next;
    }

    private void start(String player, long duration) {
        if (duration <= 0 || values.get(SkyblockValues.ISLAND).map(Islands::id)
                .filter("kuudras_hollow"::equals).isEmpty()) return;
        boolean self = player.isEmpty() || context.service(Party.class).localName()
                .filter(player::equalsIgnoreCase).isPresent();
        long now = clock.millis();
        if (ticker != null) refresh(now);
        boolean started = player.isEmpty() ? timers.own(duration, now) : timers.start(player, self, duration, now);
        if (ticker == null) ticker = context.scheduler().every(20, this::tick);
        publish(now);
        if (!started) return;
        triggers.fire(STARTED, Map.of("self", self, "seconds", duration));
        if (self && settings.get(ALERT_SELF)) context.service(Alerts.class).asked("Fresh Tools · " + duration + "s", 1.5);
    }

    private void tick() {
        refresh(clock.millis());
    }

    private void refresh(long now) {
        var ended = timers.expire(now);
        publish(now);
        for (boolean self : ended) triggers.fire(ENDED, Map.of("self", self));
    }

    private void publish(long now) {
        var active = timers.active(now);
        if (active.isEmpty()) {
            stop();
            return;
        }
        count.set((long) active.size());
        list.set(FreshTimers.label(active));
        if (active.getFirst().self()) seconds.set(active.getFirst().seconds());
        else seconds.clear();
        if (!active.getLast().self()) partySeconds.set(active.getLast().seconds());
        else partySeconds.clear();
    }

    private void reset() {
        timers.clear();
        stop();
    }

    private void stop() {
        if (ticker != null) ticker.close();
        ticker = null;
        count.clear();
        seconds.clear();
        partySeconds.clear();
        list.clear();
    }
}
