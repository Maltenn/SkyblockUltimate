package io.github.maltenn.skyblockultimate.features.fishing;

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
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.fishing.GoldenFishClock.Limits;
import io.github.maltenn.skyblockultimate.features.fishing.GoldenFishClock.State;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Local lava landing and chat clock, with a mark on the fish ({@link FishMark}). No rod inference. */
@RegisterFeature(id = "fishing.golden_fish")
public final class GoldenFish implements Feature {
    private static final String PREFIX = "fishing.golden_fish.";
    public static final Setting<String> HUD = Setting.choice(PREFIX + "hud", "auto", "auto", "always", "off");
    public static final Setting<Long> EARLIEST_MINUTES = Setting.wholeNumber(PREFIX + "earliest_minutes", 8, 1, 30);
    public static final Setting<Long> LATEST_MINUTES = Setting.wholeNumber(PREFIX + "latest_minutes", 12, 1, 30);
    public static final Setting<Long> GOLD_BAIT_LEVEL = Setting.wholeNumber(PREFIX + "gold_bait_level", 0, 0, 10).main();
    public static final Setting<Long> BAIT_STEP_SECONDS = Setting.wholeNumber(PREFIX + "bait_step_seconds", 30, 0, 120);
    public static final Setting<Long> RECAST_LIMIT_SECONDS = Setting.wholeNumber(PREFIX + "recast_limit_seconds", 180, 30, 600);
    public static final Setting<Long> RECAST_WARN_SECONDS = Setting.wholeNumber(PREFIX + "recast_warn_seconds", 0, 0, 120);
    /** The card turns yellow this early even when the warning line is off. */
    private static final long CARD_WARN_SECONDS = 20;
    public static final Setting<Long> DESPAWN_SECONDS = Setting.wholeNumber(PREFIX + "despawn_seconds", 60, 10, 300);
    public static final Setting<Long> DESPAWN_WARN_SECONDS = Setting.wholeNumber(PREFIX + "despawn_warn_seconds", 10, 0, 60);
    public static final Setting<Boolean> SPAWN_ALERT = Setting.toggle(PREFIX + "spawn_alert", true);
    public static final Setting<Boolean> WEAK_ALERT = Setting.toggle(PREFIX + "weak_alert", true);
    public static final Setting<Boolean> WINDOW_ALERT = Setting.toggle(PREFIX + "window_alert", false);
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Boolean> MARK = Setting.toggle(PREFIX + "mark", true);
    public static final Setting<Boolean> STRANDED = Setting.toggle(PREFIX + "stranded", true).more();
    public static final Setting<Boolean> KEEP_ON_SERVER = Setting.toggle(PREFIX + "keep_on_server", false).more();

    public static final ValueKey<String> STATE = ValueKey.of("fishing.golden_state", String.class);
    public static final ValueKey<Long> SECONDS = ValueKey.of("fishing.golden_seconds", Long.class);
    public static final ValueKey<Long> EARLIEST_IN = ValueKey.of("fishing.golden_earliest_in", Long.class);
    public static final ValueKey<Long> LATEST_IN = ValueKey.of("fishing.golden_latest_in", Long.class);
    public static final ValueKey<Long> WINDOW_SHARE = ValueKey.of("fishing.golden_window_share", Long.class);
    public static final ValueKey<Long> CAST_LEFT = ValueKey.of("fishing.golden_cast_left", Long.class);
    public static final ValueKey<Long> DESPAWN_IN = ValueKey.of("fishing.golden_despawn_in", Long.class);
    public static final ValueKey<Long> HOOKS = ValueKey.of("fishing.golden_hooks", Long.class);
    public static final ValueKey<Boolean> ELIGIBLE = ValueKey.of("fishing.golden_eligible", Boolean.class);
    public static final ValueKey<String> PROBLEM = ValueKey.of("fishing.golden_problem", String.class);
    public static final ValueKey<Long> CAUGHT = ValueKey.of("fishing.golden_caught", Long.class);
    public static final ValueKey<Long> LAST_WAIT = ValueKey.of("fishing.golden_last_wait", Long.class);
    public static final ValueKey<Long> AVERAGE_WAIT = ValueKey.of("fishing.golden_average_wait", Long.class);
    private static final ValueKey<Card> CARD = ValueKey.of("fishing.golden_card", Card.class);

