package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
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
import java.time.InstantSource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RegisterFeature(id = "everyday.beacon")
public final class IslandBeacon implements Feature {
    private static final String ID = "everyday.beacon";
    private static final String LABEL = "beacon";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> SHOW_STAT = Setting.toggle(ID + ".show_stat", true).more();
    public static final Setting<Boolean> LOW_ALERT = Setting.toggle(ID + ".low_alert", true);
    public static final Setting<Boolean> EMPTY_ALERT = Setting.toggle(ID + ".empty_alert", true);
    public static final Setting<Boolean> EMPTY_REMIND = Setting.toggle(ID + ".empty_remind", true);
    public static final Setting<Boolean> TITLE = Setting.toggle(ID + ".title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", true);
    public static final Setting<Boolean> CHAT = Setting.toggle(ID + ".chat", false).more();
    public static final Setting<Long> WARN_HOURS = Setting.wholeNumber(ID + ".warn_hours", 6, 0, 72).main();

    public static final ValueKey<Boolean> KNOWN = ValueKey.of(ID + "_known", Boolean.class);
    public static final ValueKey<Long> SECONDS_LEFT = ValueKey.of(ID + "_seconds_left", Long.class);
    public static final ValueKey<Long> ENDS_AT = ValueKey.of(ID + "_ends_at", Long.class);
    public static final ValueKey<String> STATE = ValueKey.of(ID + "_state", String.class);
    public static final ValueKey<String> STAT = ValueKey.of(ID + "_stat", String.class);
    public static final ValueKey<Long> TIER = ValueKey.of(ID + "_tier", Long.class);
    public static final ValueKey<Long> READ_AGO = ValueKey.of(ID + "_read_ago", Long.class);
    private static final ValueKey<Boolean> SHOW = ValueKey.of(ID + "_show", Boolean.class);
    private static final ValueKey<Boolean> INCLUDE_STAT = ValueKey.of(ID + "_include_stat", Boolean.class);

