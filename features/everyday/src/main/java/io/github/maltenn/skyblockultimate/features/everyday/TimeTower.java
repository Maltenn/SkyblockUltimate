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
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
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
import java.util.Map;

@RegisterFeature(id = "everyday.time_tower")
public final class TimeTower implements Feature {
    private static final String ID = "everyday.time_tower";
    private static final String LABEL = "time_tower";
    public static final Setting<Boolean> TITLE = Setting.toggle(ID + ".title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", true);
    public static final Setting<Boolean> CHAT = Setting.toggle(ID + ".chat", false).more();
    public static final Setting<Boolean> CHARGE_ALERT = Setting.toggle(ID + ".charge_alert", false);
    public static final Setting<Boolean> FULL_ALERT = Setting.toggle(ID + ".full_alert", true);
    public static final Setting<Boolean> EXPIRED_ALERT = Setting.toggle(ID + ".expired_alert", true);
    public static final Setting<Long> FULL_REPEAT_MINUTES = Setting.wholeNumber(ID + ".full_repeat_minutes", 0, 0, 240);
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);

    public static final ValueKey<Long> CHARGES = ValueKey.of(ID + "_charges", Long.class);
    public static final ValueKey<Long> MAX = ValueKey.of(ID + "_max", Long.class);
    public static final ValueKey<Long> NEXT_CHARGE = ValueKey.of(ID + "_next_charge", Long.class);
    public static final ValueKey<Long> FULL_IN = ValueKey.of(ID + "_full_in", Long.class);
    public static final ValueKey<Long> ACTIVE = ValueKey.of(ID + "_active", Long.class);
    public static final ValueKey<Long> WASTED = ValueKey.of(ID + "_wasted", Long.class);
    public static final ValueKey<String> STATE = ValueKey.of(ID + "_state", String.class);
    public static final ValueKey<Boolean> KNOWN = ValueKey.of(ID + "_known", Boolean.class);
    private static final ValueKey<Boolean> SHOW = ValueKey.of(ID + "_show", Boolean.class);

    private ValuePublisher<Long> charges, max, next, fullIn, active, wasted;
    private ValuePublisher<String> state;
    private ValuePublisher<Boolean> known;
    private InstantSource clock;
    private Tracker tracker;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private SkyblockState sky;
    private final Map<String, TowerClock> profiles = new HashMap<>();
    private static final AcrossWarps<Map<String, Long>> REMINDED = new AcrossWarps<>(HashMap::new);
    private Map<String, Long> fullReminders;
    private TowerClock tower = new TowerClock();
    private String profile;
    private long baseline;
    private Long lastFull;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        sky = context.service(SkyblockState.class);
        Values values = context.service(Values.class);
        fullReminders = REMINDED.of(values);
        charges = context.own(values.publish(CHARGES));
        max = context.own(values.publish(MAX));
        next = context.own(values.publish(NEXT_CHARGE));
        fullIn = context.own(values.publish(FULL_IN));
        active = context.own(values.publish(ACTIVE));
        wasted = context.own(values.publish(WASTED));
        state = context.own(values.publish(STATE));
        known = context.own(values.publish(KNOWN));
        var show = context.own(values.publish(SHOW));
        show.set(settings.get(HUD));
        context.own(settings.onChange(HUD, show::set));
        clear();
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) {
                profile = null;
                tower = new TowerClock();
                clear();
            }
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(this::identify)));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::menu));
        sky.menu().ifPresent(this::menu);
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), TowerPatterns.ACTIVATED, m -> activated(Integer.parseInt(m.group("hours")))));
        context.own(chat.on(context.featureId(), TowerPatterns.EXPIRED, m -> update(true)));
        context.scheduler().every(20, () -> update(false));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Time Tower")
                .placement(Placement.below(Id.of("everyday.bits"), 4)).rows(1).content(TimeTower::content)
                .preview(STATE, "ready").preview(CHARGES, 2L).preview(MAX, 3L)
                .preview(NEXT_CHARGE, 18720L).preview(KNOWN, true).build()));
    }

    private void clear() {
        lastFull = null;
        baseline = 0;
        known.set(false);
        charges.clear();
        max.clear();
        next.clear();
        fullIn.clear();
        active.clear();
        wasted.clear();
        state.clear();
    }

    private void identify(String id) {
        if (id.equals(profile)) return;
        // Menu contents may precede the ID. Only write once Trackers has switched files.
        boolean pending = profile == null && tower.known();
        profile = id;
        if (pending) {
            profiles.put(id, tower);
            rememberFull(lastFull);
            save();
            return;
        }
        clear();
        tower = profiles.computeIfAbsent(id, key -> tracker.label(LABEL).map(TowerClock::load).orElseGet(TowerClock::new));
        lastFull = fullReminders.get(id);
        baseline = tower.wastedCharges;
        update(false);
    }

    private void rememberFull(Long time) {
        lastFull = time;
        if (profile == null) return;
        if (time == null) fullReminders.remove(profile);
        else fullReminders.put(profile, time);
    }

    private void save() {
        if (profile != null && tower.known()) tracker.setLabel(LABEL, tower.save());
    }

    private void menu(Menu menu) {
        var reading = TowerPatterns.read(menu);
        if (reading == null) return;
        long now = clock.millis();
        boolean wasActive = tower.activeUntil > 0;
        int before = tower.charges;
        tower.read(reading, now);
        if (!tower.known()) return;
        save();
        publish(now);
        reminders(now, before >= 0 && tower.charges > before, wasActive && tower.activeUntil == 0 && tower.charges > 0);
    }

    private void activated(int hours) {
        if (!tower.known()) return;
        long now = clock.millis();
        tower.activated(now, hours);
        rememberFull(null);
        save();
        publish(now);
        triggers.fire(Id.of(ID + "_activated"), Map.of("charges", (long) tower.charges));
    }

    private void update(boolean expiryChat) {
        if (!tower.known()) return;
        long now = clock.millis();
        long previousEnd = tower.activeUntil;
        long previousWaste = tower.wastedCharges;
        int before = tower.charges;
        var changes = expiryChat ? tower.expired(now) : tower.advance(now);
        // Fractional waste is recoverable from accountedAt. Avoid dirtying storage every second.
        if (before != tower.charges || previousEnd != tower.activeUntil || previousWaste != tower.wastedCharges) save();
        publish(now);
        reminders(now, changes.charge(), changes.expired());
    }

    private void reminders(long now, boolean charge, boolean expired) {
        if (tower.charges < tower.max && lastFull != null) rememberFull(null);
        if (tower.activeUntil > now) return;
        long count = tower.charges;
        boolean inMenu = sky.menu().filter(m -> TowerPatterns.MENU.equals(m.type())).isPresent();
        if (expired) {
            triggers.fire(Id.of(ID + "_expired"), Map.of("charges", count));
            if (settings.get(EXPIRED_ALERT)) {
                alert("Time Tower ended", Alerts.Sound.PING, "Time Tower ended: " + count + (count == 1 ? " charge left" : " charges left"));
            }
        }
        if (charge) {
            triggers.fire(Id.of(ID + "_charge"), Map.of("charges", count, "max", (long) tower.max));
            if (!inMenu && settings.get(CHARGE_ALERT)) {
                String message = "Time Tower charge ready (" + count + "/" + tower.max + ")";
                if (settings.get(CHAT)) alerts.chat(message);
                else alerts.line(message, 3);
            }
        }
        long repeat = settings.get(FULL_REPEAT_MINUTES) * 60000;
        if (count == tower.max && (lastFull == null || repeat > 0 && now - lastFull >= repeat)) {
            rememberFull(now);
            triggers.fire(Id.of(ID + "_full"), Map.of("charges", count));
            if (!inMenu && settings.get(FULL_ALERT)) {
                alert("Time Tower full", Alerts.Sound.BELL, "Time Tower: " + count + "/" + tower.max
                        + " charges, use one now (/cf)");
            }
        }
    }

    private void alert(String title, Alerts.Sound sound, String message) {
        if (settings.get(TITLE)) alerts.notice("minecraft:clock", title, 2);
        if (settings.get(SOUND)) alerts.sound(sound);
        if (settings.get(CHAT)) alerts.chat(message);
    }

    private void publish(long now) {
        charges.set((long) tower.charges);
        max.set((long) tower.max);
        active.set(seconds(tower.activeUntil, now));
        wasted.set(tower.wastedCharges - baseline);
        boolean full = tower.charges == tower.max;
        if (tower.nextChargeAt > 0) {
            long left = seconds(tower.nextChargeAt, now);
            next.set(left);
            fullIn.set(left + (tower.max - tower.charges - 1) * tower.rechargeMillis / 1000);
        } else {
            next.clear();
            if (full) fullIn.set(0L);
            else fullIn.clear();
        }
        state.set(tower.activeUntil > now ? "active" : full ? "full" : tower.charges > 0 ? "ready" : "charging");
        known.set(true);
    }

    private static long seconds(long deadline, long now) {
        return Math.max(0, deadline - now + 999) / 1000;
    }

    static Element content(ValueReader values) {
        if (!values.get(KNOWN).orElse(false) || !values.get(SHOW).orElse(true)) return Element.EMPTY;
        String count = values.get(CHARGES).orElseThrow() + "/" + values.get(MAX).orElseThrow();
        var time = values.get(NEXT_CHARGE).map(TimeTower::duration);
        return switch (values.get(STATE).orElse("")) {
            case "active" -> Ui.card(Ui.row("Time Tower", duration(values.get(ACTIVE).orElseThrow()) + " left", Tone.SUCCESS));
            case "full" -> Ui.card(Ui.row("Time Tower", count + " charges · full", Tone.WARNING));
            case "ready" -> Ui.card(Ui.row("Time Tower", count + " charges" + time.map(t -> " · next in " + t).orElse(""), Tone.INFO));
            case "charging" -> Ui.card(Ui.row("Time Tower", count + " charges" + time.map(t -> " · next in " + t).orElse(""), Tone.NEUTRAL));
            default -> Element.EMPTY;
        };
    }

    private static String duration(long seconds) {
        long minutes = seconds / 60;
        if (minutes == 0) return seconds + "s";
        if (minutes < 60) return minutes + "m";
        return minutes / 60 + "h" + (minutes % 60 == 0 ? "" : " " + minutes % 60 + "m");
    }
}
