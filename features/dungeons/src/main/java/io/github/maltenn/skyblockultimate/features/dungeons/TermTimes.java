package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "dungeons.term_times", islands = {"dungeon"})
public final class TermTimes implements Feature {
    private static final String ID = "dungeons.term_times";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> LINE = Setting.toggle(ID + ".line", true);
    public static final Setting<Boolean> SECTIONS = Setting.toggle(ID + ".sections", true);
    public static final Setting<Boolean> TICKS = Setting.toggle(ID + ".ticks", true);
    public static final Setting<Boolean> BEST_SOUND = Setting.toggle(ID + ".best_sound", false);

    public static final ValueKey<String> LAST = ValueKey.of("dungeon.term_last", String.class);
    public static final ValueKey<Double> SECONDS = ValueKey.of("dungeon.term_seconds", Double.class);
    public static final ValueKey<Double> TICKS_VALUE = ValueKey.of("dungeon.term_ticks", Double.class);
    public static final ValueKey<Double> BEST = ValueKey.of("dungeon.term_best", Double.class);
    public static final ValueKey<Double> DELTA = ValueKey.of("dungeon.term_delta", Double.class);
    public static final ValueKey<Long> MINE = ValueKey.of("dungeon.term_mine", Long.class);
    public static final ValueKey<Long> SECTION = ValueKey.of("dungeon.term_section", Long.class);
    public static final ValueKey<Double> SECTION_SECONDS = ValueKey.of("dungeon.term_section_seconds", Double.class);
    private static final ValueKey<Card> CARD = ValueKey.of("dungeon.term_card", Card.class);

