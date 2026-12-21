package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.features.dungeons.TeleportPads.*;
import java.time.InstantSource;
import java.util.*;
import java.util.regex.Pattern;

@RegisterFeature(id = "dungeons.teleport_maze", islands = {"dungeon"})
public final class TeleportMaze implements Feature {
    public static final Setting<Boolean> HUD = Setting.toggle("dungeons.teleport_maze.hud", true);
    public static final Setting<Boolean> MARKS = Setting.toggle("dungeons.teleport_maze.marks", true);
    public static final Setting<Boolean> SHOW_USED = Setting.toggle("dungeons.teleport_maze.show_used", true);
    public static final Setting<Boolean> LOOK_HINT = Setting.toggle("dungeons.teleport_maze.look_hint", true);
    public static final Setting<String> COLOR_GOOD = Setting.text("dungeons.teleport_maze.color_good", "");
    public static final Setting<String> COLOR_USED = Setting.text("dungeons.teleport_maze.color_used", "");

    public static final Setting<Boolean> SHOW_CENTRE = Setting.toggle("dungeons.teleport_maze.show_centre", false);

    public static final ValueKey<String> STATE = ValueKey.of("dungeon.teleport_state", String.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.teleport_pads_left", Long.class);
    public static final ValueKey<Long> JUMPS = ValueKey.of("dungeon.teleport_jumps", Long.class);
    public static final ValueKey<Long> CANDIDATES = ValueKey.of("dungeon.teleport_candidates", Long.class);
    public static final ValueKey<String> SOURCE = ValueKey.of("dungeon.teleport_source", String.class);
    public static final ValueKey<Boolean> EXACT = ValueKey.of("dungeon.teleport_exact", Boolean.class);
    public static final ValueKey<Long> DISTANCE = ValueKey.of("dungeon.teleport_distance", Long.class);
    private static final double JUMP = 4.0;
    private static final List<String> COMPASS = List.of("north", "north-east", "east", "south-east",
            "south", "south-west", "west", "north-west");
    private static final ValueKey<Card> CARD = ValueKey.of("dungeon.teleport_card", Card.class);

    private record Card(int left, String hint, String chip, Tone tone) {
        Element render() {
            return Ui.card(Ui.header("Teleport Maze", Ui.value(left + " pads left", Tone.NEUTRAL)),
                    List.of(Ui.hint(hint), Ui.chip(chip, tone)));
        }
    }

    private final RunClock clock = new RunClock();
    private SkyblockState game;
    private Mobs mobs;
    private Settings settings;
    private Triggers triggers;
    private InstantSource time;
    private TeleportMarks marks;
    private Pattern name;
    private ValuePublisher<String> state;
    private ValuePublisher<Long> left;
    private ValuePublisher<Long> jumps;
    private ValuePublisher<Long> candidates;
    private ValuePublisher<String> source;
    private ValuePublisher<Boolean> exact;
    private ValuePublisher<Long> distance;
    private ValuePublisher<Card> card;
    private Card shown;
    private TabList previous;
    private boolean finished;
    private boolean tabOpen;
    private Subscription need;
    private Subscription watch;
    private Subscription ticker;
    private Scheduler scheduler;
    private PlayerPosition player;
    private Pattern puzzle;
    private long started;
    private String status;
    private Set<Pad> signature;
    private Layout layout;
    private TeleportLog log;
    private TeleportLog.Answer answer;
    private Vec3 feet;
    private Pad standing;
    private Long metres;
    private String direction;

    @Override
    public void activate(FeatureContext context) {
        game = context.service(SkyblockState.class);
        name = expression(TeleportPatterns.PUZZLE);
        mobs = context.service(Mobs.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        marks = new TeleportMarks(context);
        var values = context.service(Values.class);
        scheduler = context.scheduler();
        player = context.service(PlayerPosition.class);
        puzzle = expression(DungeonText.PUZZLE);
        state = context.own(values.publish(STATE));
        left = context.own(values.publish(LEFT));
        jumps = context.own(values.publish(JUMPS));
        candidates = context.own(values.publish(CANDIDATES));
        source = context.own(values.publish(SOURCE));
        exact = context.own(values.publish(EXACT));
        distance = context.own(values.publish(DISTANCE));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder("dungeons.teleport_maze").takesTurns("dungeons.score", 50).name("Teleport Maze")
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 214)).show(Show.ALWAYS)
                .content(TeleportMaze::content)
                .preview(CARD, new Card(9, "Pad found, 14 m north-east", "by facing", Tone.SUCCESS)).build()));
        context.own(this::release);
        for (var setting : List.of(HUD, MARKS, SHOW_USED, SHOW_CENTRE, LOOK_HINT, COLOR_GOOD, COLOR_USED)) {
            context.own(settings.onChange(setting, value -> solve()));
        }
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, match -> finishRun()));
        context.own(chat.on(context.featureId(), SplitCues.END, match -> finishRun()));
        clock.update(DungeonText.lines(game.sidebar()));
        context.on(SidebarChanged.class, e -> {
            boolean running = clock.floor() != null;
            if (clock.update(DungeonText.lines(e.sidebar())) && running) {
                finished = false;
                reset();
            }
        });
        context.on(TabWidgetChanged.class, e -> refresh());
        // Party-only dungeon tabs expose raw lines but emit no widget changes.
        scheduler.every(5, this::refresh);
        context.on(MobsUpdated.class, e -> scan());
        refresh();
    }

    /** Its lines for the one dungeon card. */
    static Element part(ValueReader values) {
        return values.get(CARD).map(Card::render).orElse(Element.EMPTY);
    }

    static Element content(ValueReader values) {
        return DungeonCard.alone(values, part(values));
    }

    private Pattern expression(TextPattern pattern) {
        try {
            return game.compiled(pattern);
        } catch (IllegalArgumentException missing) {
            return pattern.compiled();
        }
    }

    private void finishRun() {
        finished = true;
        reset();
    }

    private void refresh() {
        if (finished) return;
        var tab = game.tabList();
        if (previous == tab) return;
        previous = tab;
        for (String line : DungeonText.lines(tab)) {
            var m = puzzle.matcher(line);
            if (!m.find() || !name.matcher(m.group("name")).matches()) continue;
            switch (m.group("state")) {
                case "✦" -> {
                    if (need != null || "done".equals(status)) return;
                    tabOpen = true;
                    need = mobs.need();
                    watch = mobs.watchBlocks(TeleportPads.PADS, TeleportPads.HORIZONTAL, TeleportPads.VERTICAL);
                    ticker = scheduler.every(1, this::tick);
                    show("waiting");
                }
                case "✔" -> {
                    tabOpen = false;
                    complete();
                    redraw();
                }
                default -> reset();
            }
            return;
        }
        if (status != null) reset();
    }

    private void release() {
        if (need == null) return;
        ticker.close();
        watch.close();
        need.close();
        need = null;
    }

    private void complete() {
        if ("done".equals(status)) return;
        boolean active = need != null;
        long count = log == null ? 0 : log.jumps();
        long seconds = count == 0 ? 0 : Math.max(0, time.millis() - started) / 1000;
        boolean open = tabOpen;
        reset();
        tabOpen = open;
        show("done");
        if (active) triggers.fire(Id.of("dungeon.teleport_done"), Map.of("seconds", seconds, "jumps", count));
    }

    private void reset() {
        previous = game.tabList();
        release();
        tabOpen = false;
        signature = null;
        layout = null;
        log = null;
        feet = null;
        standing = null;
        status = null;
        state.clear();
        clearGuidance();
        redraw();
    }

    private void clearGuidance() {
        answer = null;
        metres = null;
        direction = null;
        left.clear();
        jumps.clear();
        candidates.clear();
        source.clear();
        exact.clear();
        distance.clear();
        marks.clear();
    }

    private void scan() {
        if (need == null) return;
        Set<Pad> next = mobs.blocksAvailable() ? TeleportPads.snapshot(mobs.blocks()) : Set.of();
        if (next.equals(signature)) return;
        signature = next;
        layout = TeleportPads.read(next);
        standing = null;
        if (layout.reading()) {
            clearGuidance();
            show("reading");
            return;
        }
        if (log == null) log = new TeleportLog(layout);
        else log.layout(layout);
        if (feet != null) {
            standing = layout.under(feet).orElse(null);
            if (standing != null) log.stand(standing);
        }
        solve();
    }

    private Pad endpoint(Vec3 point, Pad under) {
        return under != null ? under : layout.near(point, 1.5).orElse(null);
    }

    private void tick() {
        Vec3 before = feet;
        feet = player.feet().orElse(null);
        if (feet == null || layout == null || layout.reading()) {
            standing = null;
            updateDistance();
            return;
        }
        if (feet.equals(before)) return;
        Pad prior = standing;
        standing = layout.under(feet).orElse(null);
        if (before != null && feet.distanceTo(before) > JUMP) {
            Pad from = endpoint(before, prior);
            Pad to = endpoint(feet, standing);
            if (from != null && to != null) {
                if (log.jumps() == 0) started = time.millis();
                boolean fresh = !log.used().contains(from);
                log.jump(from, to);
                if (settings.get(LOOK_HINT)) player.look().ifPresent(look ->
                        log.look(to, TeleportRay.along(layout, to.top(), look, layout.centre())));
                solve(Map.of("new_pad", fresh, "left", (long) log.padsLeft()));
                return;
            }
        }
        if (standing != null && log.stand(standing)) solve();
        else updateDistance();
    }

    private void solve() {
        solve(null);
    }

    private void solve(Map<String, Object> jump) {
        if (layout == null || layout.reading()) {
            redraw();
            return;
        }
        var old = answer == null ? Optional.<Pad>empty() : answer.pad();
        answer = log.answer(settings.get(LOOK_HINT));
        left.set((long) log.padsLeft());
        jumps.set((long) log.jumps());
        candidates.set((long) answer.candidates());
        exact.set(answer.exact());
        String method = answer.source() == null ? null : answer.source().name().toLowerCase(Locale.ROOT);
        if (method == null) source.clear();
        else source.set(method);
        updateDistance();
        show(answer.pad().isPresent() ? "found" : answer.candidates() > 0 ? "candidates" : "exploring");
        if (jump != null) triggers.fire(Id.of("dungeon.teleport_jump"), jump);
        if (answer.pad().isPresent() && !old.equals(answer.pad()))
            triggers.fire(Id.of("dungeon.teleport_found"), Map.of("source", method, "exact", answer.exact()));
        if (answer.source() == TeleportLog.Source.JUMP) complete();
        else if (settings.get(MARKS)) {
            boolean centre = settings.get(SHOW_CENTRE);
            var visible = new HashSet<>(layout.pads());
            visible.retainAll(log.used());
            marks.update(new TeleportMarks.View(settings.get(SHOW_USED) ? Set.copyOf(visible) : Set.of(),
                    log.candidates(), answer, centre ? log.start() : Optional.empty(),
                    centre ? log.end() : Optional.empty(), color(settings.get(COLOR_GOOD), 0xFF9ECE6A),
                    color(settings.get(COLOR_USED), 0xFFF7768E)));
        } else marks.clear();
    }

    private void updateDistance() {
        Vec3 target = answer == null ? null : answer.pad().map(Pad::top).orElse(null);
        Long blocks = null;
        String compass = null;
        if (target != null && feet != null) {
            blocks = Math.round(feet.distanceTo(target));
            double angle = Math.atan2(target.x() - feet.x(), feet.z() - target.z());
            compass = COMPASS.get(Math.floorMod(Math.round(angle * 4 / Math.PI), 8));
        }
        if (Objects.equals(blocks, metres) && Objects.equals(compass, direction)) return;
        metres = blocks;
        direction = compass;
        if (blocks == null) distance.clear();
        else distance.set(blocks);
        redraw();
    }

    private void show(String value) {
        if (!value.equals(status)) state.set(status = value);
        redraw();
    }

    private void redraw() {
        Card view = tabOpen && settings.get(HUD) ? view() : null;
        if (!Objects.equals(view, shown)) {
            shown = view;
            if (view == null) card.clear();
            else card.set(view);
        }
    }

    private Card view() {
        int count = log == null || answer == null ? 0 : log.padsLeft();
        if ("done".equals(status)) return new Card(count, "Maze solved", "done", Tone.SUCCESS);
        if (answer == null) return new Card(count, "Reading the pads", "reading", Tone.NEUTRAL);
        if (answer.candidates() == 0) return new Card(count, "Use any pad", "exploring", Tone.ACCENT);
        if (answer.pad().isEmpty())
            return new Card(count, answer.candidates() + " pads possible", "by facing", Tone.WARNING);
        String method = switch (answer.source()) {
            case LOOK -> "by facing";
            case LAST_PAD -> "by elimination";
            case JUMP -> "seen";
        };
        String hint = "Pad found" + (metres == null ? "" : ", " + metres + " m " + direction);
        return new Card(count, hint, method + (answer.exact() ? "" : " ?"),
                answer.exact() ? Tone.SUCCESS : Tone.WARNING);
    }

    private static int color(String text, int fallback) {
        if (text.length() != 6 && text.length() != 8) return fallback;
        int value = text.length() == 6 ? 255 : 0;
        for (int i = 0; i < text.length(); i++) {
            int digit = Character.digit(text.charAt(i), 16);
            if (digit < 0) return fallback;
            value = value * 16 + digit;
        }
        return value;
    }
}
