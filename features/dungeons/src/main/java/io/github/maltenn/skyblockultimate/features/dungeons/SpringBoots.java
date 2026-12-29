package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.SpringCharge.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "dungeons.spring_boots", islands = {"dungeon"})
public final class SpringBoots implements Feature {
    private static final String ID = "dungeons.spring_boots";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<String> ALERT_WHERE = Setting.choice(ID + ".alert_where", "maxor", "maxor", "boss", "never");
    public static final Setting<Long> READY_STEPS = Setting.wholeNumber(ID + ".ready_steps", 5, 1, 40);
    public static final Setting<Long> READY_HEIGHT = Setting.wholeNumber(ID + ".ready_height", 0, 0, 80);
    public static final Setting<Boolean> TITLE = Setting.toggle(ID + ".title", true).onlyIfNot(ALERT_WHERE, "never");
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false).onlyIfNot(ALERT_WHERE, "never");
    public static final Setting<Long> GAP_MS = Setting.wholeNumber(ID + ".gap_ms", 700, 200, 2000);
    public static final Setting<Boolean> FORGET = Setting.toggle(ID + ".forget", false);

    public static final ValueKey<Boolean> CHARGING = ValueKey.of("dungeon.spring_charging", Boolean.class);
    public static final ValueKey<Long> STEPS = ValueKey.of("dungeon.spring_steps", Long.class);
    public static final ValueKey<Double> HEIGHT = ValueKey.of("dungeon.spring_height", Double.class);
    public static final ValueKey<Boolean> READY = ValueKey.of("dungeon.spring_ready", Boolean.class);
    public static final ValueKey<Double> LAST_JUMP = ValueKey.of("dungeon.spring_last_jump", Double.class);
    public static final ValueKey<Boolean> WINDOW = ValueKey.of("dungeon.spring_window", Boolean.class);

    private static final Set<String> IDS = Set.of(PLING, LAUNCH, EAT);
    private final SpringCharge charge = new SpringCharge();
    private FeatureContext context;
    private InstantSource clock;
    private Settings settings;
    private Sounds sounds;
    private PlayerPosition player;
    private Values values;
    private Triggers triggers;
    private Alerts alerts;
    private ValuePublisher<Boolean> charging, ready, window;
    private ValuePublisher<Long> steps;
    private ValuePublisher<Double> height, lastJump;
    private ValuePublisher<SpringCard> card;
    private SpringHeights heights;
    private Subscription watch, timeout, sampling;
    private boolean maxor, boss, alerted, pinging;
    private int displayed, level;
    private long hideAt;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        try {
            sounds = context.service(Sounds.class);
        } catch (IllegalStateException missing) {
            return;
        }
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        player = context.service(PlayerPosition.class);
        values = context.service(Values.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        charging = context.own(values.publish(CHARGING));
        steps = context.own(values.publish(STEPS));
        height = context.own(values.publish(HEIGHT));
        ready = context.own(values.publish(READY));
        lastJump = context.own(values.publish(LAST_JUMP));
        window = context.own(values.publish(WINDOW));
        card = context.own(values.publish(SpringCard.KEY));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).takesTurns("dungeons.tick_timers", 20).name("Spring Boots")
                .placement(Placement.below(Id.of("dungeons.splits"), 4)).show(Show.WHEN_ACTIVE)
                .activity(SpringCard.KEY).happening(v -> v.get(SpringCard.KEY).isPresent())
                .content(SpringCard::content).preview(SpringCard.KEY, new SpringCard(6, 18.5, false, .8f, false))
                .build()));

        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, m -> {
            if ("Maxor".equals(m.group("boss"))) phase(true);
        }));
        for (var cue : List.of(SplitCues.MAXOR.cue(), TickPatterns.STORM_DEFEATED, SplitCues.STORM.cue(),
                TickPatterns.NECRON_INTRO, SplitCues.GOLDOR.cue(), SplitCues.NECRON.cue())) {
            context.own(chat.on(context.featureId(), cue, m -> phase(false)));
        }
        context.own(chat.on(context.featureId(), SplitCues.END, m -> {
            boss = maxor = false;
            refresh();
        }));
        context.on(SoundHeard.class, this::hear);
        context.on(ConnectionSample.class, sample -> {
            if (sample.fresh()) reset();
        });
        context.own(values.observe(SkyblockValues.SERVER, v -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, v -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, v -> reset()));
        context.own(values.observe(SkyblockValues.ARMOR_BOOTS, v -> equipment()));
        for (var option : List.of(HUD, READY_STEPS, READY_HEIGHT, GAP_MS, FORGET)) {
            context.own(settings.onChange(option, v -> configure()));
        }
        context.own((Subscription) this::releaseWatch);
        reset();
        configure();
    }

    private void reset() {
        charge.abort();
        boss = maxor = alerted = false;
        displayed = 0;
        hideAt = 0;
        if (timeout != null) timeout.close();
        timeout = null;
        stopSampling();
        lastJump.clear();
        var tracker = context.service(Trackers.class).tracker(context.featureId());
        heights = new SpringHeights(new SpringHeights.Store() {
            public long read(String key) { return (long) tracker.total(key); }
            public void write(String key, long value) { tracker.replace(key, value); }
        });
        updateWatch();
        card.clear();
        steps.clear();
        height.clear();
        window.clear();
        charging.clear();
        ready.clear();
    }

    private void configure() {
        if (settings.get(FORGET)) {
            heights.forget();
            lastJump.clear();
            settings.set(FORGET, false);
        }
        expire(clock.millis());
        refresh();
    }

    private void equipment() {
        updateWatch();
        refresh();
    }

    private void updateWatch() {
        boolean worn = values.get(SkyblockValues.ARMOR_BOOTS).filter(i -> "SPRING_BOOTS".equals(i.id())).isPresent();
        if (worn && sounds.available()) {
            if (watch == null) watch = sounds.watch(IDS);
        } else {
            releaseWatch();
            if (charge.abort() == Edge.ABORTED) hideAt = clock.millis() + 1000;
        }
    }

    private void releaseWatch() {
        if (watch != null) watch.close();
        watch = null;
    }

    private void phase(boolean crystals) {
        String floor = DungeonText.floor(DungeonText.lines(context.service(SkyblockState.class).sidebar()))
                .or(() -> values.get(DungeonRun.FLOOR)).orElse("");
        if (!floor.isEmpty() && !floor.equals("F7") && !floor.equals("M7")) return;
        if (crystals && boss) return;
        boss = true;
        maxor = crystals;
        refresh();
    }

    private void hear(SoundHeard sound) {
        // Relative sounds come from the interface, such as another alert's ping. The server never sends one.
        if (sound.relative() || pinging || watch == null || !sounds.available() || !IDS.contains(sound.id())) return;
        if (expire(sound.atMillis())) refresh();
        int before = charge.steps();
        var feet = player.feet();
        var edge = charge.hear(sound, feet, watch != null);
        switch (edge) {
            case NONE -> { return; }
            case STEP -> {
                displayed = charge.steps();
                level = charge.level();
                hideAt = 0;
                if (before == 0) alerted = false;
                if (timeout == null) timeout = context.scheduler().every(1, this::checkTimeout);
            }
            case ABORTED, LAUNCHED -> {
                hideAt = sound.atMillis() + 1000;
                if (edge == Edge.LAUNCHED) measure(before, feet, sound.atMillis());
            }
        }
        refresh();
        if (!alerted && charge.steps() == mark() && switch (settings.get(ALERT_WHERE)) {
            case "maxor" -> maxor;
            case "boss" -> boss;
            default -> false;
        }) {
            alerted = true;
            Double blocks = heights.blocks(displayed);
            triggers.fire(Id.of("dungeon.spring_ready"), blocks == null ? Map.of("steps", (long) displayed)
                    : Map.of("steps", (long) displayed, "height", blocks));
            if (settings.get(TITLE)) alerts.title("Boots ready", 1.5);
            if (settings.get(SOUND)) {
                // PING itself can synchronously play a relative note-block pling.
                pinging = true;
                try { alerts.sound(Alerts.Sound.PING); }
                finally { pinging = false; }
            }
        }
    }

    private boolean expire(long now) {
        long gap = settings.get(GAP_MS);
        boolean ended = charge.expire(now, gap) == Edge.ABORTED;
        if (ended) hideAt = charge.deadline(gap) + 1000;
        if (hideAt != 0 && now >= hideAt) {
            displayed = 0;
            hideAt = 0;
            timeout.close();
            timeout = null;
            return true;
        }
        return ended;
    }

    private void checkTimeout() {
        if (expire(clock.millis())) refresh();
    }

    private void stopSampling() {
        if (sampling != null) sampling.close();
        sampling = null;
    }

    private void measure(int count, Optional<Vec3> feet, long now) {
        stopSampling();
        var jump = new SpringJump(feet, now);
        if (jump.done()) return;
        sampling = context.scheduler().every(1, () -> {
            jump.sample(player.feet(), clock.millis());
            if (!jump.done()) return;
            stopSampling();
            if (jump.tenths() == 0) return;
            double blocks = jump.tenths() / 10.0;
            boolean record = heights.record(count, jump.tenths());
            lastJump.set(blocks);
            refresh();
            Map<String, Object> fields = Map.of("steps", (long) count, "height", blocks);
            triggers.fire(Id.of("dungeon.spring_jump"), fields);
            if (record) triggers.fire(Id.of("dungeon.spring_record"), fields);
        });
    }

    private long mark() {
        return heights.mark(settings.get(READY_STEPS), settings.get(READY_HEIGHT));
    }

    private void refresh() {
        int count = charge.steps();
        long target = mark();
        window.set(maxor);
        charging.set(count > 0);
        ready.set(count >= target);
        if (count == 0) steps.clear();
        else steps.set((long) count);
        Double blocks = heights.blocks(count);
        if (blocks == null) height.clear();
        else height.set(blocks);
        Double own = heights.blocks(displayed);
        if (displayed == 0 || !settings.get(HUD)) card.clear();
        else card.set(new SpringCard(displayed, own == null ? SpringHeights.known(level) : own, own == null,
                Math.min(1f, (float) displayed / target), maxor));
    }
}