    private Settings settings;
    private Values values;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource time;
    private ValuePublisher<String> state;
    private ValuePublisher<Long> seconds;
    private ValuePublisher<Long> earliestIn;
    private ValuePublisher<Long> latestIn;
    private ValuePublisher<Long> windowShare;
    private ValuePublisher<Long> castLeft;
    private ValuePublisher<Long> despawnIn;
    private ValuePublisher<Long> hooks;
    private ValuePublisher<Boolean> eligible;
    private ValuePublisher<String> problem;
    private ValuePublisher<Long> caught;
    private ValuePublisher<Long> lastWait;
    private ValuePublisher<Long> averageWait;
    private ValuePublisher<Card> card;

    private static final Setting<Boolean> ENABLED = Setting.toggle(PREFIX + "enabled", true);

    /** The session of one profile. Every island change restarts the feature, so it lives outside. */
    private static final class Session {
        private final GoldenFishClock clock = new GoldenFishClock();
        private long catches;
        private boolean warnedCast;
        private boolean opened;
    }
    private static final AcrossWarps<Session> SESSION = new AcrossWarps<>(Session::new);

    /** Hooks before it is weak, SkyHanni GoldenFishTimer.kt. */
    private static final int HOOKS_NEEDED = 3;
    private static final int GOLD = 0xFFE0AF68, GREEN = 0xFF9ECE6A;

    private FishMark mark;
    private Session session;
    private GoldenFishClock clock;
    private Limits limits;
    private Card shown;
    private long fishWait = -1;
    private boolean water;
    private boolean warnedFish;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        state = context.own(values.publish(STATE));
        seconds = context.own(values.publish(SECONDS));
        earliestIn = context.own(values.publish(EARLIEST_IN));
        latestIn = context.own(values.publish(LATEST_IN));
        windowShare = context.own(values.publish(WINDOW_SHARE));
        castLeft = context.own(values.publish(CAST_LEFT));
        despawnIn = context.own(values.publish(DESPAWN_IN));
        hooks = context.own(values.publish(HOOKS));
        eligible = context.own(values.publish(ELIGIBLE));
        problem = context.own(values.publish(PROBLEM));
        caught = context.own(values.publish(CAUGHT));
        lastWait = context.own(values.publish(LAST_WAIT));
        averageWait = context.own(values.publish(AVERAGE_WAIT));
        card = context.own(values.publish(CARD));