    private final RunClock run = new RunClock();
    private final TickClock clock = new TickClock();
    private final List<String> splits = new ArrayList<>();
    private FeatureContext context;
    private InstantSource time;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private TermBook book;
    private ValuePublisher<String> last;
    private ValuePublisher<Double> seconds, ticks, best, delta, sectionSeconds;
    private ValuePublisher<Long> mine, section;
    private ValuePublisher<Card> card;
    private Card shown;
    private Subscription task, demand, hide;
    private String self = "";
    private TermAttempt attempt;
    private TermSections sections;
    private Terminal terminal;
    private String current;
    private boolean core;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        time = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        book = new TermBook(context.service(Trackers.class).tracker(context.featureId()));
        var values = context.service(Values.class);
        last = context.own(values.publish(LAST));
        seconds = context.own(values.publish(SECONDS));
        ticks = context.own(values.publish(TICKS_VALUE));
        best = context.own(values.publish(BEST));
        delta = context.own(values.publish(DELTA));
        mine = context.own(values.publish(MINE));
        section = context.own(values.publish(SECTION));
        sectionSeconds = context.own(values.publish(SECTION_SECONDS));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).takesTurns("dungeons.score", 60).hiddenByDefault().name("Terminal times")
                .placement(Placement.below(Id.of("dungeons.tick_timers"), 4)).show(Show.WHEN_ACTIVE)
                .activity(CARD).happening(v -> v.get(CARD).isPresent()).content(TermTimes::content)
                .preview(CARD, new Card(new Terminal("Order 4.21s · −0.32s, new best", true, 83.0, 4500),
                        "2/4 · 12.30s · −4.50s vs best", 3, "S1 18.20s", true)).build()));
        for (var setting : List.of(HUD, LINE, SECTIONS, TICKS, BEST_SOUND)) {
            context.own(settings.onChange(setting, ignored -> show()));
        }
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, m -> reset()));
        context.own(chat.on(context.featureId(), SplitCues.END, m -> reset()));
        context.own(chat.on(context.featureId(), SplitCues.STORM.cue(), m -> begin(true)));
        context.own(chat.on(context.featureId(), SimonPatterns.PROGRESS, this::progress));
        context.own(chat.on(context.featureId(), GoldorPatterns.GATE, m -> {
            if (task == null) return;
            sections.gateDestroyed();
            recordSplit(sections.finishIfReady(time.millis()));
            refresh();
        }));
        context.own(chat.on(context.featureId(), SplitCues.TERMS.cue(), m -> finishPhase()));
        context.on(ProfileChanged.class, e -> reset());
        context.own(values.observe(SkyblockValues.SERVER, v -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, v -> reset()));
        context.on(SidebarChanged.class, e -> sidebar());
        sidebar();
        context.on(ConnectionSample.class, sample -> clock.accept(sample, time.millis()));
        context.on(MenuChanged.class, this::menu);
        context.own((Subscription) this::release);
        context.on(MobsUpdated.class, e -> {
            if (self.isEmpty() && !e.self().isEmpty()) {
                self = e.self();
                release();
                if (task != null) refresh();
            }
        });
    }

    private void sidebar() {
        if (run.update(DungeonText.lines(context.service(SkyblockState.class).sidebar()))) reset();
    }

    private String floor() { return Objects.requireNonNullElse(run.floor(), ""); }

    private void begin(boolean greeting) {
        if (core || sections != null || !Set.of("", "F7", "M7").contains(floor())) return;
        sections = new TermSections();
        if (greeting) sections.greeting(time.millis());
        attempt = new TermAttempt();
        if (self.isEmpty()) demand = context.service(Mobs.class).need();
        task = context.scheduler().every(2, this::refresh);
        refresh();
    }

    private void release() {
        if (demand != null) demand.close();
        demand = null;
    }

    private void stop() {
        release();
        if (task != null) task.close();
        task = null;
        current = null;
        section.clear();
        sectionSeconds.clear();
    }

    private void finishPhase() {
        if (core) return;
        core = true;
        if (task != null) recordSplit(sections.coreOpened(time.millis()));
        stop();
        show();
        if (sections != null) hide = context.scheduler().after(160, () -> {
            sections = null;
            show();
        });
    }

    private void reset() {
        stop();
        if (hide != null) hide.close();
        hide = null;
        core = false;
        sections = null;
        terminal = null;
        splits.clear();
        clock.clear();
        last.clear();
        seconds.clear();
        ticks.clear();
        best.clear();
        delta.clear();
        mine.clear();
        show();
    }

    private void menu(MenuChanged change) {
        if (task == null) return;
        long now = time.millis();
        if (change.menu().isEmpty()) attempt.close(now);
        else if (change.opened()) {
            var kind = change.menu().flatMap(TermKind::of);
            if (kind.isEmpty()) attempt.close(now);
            else if (attempt.open(kind.get(), now)) clock.since(now, now);
        }
    }

    private void progress(TextMatch match) {
        begin(false);
        if (task == null) return;
        long now = time.millis();
        String player = match.group("name"), action = match.group("kind");
        if (!sections.progress(player, action, Integer.parseInt(match.group("done")),
                Integer.parseInt(match.group("total")))) return;
        mine.set(sections.mine(self));
        attempt.finish(self, player, action, now).ifPresent(this::record);
        recordSplit(sections.finishIfReady(now));
        refresh();
    }

    private void recordSplit(TermSections.Split split) {
        if (split != null) {
            var result = book.section(floor(), split.number(), split.millis());
            splits.add("S" + split.number() + " " + duration(split.millis()) + (result.improved() ? " ★" : ""));
            triggers.fire(Id.of("dungeon.term_section_done"), Map.of("section", (long) split.number(),
                    "seconds", split.millis() / 1000.0, "best", result.best() / 1000.0,
                    "new_best", result.improved(), "mine", sections.mine(self)));
            sound(result);
        }
    }

    private void sound(TermBook.Result result) {
        if (result.improved() && settings.get(BEST_SOUND)) alerts.sound(Alerts.Sound.LEVEL_UP);
    }

    private void record(TermAttempt.Finish finish) {
        var reading = clock.since(finish.start(), finish.end());
        Double measured = reading.source() == TickClock.Source.CLIENT ? null : reading.ticks();
        long ms = finish.millis();
        var result = book.terminal(finish.kind(), ms, measured);
        long difference = result.previous() == 0 ? 0 : ms - result.previous();
        String comparison = result.best() == 0 ? "" : result.previous() == 0 ? " · first"
                : " · " + signed(difference) + (result.improved() ? "s, new best" : "s vs best");
        String text = finish.kind().label() + " " + duration(ms) + comparison;
        terminal = new Terminal(text, result.improved(), measured, result.median());
        last.set(finish.kind().id());
        seconds.set(ms / 1000.0);
        if (measured == null) ticks.clear();
        else ticks.set(measured);
        best.set(result.best() / 1000.0);
        delta.set(difference / 1000.0);
        triggers.fire(Id.of("dungeon.term_done"), Map.of("terminal", finish.kind().id(), "seconds", ms / 1000.0,
                "ticks", measured == null ? -1.0 : measured, "best", result.best() / 1000.0,
                "delta", difference / 1000.0, "new_best", result.improved()));
        if (settings.get(LINE)) alerts.line(text, 3);
        sound(result);
    }

    private static String duration(long ms) { return SplitTime.seconds(ms, true) + "s"; }
    private static String duration(double ms) { return String.format(Locale.ROOT, "%.2fs", ms / 1000); }
    private static String signed(long ms) {
        return SplitTime.signed(ms, true, "−");
    }

    private void refresh() {
        long now = time.millis();
        attempt.expire(now);
        mine.set(sections.mine(self));
        int n = sections.number();
        long ms = sections.elapsed(now);
        if (n == 0) section.clear();
        else section.set((long) n);
        if (!sections.timed()) sectionSeconds.clear();
        else sectionSeconds.set(ms / 1000.0);
        long pb = n == 0 ? 0 : book.best(floor(), n);
        current = (n == 0 ? "Not known" : n + "/4") + (sections.timed() ? " · " + duration(ms) : "")
                + (pb > 0 && sections.timed() ? " · " + signed(ms - pb) + "s vs best" : "");
        show();
    }

    private record Terminal(String text, boolean improved, Double ticks, double median) {}
    private record Card(Terminal terminal, String current, long mine, String finished, boolean ticks) {}

    private void show() {
        boolean visible = settings.get(SECTIONS);
        Card next = sections == null || !settings.get(HUD) ? null : new Card(terminal, visible ? current : null,
                sections.mine(self), visible ? String.join(" · ", splits) : "", settings.get(TICKS));
        if (Objects.equals(shown, next)) return;
        shown = next;
        if (next == null) card.clear();
        else card.set(next);
    }

    static Element content(ValueReader values) {
        return values.get(CARD).map(c -> render(c, values.get(HudWidget.EXPANDED).orElse(false)))
                .orElse(Element.EMPTY);
    }

    private static Element render(Card c, boolean expanded) {
        var t = c.terminal;
        var rows = new ArrayList<Element>();
        if (c.current != null) rows.add(Ui.row("Section", c.current));
        else if (!c.finished.isEmpty() && !expanded) rows.add(Ui.hint(c.finished));
        if (expanded) {
            if (t != null) {
                String stats = t.median > 0 ? "Median " + duration(t.median) : "";
                if (c.ticks && t.ticks != null) {
                    stats = String.format(Locale.ROOT, "%.1f ticks · ", t.ticks) + stats;
                }
                rows.add(Ui.row("You did " + c.mine, stats, Tone.NEUTRAL));
            }
            if (!c.finished.isEmpty()) rows.add(Ui.hint(c.finished));
        }
        return Ui.card(t == null ? Ui.header("Terminals", Ui.value("You did " + c.mine))
                : Ui.value(t.text, t.improved ? Tone.SUCCESS : Tone.NEUTRAL), rows);
    }
}