    private static final Optional<SlotDecoration> CHOSEN = Optional.of(SlotDecoration.highlight(0x6055FF55));
    private static final AcrossWarps<Set<String>> JOINED = new AcrossWarps<>(HashSet::new);
    private final Map<String, BeaconClock> profiles = new HashMap<>();
    private BeaconClock beacon = new BeaconClock();
    private String profile;
    /** The open list of beacon effects. */
    private Menu choosing;
    private boolean joinReminder;
    private InstantSource clock;
    private Tracker tracker;
    private SkyblockState sky;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Boolean> known;
    private ValuePublisher<Long> left, end, tier, age;
    private ValuePublisher<String> state, stat;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        sky = context.service(SkyblockState.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        known = context.own(values.publish(KNOWN));
        left = context.own(values.publish(SECONDS_LEFT));
        end = context.own(values.publish(ENDS_AT));
        tier = context.own(values.publish(TIER));
        age = context.own(values.publish(READ_AGO));
        state = context.own(values.publish(STATE));
        stat = context.own(values.publish(STAT));
        var show = context.own(values.publish(SHOW));
        var include = context.own(values.publish(INCLUDE_STAT));
        show.set(settings.get(HUD));
        include.set(settings.get(SHOW_STAT));
        context.own(settings.onChange(HUD, show::set));
        context.own(settings.onChange(SHOW_STAT, include::set));
        context.own(settings.onChange(WARN_HOURS, hours -> update()));
        clear();
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) {
                profile = null;
                beacon = new BeaconClock();
                joinReminder = false;
                clear();
            }
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(this::identify)));
        context.own(values.observe(SkyblockValues.PROFILE_MODE, mode -> {
            if (bingo()) clear();
            else publish(clock.millis());
        }));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.on(MenuChanged.class, event -> {
            choosing = event.menu().filter(BeaconPatterns::choosing).orElse(null);
            event.menu().ifPresent(this::menu);
        });
        choosing = sky.menu().filter(BeaconPatterns::choosing).orElse(null);
        sky.menu().ifPresent(this::menu);
        context.own(context.service(SlotOverlays.class).addMenuSlots(context.featureId(), (item, menu) ->
                choosing != null && menu.equals(choosing) && BeaconPatterns.active(item) ? CHOSEN : Optional.empty()));
        context.scheduler().every(20, this::update);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Beacon")
                .placement(Placement.below(Id.of("everyday.time_tower"), 4)).rows(1).content(IslandBeacon::content)
                .preview(KNOWN, true).preview(STATE, "active").preview(SECONDS_LEFT, 100800L)
                .preview(STAT, "+5 ✯ Magic Find").build()));
    }

    private boolean bingo() {
        return values.get(SkyblockValues.PROFILE_MODE).filter("Bingo"::equalsIgnoreCase).isPresent();
    }

    private void clear() {
        known.set(false);
        left.clear();
        end.clear();
        state.clear();
        stat.clear();
        tier.clear();
        age.clear();
    }

    private void identify(String id) {
        if (id.equals(profile)) return;
        BeaconClock pending = profile == null ? beacon : new BeaconClock();
        profile = id;
        clear();
        joinReminder = JOINED.of(values).add(id);
        beacon = profiles.computeIfAbsent(id, key -> tracker.label(LABEL).map(BeaconClock::load).orElseGet(BeaconClock::new));
        // Merge early contents with the saved clock so a late ID cannot re-arm a warning.
        if (pending.known()) {
            beacon.read(new BeaconPatterns.Reading(pending.secondsLeft(pending.readAt), pending.endsAt == 0,
                    pending.stat, pending.tier), pending.readAt);
            save();
        } else if (pending.stat != null) {
            beacon.stat = pending.stat;
            save();
        }
        joinReminder &= beacon.known() && beacon.secondsLeft(clock.millis()) == 0;
        publish(clock.millis());
    }

    private void save() {
        if (profile != null && beacon.known()) tracker.setLabel(LABEL, beacon.save());
    }

    private void menu(Menu menu) {
        if (bingo() || !Islands.own(values, "private_island")) return;
        var reading = BeaconPatterns.read(menu);
        long now = clock.millis();
        if (reading == null) {
            String selected = BeaconPatterns.activeStat(menu);
            if (selected == null || selected.isBlank() || selected.equals(beacon.stat)) return;
            beacon.stat = selected;
        } else {
            beacon.read(reading, now);
            if (beacon.secondsLeft(now) > 0) joinReminder = false;
        }
        save();
        publish(now);
        if (reading != null) fire("read", now);
    }

    private void fire(String event, long now) {
        triggers.fire(Id.of(ID + "_" + event), Map.of("seconds_left", beacon.secondsLeft(now),
                "stat", beacon.stat == null ? "" : beacon.stat));
    }

    private void publish(long now) {
        if (!beacon.known() || bingo()) return;
        beacon.lowSeconds = settings.get(WARN_HOURS) * 3600;
        left.set(beacon.secondsLeft(now));
        if (beacon.endsAt > now) end.set(beacon.endsAt / 1000);
        else end.clear();
        state.set(beacon.state(now));
        if (beacon.stat != null) stat.set(beacon.stat);
        if (beacon.tier != null) tier.set(beacon.tier.longValue());
        age.set(Math.max(0, now - beacon.readAt) / 1000);
        known.set(true);
    }

    private void update() {
        if (!beacon.known() || bingo()) return;
        long now = clock.millis();
        publish(now);
        if (profile == null) return;
        long seconds = beacon.secondsLeft(now);
        if (seconds > 0 && (seconds > beacon.lowSeconds || beacon.warnedFor != null)) return;
        if (seconds == 0 && beacon.expiredFor != null && !joinReminder) return;
        boolean muted = sky.menu().filter(BeaconPatterns::relevant).isPresent();
        if (seconds > 0) {
            beacon.warnedFor = beacon.endsAt;
            save();
            fire("low", now);
            if (!muted && settings.get(LOW_ALERT)) {
                alert("Beacon low · " + duration(seconds), Alerts.Sound.BELL, "Beacon power: " + duration(seconds) + " left");
            }
            return;
        }
        if (beacon.expiredFor == null) {
            long since = beacon.endsAt == 0 ? 0 : (now - beacon.endsAt) / 1000;
            beacon.expiredFor = beacon.endsAt;
            save();
            triggers.fire(Id.of(ID + "_empty"), Map.of("seconds_since", since));
            if (!muted && settings.get(EMPTY_ALERT)) {
                alert("Beacon out of power", Alerts.Sound.PING, "Your island Beacon ran out of power "
                        + (since == 0 ? "just now" : duration(since) + " ago"));
                joinReminder = false; // said just now
            }
        }
        if (joinReminder && !muted) {
            joinReminder = false;
            if (settings.get(EMPTY_REMIND)) {
                String message = "Island Beacon has no power";
                if (settings.get(CHAT)) alerts.chat(message);
                else alerts.line(message, 3);
            }
        }
    }

    private void alert(String title, Alerts.Sound sound, String message) {
        if (settings.get(TITLE)) alerts.notice("minecraft:beacon", title, 2);
        if (settings.get(SOUND)) alerts.sound(sound);
        if (settings.get(CHAT)) alerts.chat(message);
    }

    static String duration(long seconds) {
        if (seconds >= 86400) return seconds / 86400 + "d " + seconds / 3600 % 24 + "h";
        if (seconds >= 3600) return seconds / 3600 + "h " + seconds / 60 % 60 + "m";
        if (seconds >= 600) return seconds / 60 + "m";
        if (seconds >= 60) return seconds / 60 + "m " + seconds % 60 + "s";
        return seconds + "s";
    }

    static Element content(ValueReader values) {
        if (!values.get(KNOWN).orElse(false) || !values.get(SHOW).orElse(true)) return Element.EMPTY;
        String time = duration(values.get(SECONDS_LEFT).orElse(0L));
        return switch (values.get(STATE).orElse("")) {
            case "empty" -> Ui.card(Ui.row("Beacon", "Empty", Tone.DANGER));
            case "low" -> Ui.card(Ui.row("Beacon", time + " left", Tone.WARNING));
            case "active" -> Ui.card(Ui.row("Beacon", time + " left" + (values.get(INCLUDE_STAT).orElse(true)
                    ? values.get(STAT).map(text -> " · " + text).orElse("") : ""), Tone.NEUTRAL));
            default -> Element.EMPTY;
        };
    }
}
