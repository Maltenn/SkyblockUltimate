package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "everyday.jerry")
public final class HiddenJerry implements Feature {
    private static final String ID = "everyday.jerry";
    private static final String LABEL = "jerry_clock";
    private static final ValueKey<Boolean> KNOWN = ValueKey.of("mayor.known", Boolean.class);
    private static final ValueKey<Boolean> PERK = ValueKey.of("mayor.perk.jerrypocalypse.active", Boolean.class);
    private static final ValueKey<String> MAYOR = ValueKey.of("mayor.name", String.class);

    public static final Setting<Boolean> READY_TITLE = Setting.toggle(ID + ".ready_title", true);
    public static final Setting<Boolean> READY_SOUND = Setting.toggle(ID + ".ready_sound", false);
    public static final Setting<Boolean> READY_CHAT = Setting.toggle(ID + ".ready_chat", false).more();
    public static final Setting<Boolean> FOUND_SOUND = Setting.toggle(ID + ".found_sound", false).more();
    public static final Setting<Boolean> GOLDEN_ALERT = Setting.toggle(ID + ".golden_alert", true);
    public static final Setting<Boolean> LEARN = Setting.toggle(ID + ".learn", true).more();
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Long> COOLDOWN_SECONDS = Setting.wholeNumber(ID + ".cooldown_seconds", 360, 60, 1800);

