package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.TimerClock.Mode.*;
import static io.github.maltenn.skyblockultimate.features.everyday.TimerClock.State.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RegisterFeature(id = "everyday.timers", where = RegisterFeature.Where.HYPIXEL)
public final class Timers implements Feature {
    private static final String ID = "everyday.timers";
    public static final Setting<Boolean> TITLE = Setting.toggle(ID + ".title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", true);
    public static final Setting<Boolean> TENTHS = Setting.toggle(ID + ".tenths", true).more();
    public static final Setting<Boolean> ZERO_ALERT = Setting.toggle(ID + ".zero_alert", true);
    public static final Setting<Boolean> BEST_ALERT = Setting.toggle(ID + ".best_alert", true);

    // Registration discovers public static Setting fields on the feature itself.
    static final TimerSlot A = TimerSlot.of("a", "stopwatch");
    public static final Setting<String> A_NAME = A.name;
    public static final Setting<String> A_MODE = A.mode;
    public static final Setting<Long> A_SECONDS = A.seconds;
    public static final Setting<Long> A_WARN_SECONDS = A.warnSeconds;
    public static final Setting<Boolean> A_REPEAT = A.repeat;
    public static final Setting<String> A_BEST = A.best;
    public static final Setting<String> A_START_ON = A.startOn;
    public static final Setting<String> A_STOP_ON = A.stopOn;
    public static final Setting<String> A_LAP_ON = A.lapOn;
    public static final Setting<String> A_START_CHAT = A.startChat;
    public static final Setting<String> A_STOP_CHAT = A.stopChat;
    public static final Setting<Boolean> A_RESTART = A.restart;
    public static final Setting<Boolean> A_TOGGLE = A.toggle;
    public static final Setting<Boolean> A_FINISH = A.finish;
    public static final Setting<Boolean> A_RESET = A.reset;

    static final TimerSlot B = TimerSlot.of("b", "countdown");
    public static final Setting<String> B_NAME = B.name;
    public static final Setting<String> B_MODE = B.mode;
    public static final Setting<Long> B_SECONDS = B.seconds;
    public static final Setting<Long> B_WARN_SECONDS = B.warnSeconds;
    public static final Setting<Boolean> B_REPEAT = B.repeat;
    public static final Setting<String> B_BEST = B.best;
    public static final Setting<String> B_START_ON = B.startOn;
    public static final Setting<String> B_STOP_ON = B.stopOn;
    public static final Setting<String> B_LAP_ON = B.lapOn;
    public static final Setting<String> B_START_CHAT = B.startChat;
    public static final Setting<String> B_STOP_CHAT = B.stopChat;
    public static final Setting<Boolean> B_RESTART = B.restart;
    public static final Setting<Boolean> B_TOGGLE = B.toggle;
    public static final Setting<Boolean> B_FINISH = B.finish;
    public static final Setting<Boolean> B_RESET = B.reset;

    static final TimerSlot C = TimerSlot.of("c", "stopwatch");
    public static final Setting<String> C_NAME = C.name;
    public static final Setting<String> C_MODE = C.mode;
    public static final Setting<Long> C_SECONDS = C.seconds;
    public static final Setting<Long> C_WARN_SECONDS = C.warnSeconds;
    public static final Setting<Boolean> C_REPEAT = C.repeat;
    public static final Setting<String> C_BEST = C.best;
    public static final Setting<String> C_START_ON = C.startOn;
    public static final Setting<String> C_STOP_ON = C.stopOn;
    public static final Setting<String> C_LAP_ON = C.lapOn;
    public static final Setting<String> C_START_CHAT = C.startChat;
    public static final Setting<String> C_STOP_CHAT = C.stopChat;
    public static final Setting<Boolean> C_RESTART = C.restart;
    public static final Setting<Boolean> C_TOGGLE = C.toggle;
    public static final Setting<Boolean> C_FINISH = C.finish;
    public static final Setting<Boolean> C_RESET = C.reset;

    private static final Setting<Boolean> ENABLED = Setting.toggle(ID + ".enabled", true);
    /** Longest gap between two Hypixel servers. Coming back later is a new visit. */
    private static final long TRANSFER_MILLIS = 60_000;

