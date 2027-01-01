package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

@RegisterFeature(id = "everyday.connection", where = RegisterFeature.Where.HYPIXEL)
public final class ConnectionMonitor implements Feature {
    private static final String ID = "everyday.connection";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> ALERT = Setting.toggle(ID + ".alert", false);
    public static final Setting<Long> STALL = Setting.wholeNumber(ID + ".stall_ms", 600, 200, 5000);
    public static final Setting<Long> LAG_TPS = Setting.wholeNumber(ID + ".lag_tps", 15, 5, 19);
    public static final Setting<Long> PING_WARN = Setting.wholeNumber(ID + ".ping_warn", 250, 50, 2000);
    public static final Setting<Long> WINDOW_SECONDS = Setting.wholeNumber(ID + ".window_seconds", 10, 3, 60);

    public static final ValueKey<Double> TPS = ValueKey.of("connection.tps", Double.class);
    public static final ValueKey<Double> TPS_NOW = ValueKey.of("connection.tps_now", Double.class);
    public static final ValueKey<Double> SESSION_TPS = ValueKey.of("connection.session_tps", Double.class);
    public static final ValueKey<String> TPS_SOURCE = ValueKey.of("connection.tps_source", String.class);
    public static final ValueKey<String> PING_SOURCE = ValueKey.of("connection.ping_source", String.class);
    public static final ValueKey<String> STATE = ValueKey.of("connection.state", String.class);
    public static final ValueKey<String> LAST_CAUSE = ValueKey.of("connection.last_cause", String.class);
    public static final ValueKey<Long> PING = ValueKey.of("connection.ping", Long.class);
    public static final ValueKey<Long> JITTER = ValueKey.of("connection.jitter", Long.class);
    public static final ValueKey<Long> STALL_MS = ValueKey.of("connection.stall_ms", Long.class);
    public static final ValueKey<Long> SINCE_STALL = ValueKey.of("connection.since_stall", Long.class);
    public static final ValueKey<Long> NETWORK_STALLS = ValueKey.of("connection.network_stalls", Long.class);
    public static final ValueKey<Long> SERVER_STALLS = ValueKey.of("connection.server_stalls", Long.class);
    public static final ValueKey<Long> CLIENT_STALLS = ValueKey.of("connection.client_stalls", Long.class);
    private static final ValueKey<Long> LAST_LENGTH = ValueKey.of("connection.last_length", Long.class);
    private static final ValueKey<Long> LAG_LIMIT = ValueKey.of("connection.lag_limit", Long.class);
    private static final ValueKey<Long> PING_LIMIT = ValueKey.of("connection.ping_limit", Long.class);
    private static final ValueKey<Boolean> SHOW = ValueKey.of("connection.show", Boolean.class);
    private static final ValueKey<Boolean> MISSING = ValueKey.of("connection.missing", Boolean.class);