        mark = new FishMark(context.service(Mobs.class),
                context.own(context.service(WorldShapes.class).add(List.of())), settings);
        context.own(mark::clear);
        context.on(MobsUpdated.class, ignored -> {
            Instant now = time.instant();
            mark.read(now);
            drawMark(now);
        });
        session = SESSION.of(values);
        clock = session.clock;
        context.own(() -> {
            if (!settings.get(ENABLED)) SESSION.forget(values);
        });
        // A surfaced fish always stays behind on its server.
        if (allowed() && (!settings.get(KEEP_ON_SERVER) || clock.up())) reset();
        context.own(values.observe(SkyblockValues.ISLAND, island -> {
            if (island.isPresent()) arrive();
        }));
        context.own(values.observe(SkyblockValues.PROFILE_MODE, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            // Empty only means that the connection is going away.
            Session next = id.isEmpty() ? session : SESSION.of(values, id.get());
            if (next == session) return;
            session = next;
            clock = next.clock;
            reset();
            for (var publisher : List.of(state, seconds, earliestIn, latestIn, windowShare, castLeft, despawnIn,
                    hooks, eligible, problem, caught, lastWait, averageWait, card)) publisher.clear();
        }));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> {
            if (!settings.get(KEEP_ON_SERVER)) {
                reset();
                publish(time.instant());
            }
        }));
        context.own(values.observe(SkyblockValues.BOBBER_LIQUID, liquid -> liquid.ifPresent(this::landed)));

        ChatPatterns chat = context.service(ChatPatterns.class);
        Id owner = context.featureId();
        context.own(chat.on(owner, GoldenFishPatterns.SPAWN, match -> spawn()));
        context.own(chat.on(owner, GoldenFishPatterns.HOOKED, match -> {
            if (!allowed()) return;
            Instant now = time.instant();
            clock.hooked(now);
            publish(now);
        }));
        context.own(chat.on(owner, GoldenFishPatterns.WEAK, match -> weak()));
        context.own(chat.on(owner, GoldenFishPatterns.GONE, match -> end(false)));
        context.own(chat.on(owner, FishingTracker.TROPHY, match -> {
            if ("Golden Fish".equals(match.group("fish"))) end(true);
        }));

        for (Setting<?> setting : List.of(HUD, EARLIEST_MINUTES, LATEST_MINUTES, GOLD_BAIT_LEVEL,
                BAIT_STEP_SECONDS, RECAST_LIMIT_SECONDS, RECAST_WARN_SECONDS, DESPAWN_SECONDS,
                DESPAWN_WARN_SECONDS, SPAWN_ALERT, WEAK_ALERT, WINDOW_ALERT, TITLE, SOUND, MARK, STRANDED, KEEP_ON_SERVER)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        arrive();
        context.scheduler().every(20, this::tick);
        context.own(context.service(Hud.class).add(HudWidget.builder("fishing.golden_fish")
                .name("hud.fishing.golden_fish").placement(Placement.below(Id.of("fishing.trophy_collection"), 4))
                .takesTurns("fishing.tracker", 30).content(GoldenFish::content).activity(STATE, HOOKS)
                .happening(v -> v.get(CARD).filter(c -> c.phase == State.SPAWNED || c.phase == State.WEAK).isPresent())
                .preview(STATE, "window").preview(SECONDS, 552L).preview(WINDOW_SHARE, 30L).preview(CAST_LEFT, 125L)
                .preview(CARD, new Card(State.WINDOW, 552, 0, 168, 30, 125, 20, -1, 10, 0, "", -1, -1, 0, 0, 0))
                .build()));
    }

    private boolean allowed() {
        return switch (values.get(SkyblockValues.ISLAND).orElse("")) {
            case "crimson_isle" -> true;
            case "private_island", "dynamic" -> settings.get(STRANDED)
                    && values.get(SkyblockValues.PROFILE_MODE).orElse("").equals("Stranded");
            default -> false;
        };
    }

    private void arrive() {
        // The card itself is hidden off-island. Explain an interrupted clock once.
        if (!allowed() && !clock.idle() && !settings.get(HUD).equals("off")) {
            alerts.line("Golden Fish clock reset: not on the Crimson Isle", 3);
        }
        refresh();
    }

    /** Heads are read only from the moment a fish can surface. */
    private void follow(Instant now) {
        State phase = clock.state(now, limits);
        mark.follow(settings.get(MARK) && allowed()
                && (clock.up() || phase == State.WINDOW || phase == State.OVERDUE));
    }

    private void drawMark(Instant now) {
        if (!clock.up()) return;
        boolean reel = clock.state(now, limits) == State.WEAK || clock.hooks() >= HOOKS_NEEDED;
        mark.draw((reel ? "Reel in!" : "Golden Fish · " + clock.hooks() + "/" + HOOKS_NEEDED + " hooks")
                + " · " + format(clock.despawnIn(now, limits)) + " left", reel ? GREEN : GOLD);
    }

    private void reset() {
        clock.reset();
        mark.clear();
        water = session.warnedCast = warnedFish = session.opened = false;
        fishWait = -1;
        shown = null;
        card.clear();
    }

    private void refresh() {
        limits = Limits.adjusted(settings.get(EARLIEST_MINUTES), settings.get(LATEST_MINUTES),
                settings.get(GOLD_BAIT_LEVEL), settings.get(BAIT_STEP_SECONDS),
                settings.get(RECAST_LIMIT_SECONDS), settings.get(DESPAWN_SECONDS));
        if (!allowed()) reset();
        publish(time.instant());
    }

    private void landed(String liquid) {
        if (!allowed()) return;
        Instant now = time.instant();
        expire(now);
        water = liquid.equals("water");
        if (liquid.equals("lava")) {
            clock.cast(now);
            session.warnedCast = false;
        }
        publish(now);
    }

    private void spawn() {
        if (!allowed() || clock.up()) return;
        Instant now = time.instant();
        expire(now);
        fishWait = clock.elapsed(now);
        clock.spawned(now);
        mark.spawned(now);
        publish(now);
        if (settings.get(SPAWN_ALERT)) announce("Golden Fish!", Alerts.Sound.MOB);
        triggers.fire(Id.of("fishing.golden_spawned"), Map.of("wait", fishWait));
    }

    private void weak() {
        if (!allowed()) return;
        Instant now = time.instant();
        if (clock.state(now, limits) == State.WEAK) return;
        clock.weak(now);
        publish(now);
        if (settings.get(WEAK_ALERT)) announce("Reel it in!", Alerts.Sound.PING);
        triggers.fire(Id.of("fishing.golden_weak"), Map.of("hooks", clock.hooks()));
    }

    private void announce(String text, Alerts.Sound sound) {
        if (settings.get(TITLE)) alerts.asked("minecraft:tropical_fish", text, 2);
        else alerts.urgent(text, 3);
        if (settings.get(SOUND)) alerts.sound(sound);
    }

    private void end(boolean wasCaught) {
        if (!allowed()) return;
        Instant now = time.instant();
        long count = clock.hooks();
        long wait = fishWait;
        if (wasCaught) {
            clock.caught(now);
            session.catches++;
        } else {
            clock.escaped(now);
        }
        fishWait = -1;
        mark.ended(now);
        water = session.warnedCast = warnedFish = session.opened = false;
        publish(now);
        triggers.fire(Id.of("fishing.golden_ended"), Map.of("reason", wasCaught ? "caught" : "escaped",
                "hooks", count, "wait", wait));
    }

    private boolean expire(Instant now) {
        long elapsed = clock.elapsed(now);
        if (!clock.expire(now, limits)) return false;
        session.opened = false;
        publish(now);
        if (settings.get(RECAST_WARN_SECONDS) > 0) {
            alerts.asked("Golden Fish clock reset: no lava cast for " + format(limits.recast()), 3);
        }
        triggers.fire(Id.of("fishing.golden_lost"), Map.of("elapsed", elapsed));
        return true;
    }

    private void tick() {
        if (clock.idle()) return;
        Instant now = time.instant();
        if (expire(now)) return;
        publish(now);
        if (clock.up()) {
            long left = clock.despawnIn(now, limits);
            long warn = settings.get(DESPAWN_WARN_SECONDS);
            if (!warnedFish && warn > 0 && left <= warn) {
                warnedFish = true;
                alerts.urgent("Golden Fish leaves in " + left + "s", 3);
            }
            return;
        }
        long left = clock.castLeft(now, limits);
        if (!session.warnedCast && left <= settings.get(RECAST_WARN_SECONDS)) {
            session.warnedCast = true;
            alerts.urgent("Cast into lava: " + format(left) + " left", 3);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
        }
        if (!session.opened && clock.earliestIn(now, limits) == 0) {
            session.opened = true;
            if (settings.get(WINDOW_ALERT)) alerts.asked("Golden Fish can spawn now", 3);
            triggers.fire(Id.of("fishing.golden_window"), Map.of("earliest", limits.earliest()));
        }
    }

    private void publish(Instant now) {
        State phase = clock.state(now, limits);
        follow(now);
        drawMark(now);
        boolean here = allowed();
        boolean running = !clock.idle();
        boolean casting = running && !clock.up();
        long elapsed = clock.elapsed(now);
        long first = casting ? clock.earliestIn(now, limits) : -1;
        long last = casting ? clock.latestIn(now, limits) : -1;
        long share = casting ? clock.windowShare(now, limits) : -1;
        long left = casting ? clock.castLeft(now, limits) : -1;
        long leaves = clock.up() ? clock.despawnIn(now, limits) : -1;
        long warn = settings.get(RECAST_WARN_SECONDS);
        String issue = !here ? "off_island" : water ? "water" : !running ? "no_cast"
                : casting && left <= warn ? "recast" : "";
        long average = clock.averageWait();

        state.set(phase.name().toLowerCase(Locale.ROOT));
        eligible.set(here && running);
        problem.set(issue);
        caught.set(session.catches);
        set(seconds, elapsed);
        set(earliestIn, first);
        set(latestIn, last);
        set(windowShare, share);
        set(castLeft, left);
        set(despawnIn, leaves);
        set(hooks, clock.up() ? clock.hooks() : -1);
        set(lastWait, clock.lastWait());
        set(averageWait, average);

        String mode = settings.get(HUD);
        if (here && (mode.equals("always") || mode.equals("auto") && running)) {
            Card next = new Card(phase, elapsed, first, last, share, left, warn, leaves,
                    settings.get(DESPAWN_WARN_SECONDS), clock.hooks(), issue, clock.lastWait(), average,
                    clock.waitCount(), session.catches, settings.get(GOLD_BAIT_LEVEL) * settings.get(BAIT_STEP_SECONDS));
            if (!next.equals(shown)) card.set(next);
            shown = next;
        } else if (shown != null) {
            card.clear();
            shown = null;
        }
    }

    private static void set(ValuePublisher<Long> value, long number) {
        if (number < 0) value.clear();
        else value.set(number);
    }

    private record Card(State phase, long elapsed, long first, long last, long share, long left,
            long warn, long leaves, long danger, long hooks, String issue, long previous, long average,
            int samples, long caught, long saving) {}

    private static String format(long seconds) {
        return seconds < 0 ? "?" : SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
    }

    static Element content(ValueReader values) {
        // Read so that the HUD watches them: a change wakes the card for a moment.
        values.get(STATE);
        values.get(HOOKS);
        Card c = values.get(CARD).orElse(null);
        if (c == null) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        Element value;
        if (c.phase == State.SPAWNED || c.phase == State.WEAK) {
            value = Ui.value(c.phase == State.WEAK ? "Reel in" : "Up!", Tone.SUCCESS);
            if (c.phase == State.SPAWNED) rows.add(Ui.row("Hooks", c.hooks + "/" + HOOKS_NEEDED));
            rows.add(Ui.row("Leaves in", format(c.leaves), c.leaves <= c.danger ? Tone.DANGER : Tone.NEUTRAL));
        } else {
            boolean window = c.phase == State.WINDOW || c.phase == State.OVERDUE;
            value = Ui.value(c.elapsed < 0 ? "Not started" : "waited " + format(c.elapsed));
            Tone urgency = c.left < 0 ? Tone.NEUTRAL : c.left < 5 ? Tone.DANGER
                    : c.left <= Math.max(c.warn, CARD_WARN_SECONDS) ? Tone.WARNING : Tone.NEUTRAL;
            if (c.left >= 0) rows.add(Ui.row("Cast within", format(c.left), urgency));
            if (c.issue.equals("water")) rows.add(Ui.hint("Last cast was in water, use lava"));
            else if (c.left < 0) rows.add(Ui.hint("Cast into lava to start"));
            if (c.phase == State.WAITING) {
                rows.add(Ui.row("Earliest", "in " + format(c.first)));
                rows.add(Ui.row("Latest", "in " + format(c.last)));
                rows.add(Ui.meter((float) c.elapsed / (c.elapsed + c.last)));
            } else if (window) {
                rows.add(Ui.row("Spawn window", c.share + "% passed"));
                boolean late = c.phase == State.OVERDUE;
                rows.add(Ui.meter(c.share / 100f, late ? Tone.WARNING : Tone.ACCENT));
                if (late) rows.add(Ui.hint("Later than usual, keep casting"));
            }
        }
        if (c.previous >= 0) {
            rows.add(Ui.row("Last wait", format(c.previous)));
            rows.add(Ui.row("Avg of " + c.samples + (c.samples == 1 ? " wait" : " waits"), format(c.average)));
        }
        if (c.caught > 0) rows.add(Ui.row("Caught", Long.toString(c.caught)));
        if (c.saving > 0) rows.add(Ui.row("Gold Bait saves", format(c.saving)));
        return Ui.card(Ui.header("Golden Fish", value), rows);
    }
}