    private static final class Kept {
        final Map<String, TimerClock> clocks = new HashMap<>();
        final Map<String, Long> last = new HashMap<>();
        long leftAt;
    }

    private static final AcrossWarps<Kept> KEPT = new AcrossWarps<>(Kept::new);
    private Kept kept;
    private FeatureContext context;
    private Settings settings;
    private Values values;
    private InstantSource time;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private List<Slot> slots;
    private Subscription ticking, listening, chatting;
    // Carry the path across scheduled actions so mutual restart rules cannot loop forever.
    private List<Slot> chain = List.of();

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        time = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        kept = KEPT.of(values);
        if (time.millis() - kept.leftAt > TRANSFER_MILLIS) forget();
        context.own(() -> {
            kept.leftAt = time.millis();
            if (!settings.get(ENABLED)) forget();
        });
        slots = List.of(new Slot(A), new Slot(B), new Slot(C));
        slots.get(0).install(Placement.screen(Anchor.TOP_RIGHT, -8, 32));
        slots.get(1).install(Placement.below(Id.of("everyday.timer_a"), 4));
        slots.get(2).install(Placement.below(Id.of("everyday.timer_b"), 4));
        context.own(settings.onChange(TENTHS, ignored -> slots.forEach(s -> s.render(time.millis()))));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> slots.forEach(Slot::loadBest)));
        context.own(() -> { if (listening != null) listening.close(); });
        inputs();
        context.own(context.service(ModCommands.class).add(context.featureId(), "timer", new ModCommands.Command() {
            @Override public String run(String input) { return command(input); }
            @Override public List<String> suggest(String typed) { return suggestions(); }
        }));
    }

    private List<String> names() {
        List<String> names = new ArrayList<>();
        for (Slot slot : slots) names.add(slot.spec.letter);
        for (Slot slot : slots) names.add(slot.display);
        return names;
    }

    private List<String> suggestions() {
        List<String> lines = new ArrayList<>(List.of("5m"));
        for (String action : List.of("start", "pause", "lap", "finish", "reset")) {
            for (Slot slot : slots) {
                boolean custom = !slot.display.equals(slot.spec.fallback);
                lines.add(action + " " + (custom ? slot.display : slot.spec.letter));
            }
        }
        return lines;
    }

    private String command(String text) {
        TimerInput input = TimerInput.parse(text, names());
        if (input.action() == TimerInput.Action.LIST) {
            String list = String.join(" · ", slots.stream().map(Slot::status).toList());
            return slots.stream().anyMatch(s -> s.clock.state() == RUNNING || s.clock.state() == PAUSED) ? list
                    : list + " · start one with /sbu timer 4m";
        }
        Slot slot = pick(input);
        return switch (input.action()) {
            case START -> slot.startTyped(input.seconds());
            case TOGGLE -> {
                if (slot.clock.state() != RUNNING && slot.clock.state() != PAUSED) yield slot.display + " is not running";
                slot.toggle("command");
                yield slot.status();
            }
            case FINISH -> {
                if (slot.clock.state() != RUNNING && slot.clock.state() != PAUSED) yield slot.display + " is not running";
                slot.finish("command");
                // A stopwatch already shows its own line with the time.
                yield slot.clock.mode() == STOPWATCH ? "" : slot.display + " stopped";
            }
            case RESET -> {
                slot.reset("command");
                yield slot.display + " reset";
            }
            case LAP -> slot.lap("command");
            case LIST -> throw new IllegalStateException();
        };
    }

    /** Letters win over names. Without either, the one timer the action makes sense for. */
    private Slot pick(TimerInput input) {
        for (Slot slot : slots) if (slot.spec.letter.equalsIgnoreCase(input.slot())) return slot;
        for (Slot slot : slots) if (slot.display.equalsIgnoreCase(input.slot())) return slot;
        boolean starts = input.action() == TimerInput.Action.START;
        List<Slot> fitting = slots.stream().filter(slot -> {
            boolean busy = slot.clock.state() == RUNNING || slot.clock.state() == PAUSED;
            if (input.action() == TimerInput.Action.LAP) return slot.clock.state() == RUNNING && slot.clock.mode() == STOPWATCH;
            if (!starts) return busy;
            return !busy && (input.seconds() == TimerInput.NONE || slot.clock.mode() == COUNTDOWN);
        }).toList();
        if (starts && fitting.isEmpty()) {
            throw new IllegalArgumentException(input.seconds() == TimerInput.NONE ? "All timers are running. Stop one: /sbu timer finish a"
                    : "No free countdown. Name one: /sbu timer start a " + TimerFormat.compact(input.seconds()));
        }
        if (!starts && fitting.isEmpty()) throw new IllegalArgumentException(
                input.action() == TimerInput.Action.LAP ? "No stopwatch is running. Start one: /sbu timer start" : "No timer is running. Start one: /sbu timer 5m");
        if (!starts && fitting.size() > 1) throw new IllegalArgumentException("Which timer? Add a, b, c or its name");
        return fitting.getFirst();
    }

    private void forget() {
        kept.clocks.clear();
        kept.last.clear();
    }

    private <T> ValuePublisher<T> publish(ValueKey<T> key) {
        return context.own(values.publish(key));
    }

    private void inputs() {
        boolean needTriggers = false;
        boolean needChat = false;
        for (Slot slot : slots) {
            slot.readInputs();
            needTriggers |= slot.start != null || slot.stop != null || slot.split != null;
            needChat |= !slot.startText.isEmpty() || !slot.stopText.isEmpty();
        }
        if (needTriggers && listening == null) listening = triggers.listenAll(this::trigger);
        if (!needTriggers && listening != null) {
            listening.close();
            listening = null;
        }
        if (needChat && chatting == null) chatting = context.on(ChatReceived.class, this::chat);
        if (!needChat && chatting != null) {
            chatting.close();
            chatting = null;
        }
    }

    private void trigger(Id id, Map<String, Object> fields) {
        for (Slot slot : slots) {
            if (slot.spec.letter.equals(fields.get("slot")) || chain.contains(slot)) continue;
            boolean stop = id.equals(slot.stop);
            // A stop or a start says more than a lap, so it wins when both are the same event.
            boolean lap = !stop && id.equals(slot.split) && (slot.clock.state() == RUNNING || !id.equals(slot.start));
            if (stop || lap || id.equals(slot.start)) {
                List<Slot> path = new ArrayList<>(chain);
                if (path.isEmpty() && id.value().startsWith("timers.")) {
                    for (Slot origin : slots) {
                        if (origin.spec.letter.equals(fields.get("slot"))) path.add(origin);
                    }
                }
                path.add(slot);
                context.scheduler().after(1, () -> {
                    chain = path;
                    try {
                        if (lap) slot.lap("trigger");
                        else slot.automatic(stop, "trigger");
                    } finally {
                        chain = List.of();
                    }
                });
            }
        }
    }

    private void chat(ChatReceived event) {
        if (event.text().startsWith("[SBU]")) return;
        String line = event.text().toLowerCase(Locale.ROOT);
        for (Slot slot : slots) {
            boolean stop = !slot.stopText.isEmpty() && line.contains(slot.stopText);
            if (stop || (!slot.startText.isEmpty() && line.contains(slot.startText))) slot.automatic(stop, "chat");
        }
    }

    private void schedule() {
        boolean running = slots.stream().anyMatch(s -> s.clock.state() == RUNNING);
        if (running && ticking == null) ticking = context.scheduler().every(2, this::tick);
        if (!running && ticking != null) {
            ticking.close();
            ticking = null;
        }
    }

    private void tick() {
        long now = time.millis();
        for (Slot slot : slots) {
            if (slot.clock.state() == RUNNING) slot.advance(now);
        }
        schedule();
    }

    private static Id parse(String text) {
        if (text.isEmpty()) return null;
        try {
            return Id.of(text);
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    private static String matchText(String text) {
        String trimmed = text.strip();
        return trimmed.length() < 3 ? "" : trimmed.toLowerCase(Locale.ROOT);
    }

    private void announce(String message, Alerts.Sound sound) {
        if (settings.get(TITLE)) alerts.notice("minecraft:clock", message, 2);
        else alerts.urgent(message, 3);
        if (settings.get(SOUND)) alerts.sound(sound);
    }

    private final class Slot {
        final TimerSlot spec;
        final TimerClock clock;
        final ValuePublisher<String> state, name;
        final ValuePublisher<Long> seconds, runs, last, best;
        final ValuePublisher<Card> card;
        String label, kind, display, startText, stopText, invalid = "";
        Id start, stop, split;
        long record = -1, previous = -1, shownSeconds = -1, shownUnit = -1;
        boolean improved, recent;
        Long clicked;
        Subscription expiry;
        Card shown;

        Slot(TimerSlot spec) {
            this.spec = spec;
            clock = kept.clocks.computeIfAbsent(spec.letter, ignored -> new TimerClock());
            state = publish(spec.state);
            name = publish(spec.display);
            seconds = publish(spec.time);
            runs = publish(spec.runs);
            last = publish(spec.last);
            best = publish(spec.recordTime);
            card = publish(cardKey(spec));
            previous = kept.last.getOrDefault(spec.letter, -1L);
            if (previous >= 0) last.set(previous);
        }

        void install(Placement placement) {
            configure();
            loadBest();
            for (var key : List.of(spec.mode, spec.seconds, spec.warnSeconds, spec.repeat)) {
                context.own(settings.onChange(key, ignored -> configure()));
            }
            context.own(settings.onChange(spec.name, ignored -> loadBest()));
            context.own(settings.onChange(spec.best, ignored -> loadBest()));
            for (var key : List.of(spec.startOn, spec.stopOn, spec.lapOn, spec.startChat, spec.stopChat)) {
                context.own(settings.onChange(key, ignored -> inputs()));
            }
            button(spec.toggle, () -> toggle("setting"));
            button(spec.finish, () -> finish("setting"));
            button(spec.reset, () -> reset("setting"));
            context.own(context.service(Hud.class).add(HudWidget.builder("everyday.timer_" + spec.letter)
                    .name(spec.fallback).settings(ID).placement(placement).show(Show.WHEN_ACTIVE)
                    .hiddenByDefault().activity(spec.state).rows(2)
                    .happening(reader -> visible(spec, reader))
                    .content(reader -> content(spec, reader)).onClick(this::click)
                    .preview(cardKey(spec), preview(spec)).build()));
        }

        void button(Setting<Boolean> key, Runnable action) {
            if (settings.get(key)) settings.reset(key);
            context.own(settings.onChange(key, on -> {
                if (on) {
                    settings.reset(key);
                    action.run();
                }
            }));
        }

        void configure() {
            TimerClock.Mode mode = settings.get(spec.mode).equals("countdown") ? COUNTDOWN : STOPWATCH;
            if (clock.mode() != mode) {
                clicked = null;
                cancelExpiry();
            }
            clock.configure(mode, settings.get(spec.seconds) * 1000, settings.get(spec.warnSeconds) * 1000,
                    settings.get(spec.repeat));
            changed(time.millis());
        }

        void readInputs() {
            String from = settings.get(spec.startOn).strip();
            String to = settings.get(spec.stopOn).strip();
            start = parse(from);
            stop = parse(to);
            String on = settings.get(spec.lapOn).strip();
            split = parse(on);
            startText = matchText(settings.get(spec.startChat));
            stopText = matchText(settings.get(spec.stopChat));
            invalid = !from.isEmpty() && start == null ? "No event is called \"" + from + "\""
                    : !to.isEmpty() && stop == null ? "No event is called \"" + to + "\""
                    : !on.isEmpty() && split == null ? "No event is called \"" + on + "\"" : "";
            render(time.millis());
        }

        void loadBest() {
            display = spec.displayName(settings);
            name.set(display);
            kind = settings.get(spec.best);
            label = "best." + TimerBest.key(settings.get(spec.name), spec.letter) + "." + kind;
            long saved = kind.equals("off") ? -1
                    : tracker.label(label).map(s -> TimerBest.decode(s).orElse(-1)).orElse(-1L);
            improved = false;
            setBest(saved);
        }

        void setBest(long value) {
            record = value;
            if (value < 0) best.clear();
            else best.set(value);
            render(time.millis());
        }

        void click() {
            long now = time.millis();
            if (clicked != null && now >= clicked && now - clicked <= 400) {
                clicked = null;
                reset("click");
            } else {
                clicked = now;
                toggle("click");
            }
        }

        String status() {
            long now = time.millis();
            String shown = TimerFormat.clock(clock.mode() == COUNTDOWN ? clock.left(now) : clock.elapsed(now), false);
            return display + " " + switch (clock.state()) {
                case RUNNING -> shown;
                case PAUSED -> shown + " (paused)";
                case IDLE, DONE -> "ready";
            };
        }

        /** A typed length turns the slot into a countdown of that length. */
        String startTyped(long length) {
            if (length != TimerInput.NONE) {
                settings.set(spec.mode, "countdown");
                settings.set(spec.seconds, length);
            } else if (clock.state() == RUNNING) {
                return display + " is already running";
            }
            // A paused run would otherwise go on with its old length.
            if (length != TimerInput.NONE && clock.state() == PAUSED) clock.reset();
            start("command");
            return status();
        }

        void automatic(boolean stop, String source) {
            if (clock.mode() == COUNTDOWN && clock.state() == RUNNING && clock.left(time.millis()) == 0) {
                advance(time.millis());
            }
            if (stop) finish(source);
            else if (clock.state() != RUNNING || settings.get(spec.restart)) start(source);
        }

        void toggle(String source) {
            long now = time.millis();
            if (clock.state() != RUNNING) {
                start(source);
                return;
            }
            advance(now);
            if (clock.state() != RUNNING) return;
            clock.pause(now);
            changed(now);
            fire("paused", Map.of("slot", spec.letter, "name", display, "source", source,
                    "tenths", clock.elapsed(now) / 100));
        }

        void start(String source) {
            long now = time.millis();
            boolean resumed = clock.state() == PAUSED;
            cancelExpiry();
            clock.begin(now, source.equals("command") || source.equals("click") || source.equals("setting"));
            changed(now);
            fire("started", Map.of("slot", spec.letter, "name", display, "source", source,
                    "mode", settings.get(spec.mode), "resumed", resumed,
                    "seconds", clock.mode() == COUNTDOWN ? clock.length() / 1000 : 0L));
        }

        void reset(String source) {
            long now = time.millis();
            long tenths = clock.elapsed(now) / 100;
            cancelExpiry();
            clock.reset();
            changed(now);
            fire("reset", Map.of("slot", spec.letter, "name", display, "source", source, "tenths", tenths));
        }

        /** Ends a lap without stopping the run. The card and the finish line tell the times. */
        String lap(String source) {
            long now = time.millis();
            if (clock.mode() == COUNTDOWN) return display + " counts down. Laps need a stopwatch";
            if (clock.state() != RUNNING) return display + " is not running";
            var took = clock.lap(now);
            if (took.isEmpty()) return clock.laps().size() == TimerClock.MOST_LAPS ? "That was the last lap it keeps" : "";
            List<Long> laps = clock.laps();
            long before = laps.subList(0, laps.size() - 1).stream().mapToLong(Long::longValue).min().orElse(-1);
            boolean fastest = before >= 0 && took.getAsLong() < before;
            alerts.urgent("Lap " + laps.size() + "  " + TimerFormat.clock(took.getAsLong(), settings.get(TENTHS))
                    + (before < 0 ? "" : "  " + difference(took.getAsLong() - before)), 3);
            changed(now);
            fire("lap", Map.of("slot", spec.letter, "name", display, "source", source, "lap", (long) laps.size(),
                    "tenths", took.getAsLong() / 100, "total_tenths", clock.elapsed(now) / 100, "best", fastest));
            return "";
        }

        /** Against the fastest lap before it, so one look says whether this one was better. */
        private String difference(long millis) {
            return (millis < 0 ? "−" : "+") + TimerFormat.clock(Math.abs(millis), settings.get(TENTHS));
        }

        /** One chat line after a run with laps; hover it for every lap. */
        void tellLaps(String total) {
            List<Long> laps = clock.laps();
            if (laps.isEmpty()) return;
            boolean tenths = settings.get(TENTHS);
            long fastest = laps.stream().mapToLong(Long::longValue).min().orElse(0);
            long average = laps.stream().mapToLong(Long::longValue).sum() / laps.size();
            var each = new StringBuilder();
            long at = 0;
            for (int i = 0; i < laps.size(); i++) {
                at += laps.get(i);
                if (i > 0) each.append('\n');
                each.append("Lap ").append(i + 1).append("  ").append(TimerFormat.clock(laps.get(i), tenths))
                        .append("  at ").append(TimerFormat.clock(at, tenths));
                if (laps.get(i) == fastest) each.append("  fastest");
            }
            alerts.chat(display + " " + total + " · " + laps.size() + " laps · fastest " + TimerFormat.clock(fastest, tenths)
                    + " · average " + TimerFormat.clock(average, tenths), each.toString());
        }

        void finish(String source) {
            if (clock.mode() == COUNTDOWN) {
                if (clock.state() != IDLE || source.equals("setting")) reset(source);
                return;
            }
            if (clock.state() != RUNNING && clock.state() != PAUSED) return;
            long now = time.millis();
            var result = clock.finish(now);
            done(10000);
            if (result.isEmpty()) {
                changed(now);
                return;
            }
            previous = result.getAsLong() / 100;
            last.set(previous);
            kept.last.put(spec.letter, previous);
            long old = record;
            improved = TimerBest.better(kind, previous, old);
            if (improved) {
                tracker.setLabel(label, TimerBest.encode(previous));
                for (Slot slot : slots) {
                    if (label.equals(slot.label)) slot.setBest(previous);
                }
            }
            changed(now);
            String text = TimerFormat.clock(result.getAsLong(), settings.get(TENTHS));
            alerts.asked(display + " " + text, 3);
            tellLaps(text);
            if (improved && settings.get(BEST_ALERT)) announce(display + " best " + text, Alerts.Sound.LEVEL_UP);
            fire("finished", Map.of("slot", spec.letter, "name", display, "source", source,
                    "tenths", previous, "best", improved, "previous_best_tenths", old));
        }

        void cancelExpiry() {
            if (expiry != null) expiry.close();
            expiry = null;
            recent = false;
        }

        void done(long remaining) {
            recent = remaining > 0;
            if (recent) {
                expiry = context.scheduler().after((int) ((remaining + 49) / 50), () -> {
                    expiry = null;
                    recent = false;
                    render(time.millis());
                });
            }
        }

        void advance(long now) {
            long period = clock.length();
            long overdue = clock.elapsed(now) - period;
            boolean manual = clock.playerStarted();
            var edges = clock.advance(now);
            if (edges.isEmpty()) {
                long millis = clock.mode() == COUNTDOWN ? clock.left(now) : clock.elapsed(now);
                if (unit(millis) != shownUnit) render(now);
                return;
            }
            if (clock.state() == DONE) done(10000 - overdue);
            changed(now);
            for (var edge : edges) {
                if (edge == TimerClock.Edge.WARNING) {
                    long left = Math.min(settings.get(spec.warnSeconds), period / 1000);
                    alerts.urgent(display + " " + TimerFormat.compact(left) + " left", 2);
                    if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
                    fire("warning", Map.of("slot", spec.letter, "name", display, "seconds_left", left));
                } else {
                    if (settings.get(ZERO_ALERT)) {
                        announce(display + " done", Alerts.Sound.BELL);
                        if (manual) alerts.attention();
                    }
                    manual = false; // Further periods caught up in this tick started automatically.
                    fire("zero", Map.of("slot", spec.letter, "name", display, "seconds", period / 1000,
                            "repeat", settings.get(spec.repeat)));
                    period = clock.length();
                }
            }
        }

        void fire(String event, Map<String, Object> fields) {
            triggers.fire(Id.of("timers." + event), fields);
        }

        void changed(long now) {
            state.set(clock.state().name().toLowerCase(Locale.ROOT));
            runs.set(clock.runs());
            render(now);
            schedule();
        }

        long unit(long millis) {
            return millis < 3600000 && settings.get(TENTHS) ? millis / 100 : millis / 1000 * 10;
        }

        /** The newest three laps, newest first. */
        List<Lap> laps(boolean tenths) {
            List<Long> all = clock.laps();
            long fastest = all.stream().mapToLong(Long::longValue).min().orElse(0);
            List<Lap> out = new ArrayList<>();
            for (int i = all.size() - 1; i >= 0 && out.size() < 3; i--) {
                out.add(new Lap(i + 1, TimerFormat.clock(all.get(i), tenths), all.size() > 1 && all.get(i) == fastest));
            }
            return out;
        }

        void render(long now) {
            if (display == null) return;
            boolean countdown = clock.mode() == COUNTDOWN;
            long millis = countdown ? clock.left(now) : clock.elapsed(now);
            shownUnit = unit(millis);
            long whole = clock.state() == IDLE ? -1 : millis / 1000;
            if (shownSeconds != whole) {
                shownSeconds = whole;
                if (whole < 0) seconds.clear();
                else seconds.set(whole);
            }
            boolean tenths = settings.get(TENTHS);
            long warning = settings.get(spec.warnSeconds);
            boolean warn = countdown && warning > 0 && millis <= warning * 1000;
            Card next = new Card(display, clock.state(), TimerFormat.clock(millis, tenths),
                    countdown ? clock.progress(now) : -1, warn,
                    countdown || record < 0 ? "" : TimerFormat.clock(record * 100, tenths),
                    countdown || previous < 0 ? "" : TimerFormat.clock(previous * 100, tenths),
                    improved, invalid, recent, laps(tenths));
            if (!next.equals(shown)) {
                shown = next;
                card.set(next);
            }
        }
    }

    private record Card(String name, TimerClock.State state, String time, float meter, boolean warn,
                        String best, String last, boolean improved, String invalid, boolean recent, List<Lap> laps) {}

    private record Lap(int number, String time, boolean fastest) {}

    private static ValueKey<Card> cardKey(TimerSlot slot) {
        return ValueKey.of("timers." + slot.letter + "_card", Card.class);
    }

    private static Card preview(TimerSlot slot) {
        return slot == A ? new Card(slot.fallback, RUNNING, "0:42.0", .7f, false, "", "", false, "", false, List.of())
                : new Card(slot.fallback, RUNNING, "0:35.2", -1, false, "1:20.4", "", false, "", false, List.of());
    }

    private static boolean visible(TimerSlot slot, ValueReader reader) {
        return reader.get(HudWidget.CHAT_OPEN).orElse(false) || reader.get(cardKey(slot))
                .map(c -> c.state == RUNNING || c.state == PAUSED || c.recent).orElse(false);
    }

    static Element content(TimerSlot slot, ValueReader reader) {
        Card c = reader.get(cardKey(slot)).orElse(null);
        if (c == null || !visible(slot, reader)) return Element.EMPTY;
        // Name and time share one line. A running timer is seen running; the other states have their word.
        Element status = switch (c.state) {
            case RUNNING -> Ui.value(c.time, c.warn ? Tone.WARNING : Tone.NEUTRAL);
            case PAUSED -> Ui.value(c.time + " · paused");
            case DONE -> Ui.value(c.time + " · done", Tone.SUCCESS);
            case IDLE -> Ui.value(c.time, Tone.NEUTRAL);
        };
        List<Element> rows = new ArrayList<>();
        if (c.meter >= 0) rows.add(Ui.meter(c.meter, c.warn ? Tone.WARNING : Tone.ACCENT));
        for (Lap lap : c.laps) rows.add(Ui.row("Lap " + lap.number, lap.time, lap.fastest ? Tone.SUCCESS : Tone.NEUTRAL));
        if (!c.best.isEmpty()) rows.add(Ui.row("Best time", c.best));
        if (!c.last.isEmpty()) rows.add(Ui.row("Last time", c.last, c.improved ? Tone.SUCCESS : Tone.NEUTRAL));
        if (!c.invalid.isEmpty()) rows.add(Ui.hint(c.invalid));
        if (reader.get(HudWidget.HOVERED).orElse(false)) rows.add(Ui.hint("Click: start or pause · double-click: reset"));
        return Ui.card(Ui.header(c.name, status), rows);
    }
}