    private ValuePublisher<Double> tps, tpsNow, sessionTps;
    private ValuePublisher<String> tpsSource, pingSource, state, lastCause;
    private ValuePublisher<Long> ping, jitter, stallMs, sinceStall, networkStalls, serverStalls, clientStalls, lastLength, lagLimit, pingLimit;
    private ValuePublisher<Boolean> show, missing;

    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private PingStats stats;
    private ServerRate rate;
    private StallJudge judge;
    private Gate lag, high;
    private Long alerted;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        tps = context.own(values.publish(TPS));
        tpsNow = context.own(values.publish(TPS_NOW));
        sessionTps = context.own(values.publish(SESSION_TPS));
        tpsSource = context.own(values.publish(TPS_SOURCE));
        pingSource = context.own(values.publish(PING_SOURCE));
        state = context.own(values.publish(STATE));
        lastCause = context.own(values.publish(LAST_CAUSE));
        ping = context.own(values.publish(PING));
        jitter = context.own(values.publish(JITTER));
        stallMs = context.own(values.publish(STALL_MS));
        sinceStall = context.own(values.publish(SINCE_STALL));
        networkStalls = context.own(values.publish(NETWORK_STALLS));
        serverStalls = context.own(values.publish(SERVER_STALLS));
        clientStalls = context.own(values.publish(CLIENT_STALLS));
        lastLength = context.own(values.publish(LAST_LENGTH));
        lagLimit = context.own(values.publish(LAG_LIMIT));
        pingLimit = context.own(values.publish(PING_LIMIT));
        show = context.own(values.publish(SHOW));
        missing = context.own(values.publish(MISSING));
        show.set(settings.get(HUD));
        lagLimit.set(settings.get(LAG_TPS));
        pingLimit.set(settings.get(PING_WARN));
        context.own(settings.onChange(HUD, show::set));
        context.own(settings.onChange(LAG_TPS, lagLimit::set));
        context.own(settings.onChange(PING_WARN, pingLimit::set));
        stats = new PingStats();
        rate = new ServerRate();
        judge = new StallJudge();
        lag = new Gate();
        high = new Gate();
        alerted = null;
        state.set("unknown");
        context.on(ConnectionSample.class, this::accept);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Connection")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.BOSS_BAR),
                        Anchor.BOTTOM_CENTER, Anchor.TOP_CENTER, 0, 4, 1f))
                .rows(2).show(Show.WHEN_ACTIVE).activity(STATE, STALL_MS)
                .happening(ConnectionMonitor::happening).content(ConnectionMonitor::content)
                .preview(STATE, "network").preview(TPS, 19.8).preview(PING, 48L).preview(JITTER, 6L)
                .preview(LAST_CAUSE, "network").preview(STALL_MS, 1300L)
                .preview(SINCE_STALL, 40L).preview(NETWORK_STALLS, 2L).build()));
    }

    private static <T> void publish(ValuePublisher<T> publisher, T value) {
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    private static Double rounded(Double value) {
        return value == null ? null : Math.round(value * 10) / 10.0;
    }

    private void accept(ConnectionSample s) {
        long at = s.atMillis();
        if (s.fresh()) {
            lag = new Gate();
            high = new Gate();
        }
        rate.accept(s, settings.get(WINDOW_SECONDS));
        Long baseline = s.fresh() ? null : stats.ping();
        stats.accept(s);
        var stalls = judge.accept(s, settings.get(STALL), baseline == null ? stats.ping() : baseline);
        var last = judge.last();
        Double speed = rate.tps();
        Long latency = stats.ping();
        long floor = settings.get(LAG_TPS), limit = settings.get(PING_WARN);
        boolean slow = speed != null && speed < floor;
        boolean delayed = latency != null && latency > limit;
        publish(tps, rounded(speed));
        publish(tpsNow, rounded(rate.tpsNow()));
        publish(sessionTps, rounded(rate.sessionAverage()));
        publish(tpsSource, rate.source());
        publish(ping, latency);
        publish(jitter, stats.jitter());
        publish(pingSource, stats.source());
        publish(lastCause, last == null ? null : last.cause());
        publish(lastLength, last == null ? null : last.millis());
        publish(sinceStall, last == null ? null : (at - last.at()) / 1000);
        Long length = last == null ? null : last.millis();
        publish(stallMs, judge.waiting() == null ? length : judge.waiting());
        networkStalls.set(judge.network());
        serverStalls.set(judge.server());
        clientStalls.set(judge.client());
        missing.set(s.serverTicks() == null);
        state.set(judge.waiting() != null ? "waiting"
                : last != null && at - last.at() < 10_000 ? last.cause()
                : slow ? "slow_server" : delayed ? "high_ping"
                : speed == null && latency == null ? "unknown" : "good");

        if (judge.grace(at)) return;
        for (var stall : stalls) {
            triggers.fire(Id.of("connection.stall"), Map.of("cause", stall.cause(), "millis", stall.millis()));
            if (stall.cause().equals("network") || stall.cause().equals("server")) {
                alert(at, "Froze " + seconds(stall.millis()) + " · " + (stall.cause().equals("network") ? "your network" : "the server"));
            }
        }
        if (lag.fire(at, slow, speed != null && speed >= floor + 2, 5000)) {
            triggers.fire(Id.of("connection.server_lag"), Map.of("tps", rounded(speed)));
            alert(at, "Slow server: " + decimal(speed) + " of 20 TPS");
        }
        if (high.fire(at, delayed, latency != null && latency < limit, 10_000)) {
            triggers.fire(Id.of("connection.high_ping"), Map.of("ping", latency));
        }
    }

    private void alert(long at, String message) {
        if (settings.get(ALERT) && (alerted == null || at - alerted >= 30_000)) {
            alerted = at;
            alerts.chat(message);
            alerts.sound(Alerts.Sound.WARNING);
        }
    }

    /** Require uninterrupted evidence in either direction. Missing data breaks the streak. */
    private static final class Gate {
        private boolean armed = true;
        private Long start;

        boolean fire(long at, boolean bad, boolean recovered, long delay) {
            if (!(armed ? bad : recovered)) {
                start = null;
                return false;
            }
            if (start == null) start = at;
            if (at - start < (armed ? delay : 10_000)) return false;
            start = null;
            armed = !armed;
            return !armed;
        }
    }

    private static String decimal(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String seconds(long ms) {
        return decimal(ms / 1000.0) + "s";
    }

    static boolean happening(ValueReader values) {
        String state = values.get(STATE).orElse("unknown");
        return !state.equals("unknown") && !state.equals("good");
    }

    static Element content(ValueReader v) {
        if (!v.get(SHOW).orElse(true)) return Element.EMPTY;
        Double speed = v.get(TPS).orElse(null);
        Long latency = v.get(PING).orElse(null);
        long warn = v.get(PING_LIMIT).orElse(250L);
        Tone serverTone = speed == null ? Tone.NEUTRAL : speed < 10 ? Tone.DANGER : speed < v.get(LAG_LIMIT).orElse(15L) ? Tone.WARNING : Tone.NEUTRAL;
        Tone pingTone = latency == null ? Tone.NEUTRAL : latency > 2 * warn ? Tone.DANGER
                : latency > warn ? Tone.WARNING : Tone.NEUTRAL;
        long length = v.get(STALL_MS).orElse(0L);
        String pingText = latency == null ? "No ping yet" : latency
                + ("listed".equals(v.get(PING_SOURCE).orElse("")) ? " ms from tab list" : " ms ping");
        Element cause = switch (v.get(LAST_CAUSE).orElse("")) {
            case "network" -> Ui.chip("Network", Tone.WARNING);
            case "server" -> Ui.chip("Server", Tone.WARNING);
            case "client" -> Ui.chip("Your game", Tone.WARNING);
            case "unclear" -> Ui.chip("Unclear", Tone.NEUTRAL);
            default -> Element.EMPTY;
        };
        // The shared two-line layout counts the header as a line, so the title carries the ping: both
        // readings stay visible, each with one label.
        Element server = "waiting".equals(v.get(STATE).orElse(""))
                ? Ui.row("Server", "No answer · " + seconds(length), Tone.WARNING)
                : Ui.row("Server", speed == null ? "Not known yet" : decimal(speed) + " TPS", serverTone);
        long network = v.get(NETWORK_STALLS).orElse(0L), lag = v.get(SERVER_STALLS).orElse(0L);
        long game = v.get(CLIENT_STALLS).orElse(0L);
        var freezes = new StringJoiner(" · ");
        if (network > 0) freezes.add(network + " network");
        if (lag > 0) freezes.add(lag + " server");
        if (game > 0) freezes.add(game + " game");
        return Ui.card(Ui.header("Connection", Ui.value(pingText, pingTone)), List.of(
                server,
                speed == null ? Element.EMPTY : Ui.meter(speed.floatValue() / 20, serverTone == Tone.NEUTRAL ? Tone.SUCCESS : serverTone),
                v.get(MISSING).orElse(false) ? Ui.hint("Server speed cannot be read · /sbu status") : Element.EMPTY,
                latency == null ? Ui.hint("Open F3 network chart for exact ping") : Element.EMPTY,
                cause == Element.EMPTY ? Element.EMPTY : Ui.header("Froze " + seconds(v.get(LAST_LENGTH).orElse(length))
                        + " · " + SkyblockCalendar.countdown(v.get(SINCE_STALL).orElse(0L)) + " ago", cause),
                v.get(JITTER).filter(j -> latency != null).map(j -> Ui.row("Ping varies", "± " + j + " ms")).orElse(Element.EMPTY),
                v.get(SESSION_TPS).map(a -> Ui.row("Average here", decimal(a) + " TPS")).orElse(Element.EMPTY),
                v.get(DisplayMasks.STREAMER).isPresent() ? Element.EMPTY : v.get(SkyblockValues.SERVER).map(id -> Ui.row("Server name", id)).orElse(Element.EMPTY),
                freezes.length() == 0 ? Element.EMPTY : Ui.row("Freezes", freezes.toString())));
    }
}
