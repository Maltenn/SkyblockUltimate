package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.SessionCard;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.skyblock.ClockPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.time.ClockFormat;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "everyday.enchanted_clock")
public final class EnchantedClock implements Feature {
    private static final String ID = "everyday.enchanted_clock";
    private static final String LABEL = "charges";
    public static final Setting<Boolean> CARD = Setting.toggle(ID + ".card", true);
    public static final Setting<Boolean> ALERT = Setting.toggle(ID + ".alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false).onlyIf(ALERT);
    public static final Setting<Long> REPEAT = Setting.wholeNumber(ID + ".repeat_minutes", 0, 0, 60).more().onlyIf(ALERT);
    public static final Setting<Boolean> MINIONS = Setting.toggle(ID + ".minions", true).more();
    public static final Setting<Boolean> FACTORY = Setting.toggle(ID + ".chocolate_factory", true).more();
    public static final Setting<Boolean> FORGE = Setting.toggle(ID + ".forge", true).more();
    public static final Setting<Boolean> AGING = Setting.toggle(ID + ".aging", true).more();
    public static final Setting<Boolean> TRAINING = Setting.toggle(ID + ".pet_training", true).more();
    public static final Setting<Boolean> SITTER = Setting.toggle(ID + ".pet_sitter", true).more();
    public static final Setting<Boolean> GREENHOUSE = Setting.toggle(ID + ".greenhouse", true).more();

    public static final ValueKey<Long> READY = ValueKey.of("everyday.clock_ready", Long.class);
    public static final ValueKey<String> NEXT = ValueKey.of("everyday.clock_next", String.class);
    public static final ValueKey<Long> NEXT_AT = ValueKey.of("everyday.clock_next_at", Long.class);
    public static final ValueKey<Long> NEXT_LEFT = ValueKey.of("everyday.clock_next_left", Long.class);
    static final ValueKey<Element> VIEW = ValueKey.of(ID + "_view", Element.class);
    static final ValueKey<Element> DETAILS = ValueKey.of(ID + "_details", Element.class);

    private record Boost(String name, String ending, Setting<Boolean> toggle, String group, ValueKey<Long> left) {
        Boost(String name, String ending, Setting<Boolean> toggle) {
            this(name, ending, toggle, toggle.id().value().substring(ID.length() + 1));
        }

        Boost(String name, String ending, Setting<Boolean> toggle, String id) {
            this(name, ending, toggle, id.replace("_", ""), ValueKey.of("everyday.clock_" + id + "_left", Long.class));
        }
    }

    // Candidate menu labels only. Never use an item name as evidence for a chat ending.
    private static final List<Boost> BOOSTS = List.of(
            new Boost("Minions", "minions", MINIONS),
            new Boost("Chocolate Factory", "Chocolate Factory", FACTORY),
            new Boost("Forge", "forges", FORGE),
            new Boost("Aging Items", "aging items", AGING),
            new Boost("Pet Training", "training pets", TRAINING),
            new Boost("Pet Sitter", "pets being taken care of by Kat", SITTER),
            new Boost("Greenhouse", null, GREENHOUSE));

    private static String canonical(String name) {
        var match = ClockPatterns.ACTIVITY.compiled().matcher(name);
        if (match.matches()) {
            for (Boost boost : BOOSTS) if (match.group(boost.group) != null) return boost.name;
        }
        return name;
    }

    private record Reading(String name, ClockCharge charge, long time) {}
    private final List<Reading> pending = new ArrayList<>();
    private Map<String, ClockCharge> charges = new LinkedHashMap<>();
    private final Map<String, ValuePublisher<Long>> timers = new LinkedHashMap<>();
    private String profile;
    private boolean running;
    /** When a charge that still waits is named again, or 0. */
    private static final Kept<long[]> AGAIN = new Kept<>(() -> new long[1]);
    private Values values;
    private InstantSource clock;
    private Settings settings;
    private SessionCard session;
    private Scheduler scheduler;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private ValuePublisher<Long> ready, nextAt, nextLeft;
    private ValuePublisher<String> next;
    private ValuePublisher<Element> view, details;

    @Override
    public void activate(FeatureContext ctx) {
        clock = ctx.service(InstantSource.class);
        settings = ctx.service(Settings.class);
        session = SessionCard.of(ctx);
        scheduler = ctx.scheduler();
        alerts = ctx.service(Alerts.class);
        triggers = ctx.service(Triggers.class);
        tracker = ctx.service(Trackers.class).tracker(ctx.featureId());
        values = ctx.service(Values.class);
        AGAIN.open(ctx);
        ready = ctx.own(values.publish(READY));
        next = ctx.own(values.publish(NEXT));
        nextAt = ctx.own(values.publish(NEXT_AT));
        nextLeft = ctx.own(values.publish(NEXT_LEFT));
        view = ctx.own(values.publish(VIEW));
        details = ctx.own(values.publish(DETAILS));
        for (Boost boost : BOOSTS) {
            timers.put(boost.name, ctx.own(values.publish(boost.left)));
            ctx.own(settings.onChange(boost.toggle, ignored -> publish()));
        }
        ctx.own(settings.onChange(CARD, ignored -> publish()));
        ctx.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) {
                profile = null;
                pending.clear();
                charges.clear();
                publish();
            }
        });
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(this::identify)));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        ctx.own(ctx.service(ChatPatterns.class).on(ctx.featureId(), ClockPatterns.USED, match -> {
            for (Boost boost : BOOSTS) {
                if (!match.group("boost").equals(boost.ending)) continue;
                long now = clock.millis();
                record(new Reading(boost.name, ClockCharge.used(now), now));
                save();
                publish();
                if (settings.get(boost.toggle)) triggers.fire(Id.of("everyday.clock_used"), Map.of("boost", boost.name));
                break;
            }
        }));
        ctx.on(MenuChanged.class, event -> event.menu().ifPresent(m -> read(m, event.previous().orElse(null))));
        ctx.service(SkyblockState.class).menu().ifPresent(m -> read(m, null));
        ctx.own(ctx.service(MenuPanels.class).add(ctx.featureId(), contents ->
                contents.menu().filter(EnchantedClock::relevant).isPresent() ? panel() : Element.EMPTY));
        ctx.scheduler().every(20, this::tick);
        ctx.own(ctx.service(Hud.class).add(HudWidget.builder(ID).name("Enchanted Clock").hiddenByDefault()
                .placement(Placement.below(Id.of("everyday.beacon"), 4))
                .content(v -> v.get(HudWidget.EXPANDED).orElse(false)
                        ? v.get(DETAILS).orElse(v.get(VIEW).orElse(Element.EMPTY)) : v.get(VIEW).orElse(Element.EMPTY))
                .preview(VIEW, Ui.card(Ui.row("Clock ready", "Forge", Tone.SUCCESS))).build()));
    }

    private void identify(String id) {
        if (id.equals(profile)) return;
        profile = id;
        charges = ClockCharge.load(tracker.label(LABEL).orElse(""), clock.millis());
        if (!pending.isEmpty()) {
            pending.forEach(this::record);
            pending.clear();
            save();
        }
        publish();
    }

    private void save() {
        if (profile != null) tracker.setLabel(LABEL, ClockCharge.save(charges));
    }

    private void record(Reading reading) {
        if (profile == null) pending.add(reading);
        charges.put(reading.name, reading.charge.reconcile(charges.get(reading.name), reading.time));
    }

    private static boolean relevant(Menu menu) {
        return menu.type().equals("enchanted_clock");
    }

    private void read(Menu menu, Menu previous) {
        if (!relevant(menu)) return;
        alerts.settled("ready");
        long now = clock.millis();
        boolean changed = false;
        for (var item : menu.items()) {
            if (previous != null && relevant(previous) && previous.item(item.slot()).filter(item::equals).isPresent()) continue;
            ClockCharge charge = ClockCharge.read(item, now);
            if (charge == null) continue;
            String name = canonical(item.name().strip());
            if (name.isBlank() || name.contains("\n") || name.contains("\r")) continue;
            record(new Reading(name, charge, now));
            changed = true;
        }
        if (changed) {
            save();
            publish();
        }
    }

    private boolean enabled(String name) {
        for (Boost boost : BOOSTS) if (boost.name.equals(name)) return settings.get(boost.toggle);
        return true;
    }

    /** Names the charges that still wait, every so often until they are used. The first line is not from here. */
    private void remind() {
        if (profile == null) return;
        long wait = settings.get(REPEAT) * 60_000;
        long[] next = AGAIN.of(values);
        long now = clock.millis();
        List<String> waiting = new ArrayList<>();
        if (wait > 0 && settings.get(ALERT)) charges.forEach((name, charge) -> {
            if (charge.state() == ClockCharge.State.READY && charge.told() && enabled(name)) waiting.add(name);
        });
        if (waiting.isEmpty()) {
            next[0] = 0;
        } else if (next[0] == 0 || next[0] > now + wait) {
            next[0] = now + wait;
        } else if (now >= next[0]) {
            next[0] = now + wait;
            if (alerts.hold("ready", "Enchanted Clock ready", settings.get(SOUND))) return;
            alerts.line("Clock still ready · " + String.join(", ", waiting), 3);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        }
    }

    private void tick() {
        remind();
        if (!running) return;
        publish();
        if (profile == null) return;
        long now = clock.millis();
        List<String> news = new ArrayList<>();
        boolean changed = false;
        for (var entry : charges.entrySet()) {
            ClockCharge c = entry.getValue();
            if (!c.ready(now) || c.told()) continue;
            String name = entry.getKey();
            if (enabled(name)) {
                if (waitingForPeer(c, now)) continue;
                news.add(name);
            }
            entry.setValue(new ClockCharge(ClockCharge.State.READY, 0, false, true));
            changed = true;
        }
        if (changed) {
            save();
            running = charges.values().stream().anyMatch(c -> !c.told());
        }
        for (String name : news) triggers.fire(Id.of("everyday.clock_ready"), Map.of("boost", name));
        if (!news.isEmpty() && settings.get(ALERT)) {
            AGAIN.of(values)[0] = now + settings.get(REPEAT) * 60_000;
            session.unlessCarried(scheduler, SessionCard.CLOCK, () -> {
                if (alerts.hold("ready", "Enchanted Clock ready", settings.get(SOUND))) return;
                alerts.line("Enchanted Clock ready · " + String.join(", ", news), 3);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
            });
        }
    }

    private boolean waitingForPeer(ClockCharge due, long now) {
        if (due.at() == 0 || due.at() / 60000 != now / 60000) return false;
        for (var entry : charges.entrySet()) {
            long at = entry.getValue().at();
            if (at > now && at / 60000 == now / 60000 && enabled(entry.getKey())) return true;
        }
        return false;
    }

    private void publish() {
        long now = clock.millis();
        running = charges.values().stream().anyMatch(c -> !c.told());
        List<String> available = new ArrayList<>();
        List<String> charging = new ArrayList<>();
        List<Element> problems = new ArrayList<>();
        for (Boost boost : BOOSTS) {
            ClockCharge c = charges.get(boost.name);
            var timer = timers.get(boost.name);
            if (c == null || !settings.get(boost.toggle)) {
                timer.clear();
            } else if (c.ready(now)) {
                timer.set(0L);
                available.add(boost.name);
            } else if (c.at() > 0) {
                timer.set(c.left(now));
                charging.add(boost.name);
            } else {
                timer.clear();
                if (c.state() == ClockCharge.State.PROBLEM) problems.add(Ui.row(boost.name, "Problem"));
            }
        }
        if (charges.isEmpty()) ready.clear();
        else ready.set((long) available.size());
        charging.sort(Comparator.comparingLong(name -> charges.get(name).at()));
        ClockCharge first = charging.isEmpty() ? null : charges.get(charging.getFirst());
        if (first == null) {
            next.clear();
            nextAt.clear();
            nextLeft.clear();
        } else {
            next.set(charging.getFirst());
            nextAt.set(first.at() / 1000);
            nextLeft.set(first.left(now));
        }
        if (!settings.get(CARD) || available.isEmpty() && (first == null || first.left(now) > 3600)) {
            view.clear();
            details.clear();
            return;
        }
        List<Element> rows = new ArrayList<>();
        if (!available.isEmpty()) rows.add(Ui.row("Clock ready", String.join(", ", available), Tone.SUCCESS));
        if (first != null) rows.add(Ui.row(charging.getFirst(), "in " + IslandBeacon.duration(first.left(now))));
        view.set(Ui.card(Element.EMPTY, rows));
        rows.clear();
        for (String name : available) rows.add(Ui.row(name, "Ready", Tone.SUCCESS));
        for (String name : charging) rows.add(Ui.row(name, "in " + IslandBeacon.duration(charges.get(name).left(now))));
        rows.addAll(problems);
        details.set(Ui.card("Enchanted Clock", Element.column(Ui.ROW_GAP, rows)));
    }

    Element panel() {
        long now = clock.millis();
        var zone = ZoneId.systemDefault();
        String style = settings.get(ClockFormat.STYLE);
        var today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
        List<Element> lines = new ArrayList<>();
        charges.forEach((name, c) -> {
            if (!enabled(name)) return;
            String status;
            if (c.ready(now)) status = "Ready";
            else if (c.state() == ClockCharge.State.PROBLEM) status = "Problem";
            else if (c.at() == 0) status = "Charging";
            else {
                var date = Instant.ofEpochMilli(c.at()).atZone(zone);
                status = switch ((int) (date.toLocalDate().toEpochDay() - today.toEpochDay())) {
                    case 0 -> date.format(ClockFormat.of("HH:mm", style));
                    case 1 -> date.format(ClockFormat.of("HH:mm", style)) + " tomorrow";
                    default -> date.format(ClockFormat.of("HH:mm EEE", style));
                };
            }
            lines.add(Ui.row(name, status, c.ready(now) ? Tone.SUCCESS
                    : c.state() == ClockCharge.State.PROBLEM ? Tone.WARNING : Tone.NEUTRAL));
        });
        return lines.isEmpty() ? Element.EMPTY : Ui.card(Element.column(Ui.ROW_GAP, lines));
    }
}