    public static final ValueKey<String> STATE = ValueKey.of("jerry.state", String.class);
    public static final ValueKey<Long> COOLDOWN_LEFT = ValueKey.of("jerry.cooldown_left", Long.class);
    public static final ValueKey<Boolean> READY = ValueKey.of("jerry.ready", Boolean.class);
    public static final ValueKey<Long> SINCE_LAST = ValueKey.of("jerry.since_last", Long.class);
    public static final ValueKey<String> LAST_COLOUR = ValueKey.of("jerry.last_colour", String.class);
    public static final ValueKey<Long> COOLDOWN = ValueKey.of("jerry.cooldown", Long.class);
    public static final ValueKey<Boolean> COOLDOWN_LEARNED = ValueKey.of("jerry.cooldown_learned", Boolean.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("jerry.session", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("jerry.total", Long.class);
    public static final ValueKey<Long> GOLDEN = ValueKey.of("jerry.golden", Long.class);
    public static final ValueKey<Double> PER_HOUR = ValueKey.of("jerry.per_hour", Double.class);
    private static final ValueKey<Boolean> SHOW = ValueKey.of("jerry.show", Boolean.class);

    private ValuePublisher<String> state;
    private ValuePublisher<Long> cooldownLeft;
    private ValuePublisher<Boolean> ready;
    private ValuePublisher<Long> sinceLast;
    private ValuePublisher<String> lastColour;
    private ValuePublisher<Long> cooldown;
    private ValuePublisher<Boolean> cooldownLearned;
    private ValuePublisher<Long> session;
    private ValuePublisher<Long> total;
    private ValuePublisher<Long> golden;
    private ValuePublisher<Double> perHour;
    private ValuePublisher<Boolean> show;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private InstantSource time;
    private Alerts alerts;
    private Triggers triggers;
    private JerryClock clock = new JerryClock();
    private boolean identified;
    /** Proof that Jerry is around. It counts on the next island too, until another mayor is named. */
    private static final AcrossWarps<boolean[]> SEEN = new AcrossWarps<>(() -> new boolean[1]);
    private boolean[] seen;
    private boolean armed;
    private record Spawn(String colour, long millis) {}
    private final List<Spawn> pending = new ArrayList<>();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        seen = SEEN.of(values);
        time = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        state = context.own(values.publish(STATE));
        cooldownLeft = context.own(values.publish(COOLDOWN_LEFT));
        ready = context.own(values.publish(READY));
        sinceLast = context.own(values.publish(SINCE_LAST));
        lastColour = context.own(values.publish(LAST_COLOUR));
        cooldown = context.own(values.publish(COOLDOWN));
        cooldownLearned = context.own(values.publish(COOLDOWN_LEARNED));
        session = context.own(values.publish(SESSION));
        total = context.own(values.publish(TOTAL));
        golden = context.own(values.publish(GOLDEN));
        perHour = context.own(values.publish(PER_HOUR));
        show = context.own(values.publish(SHOW));
        show.set(settings.get(HUD));
        context.own(settings.onChange(HUD, show::set));
        context.own(this::save);
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) {
                save();
                identified = false;
                pending.clear();
                clock = new JerryClock();
                armed = false;
                publish();
            }
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(ignore -> load())));
        context.own(values.observe(KNOWN, ignore -> publish()));
        context.own(values.observe(PERK, ignore -> publish()));
        context.own(values.observe(MAYOR, name -> {
            name.filter(n -> !n.isBlank() && !"Jerry".equalsIgnoreCase(n)).ifPresent(n -> seen[0] = false);
            publish();
        }));
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) load();
        else publish();
        context.own(context.service(ChatPatterns.class).on(context.featureId(), JerryPatterns.FOUND,
                match -> JerryPatterns.colour(match).ifPresent(this::found)));
        context.scheduler().every(20, this::publish);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Hidden Jerry")
                .placement(Placement.below(Id.of("everyday.mayor"), 4)).rows(2).show(Show.WHEN_ACTIVE)
                .activity(STATE, LAST_COLOUR).happening(HiddenJerry::happening).content(HiddenJerry::content)
                .preview(STATE, "cooldown").preview(COOLDOWN_LEFT, 192L).preview(COOLDOWN, 360L)
                .preview(LAST_COLOUR, "blue").preview(SESSION, 3L).build()));
    }

    private void save() {
        if (identified && !clock.lastColour().isEmpty()) tracker.setLabel(LABEL, clock.save());
    }

    private void load() {
        identified = true;
        clock = tracker.label(LABEL).map(JerryClock::load).orElseGet(JerryClock::new);
        // The tracker still points at the previous profile between the name and ID lines.
        for (Spawn spawn : pending) {
            if (!duplicate(spawn.millis())) record(spawn.colour(), spawn.millis());
        }
        if (!pending.isEmpty()) save();
        pending.clear();
        armed = clock.remaining(time.millis(), duration()) > 0;
        publish();
    }

    private long duration() {
        return clock.cooldown(settings.get(COOLDOWN_SECONDS), settings.get(LEARN));
    }

    private boolean duplicate(long now) {
        long age = clock.since(now);
        return age >= 0 && age < 5;
    }

    private JerryClock.Found record(String colour, long now) {
        if (identified) {
            tracker.add("jerry_" + colour, 1);
            tracker.add("jerries", 1);
        } else {
            pending.add(new Spawn(colour, now));
        }
        return clock.found(colour, now, settings.get(COOLDOWN_SECONDS), settings.get(LEARN));
    }

    private long count() {
        return identified ? (long) tracker.session("jerries") : pending.size();
    }

    private void found(String colour) {
        seen[0] = true;
        long now = time.millis();
        if (duplicate(now)) {
            publish();
            return;
        }
        var spawn = record(colour, now);
        save();
        armed = true;
        publish();
        triggers.fire(Id.of("jerry.found"), Map.of("colour", colour, "gap_seconds", spawn.gapSeconds(), "session", count()));
        if (settings.get(FOUND_SOUND)) alerts.sound(Alerts.Sound.MOB);
        if ("golden".equals(colour)) {
            triggers.fire(Id.of("jerry.golden"), Map.of("session", count()));
            if (settings.get(GOLDEN_ALERT)) {
                alerts.notice("JERRY_BOX_GOLDEN|minecraft:villager_spawn_egg", "Golden Jerry!", 2.0);
                alerts.sound(Alerts.Sound.MOB);
            }
        }
    }

    private void publish() {
        long now = time.millis();
        long age = clock.since(now);
        long seconds = duration();
        long left = clock.remaining(now, seconds);
        boolean active = seen[0] || values.get(PERK).orElse(false);
        boolean off = !active && values.get(KNOWN).orElse(false);
        boolean visible = active || !off && age >= 0 && age < 1800;
        state.set(off ? "off" : !visible ? "unknown" : left > 0 ? "cooldown" : "ready");
        if (visible) cooldownLeft.set(left);
        else cooldownLeft.clear();
        ready.set(visible && left == 0);
        if (age < 0) {
            sinceLast.clear();
            lastColour.clear();
        } else {
            sinceLast.set(age);
            lastColour.set(clock.lastColour());
        }
        cooldown.set(seconds);
        cooldownLearned.set(seconds < settings.get(COOLDOWN_SECONDS));
        session.set(count());
        total.set(identified ? (long) tracker.total("jerries") : count());
        golden.set(identified ? (long) tracker.session("jerry_golden") : clock.total("golden"));
        perHour.set(identified ? Math.round(tracker.perHour("jerries") * 10) / 10.0 : 0.0);
        if (armed && left == 0) {
            armed = false;
            if (active) {
                triggers.fire(Id.of("jerry.ready"), Map.of("since_seconds", age));
                if (settings.get(READY_TITLE)) alerts.notice("JERRY_BOX_GREEN|minecraft:villager_spawn_egg", "Jerry ready", 1.5);
                if (settings.get(READY_SOUND)) alerts.sound(Alerts.Sound.PING);
                if (settings.get(READY_CHAT)) alerts.chat("Hidden Jerry can spawn again");
            }
        }
    }

    static boolean happening(ValueReader values) {
        String state = values.get(STATE).orElse("");
        return "cooldown".equals(state) || "ready".equals(state)
                && values.get(SINCE_LAST).orElse(Long.MAX_VALUE) < values.get(COOLDOWN).orElse(360L) + 120;
    }

    static Element content(ValueReader values) {
        if (!values.get(SHOW).orElse(true)) return Element.EMPTY;
        long left = values.get(COOLDOWN_LEFT).orElse(0L);
        Element detail = Element.EMPTY;
        long count = values.get(SESSION).orElse(0L);
        if (count > 0) {
            String colour = values.get(LAST_COLOUR).orElseThrow();
            detail = "golden".equals(colour) && values.get(SINCE_LAST).orElse(60L) < 60
                    ? Ui.chip("Golden", Tone.WARNING)
                    : Ui.row("This session", count + " found · last " + Character.toUpperCase(colour.charAt(0)) + colour.substring(1));
        }
        return switch (values.get(STATE).orElse("")) {
            case "cooldown" -> Ui.card(Ui.keyRow("Next Jerry", "in " + SkyblockCalendar.countdown(Duration.ofSeconds(left)), Tone.NEUTRAL),
                    Ui.meter(1 - (float) left / values.get(COOLDOWN).orElse(360L)), detail);
            case "ready" -> Ui.card(Ui.row("Jerry", "Ready", Tone.SUCCESS), detail);
            case "unknown" -> Ui.card(Ui.row("Jerry", "Waiting", Tone.NEUTRAL), detail);
            default -> Element.EMPTY;
        };
    }
}
