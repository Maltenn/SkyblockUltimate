package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;
import java.util.regex.Pattern;

@RegisterFeature(id = "dungeons.creeper", islands = {"dungeon"})
public final class CreeperBeams implements Feature {
    public static final Setting<Boolean> HUD = Setting.toggle("dungeons.creeper.hud", true);
    public static final Setting<Boolean> MARKS = Setting.toggle("dungeons.creeper.marks", true);
    public static final Setting<Boolean> SHOW_DONE = Setting.toggle("dungeons.creeper.show_done", false).onlyIf(MARKS);
    public static final Setting<String> COLOR_NEXT = Setting.color("dungeons.creeper.color_next", "FF9ECE6A").onlyIf(MARKS);
    public static final Setting<String> COLOR_LATER = Setting.color("dungeons.creeper.color_later", "FF7AA2F7").onlyIf(MARKS);

    public static final ValueKey<String> STATE = ValueKey.of("dungeon.creeper_state", String.class);
    public static final ValueKey<Long> DONE = ValueKey.of("dungeon.creeper_beams_done", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("dungeon.creeper_beams_total", Long.class);
    public static final ValueKey<Long> HIGH = ValueKey.of("dungeon.creeper_out_of_reach", Long.class);
    public static final ValueKey<Boolean> EXACT = ValueKey.of("dungeon.creeper_exact", Boolean.class);
    private static final ValueKey<Card> CARD = ValueKey.of("dungeon.creeper_card", Card.class);

    private record Card(int done, int total, String hint, String chip, Tone tone) {
        Element render() {
            return Ui.card(Ui.header("Creeper", Ui.value(done + "/" + total + " pairs", Tone.NEUTRAL)),
                    List.of(Ui.hint(hint), Ui.chip(chip, tone)));
        }
    }

    private final RunClock clock = new RunClock();
    private SkyblockState game;
    private Mobs mobs;
    private Settings settings;
    private Triggers triggers;
    private InstantSource time;
    private CreeperMarks marks;
    private Pattern name;
    private ValuePublisher<String> state;
    private ValuePublisher<Long> completed;
    private ValuePublisher<Long> total;
    private ValuePublisher<Long> high;
    private ValuePublisher<Boolean> exact;
    private ValuePublisher<Card> card;
    private Card shown;
    private final PuzzleRows puzzleRows = new PuzzleRows();
    private TabList previous;
    private boolean finished;
    private Subscription need;
    private Subscription watch;
    private BlockChanges changes;
    private Subscription bodies, events;
    private Pattern puzzle;
    private String status;
    private Long started;
    private Vec3 lastRead, player, pending;
    private int stable, done, nearest = -1;
    private CreeperScan.Memory memory = CreeperScan.Memory.EMPTY;
    private CreeperRoom room;
    private PuzzleRoom place;
    private final List<Subscription> ceiling = new ArrayList<>();
    private Set<Vec3> above = Set.of();
    private RoomFrame watched;
    private CreeperMatch.Result plan;
    private List<BodySeen> visible = List.of();
    private List<CreeperMatch.Beam> history = List.of();

    @Override
    public void activate(FeatureContext context) {
        game = context.service(SkyblockState.class);
        changes = context.service(BlockChanges.class);
        puzzle = PuzzleSupport.compiled(game, DungeonText.PUZZLE);
        name = PuzzleSupport.compiled(game, CreeperPatterns.PUZZLE);
        mobs = context.service(Mobs.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        marks = new CreeperMarks(context);
        place = new PuzzleRoom(context, () -> {
            if (need == null) return;
            lookUp();
            if (player != null) update(memory);
        }, CreeperPlaces.ROOM);
        var values = context.service(Values.class);
        state = context.own(values.publish(STATE));
        completed = context.own(values.publish(DONE));
        total = context.own(values.publish(TOTAL));
        high = context.own(values.publish(HIGH));
        exact = context.own(values.publish(EXACT));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder("dungeons.creeper").takesTurns("dungeons.score", 50).name("Creeper Beams")
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 214)).show(Show.ALWAYS)
                .content(CreeperBeams::content)
                .preview(CARD, new Card(1, 4, "Next: pair 2", "Pairs found", Tone.ACCENT)).build()));
        context.own(this::release);
        for (var setting : List.of(HUD, MARKS, SHOW_DONE, COLOR_NEXT, COLOR_LATER)) {
            context.own(settings.onChange(setting, value -> redraw()));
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
                place.forget();
            }
        });
        context.on(TabWidgetChanged.class, e -> refresh());
        context.scheduler().every(5, this::refresh);
        context.on(MobsUpdated.class, e -> scan());
        context.on(BlockChanged.class, this::change);
        refresh();
    }

    /** Its lines for the one dungeon card. */
    static Element part(ValueReader values) {
        return values.get(CARD).map(Card::render).orElse(Element.EMPTY);
    }

    static Element content(ValueReader values) {
        return DungeonCard.alone(values, CreeperBeams::part);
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
        for (String statusLine : puzzleRows.read(tab, puzzle, name)) {
            switch (statusLine) {
                case "✦" -> {
                    if (need != null) return;
                    need = mobs.need();
                    bodies = mobs.watchBodies(Set.of(CreeperScan.CREEPER));
                    events = changes.watch(CreeperScan.IDS);
                    widen();
                    lookUp();
                    state.set(status = "waiting");
                    redraw();
                }
                case "✔" -> {
                    boolean active = need != null;
                    long seconds = started == null ? 0 : Math.max(0, time.millis() - started) / 1000;
                    long count = done;
                    reset();
                    state.set(status = "done");
                    if (active) fire("done", Map.of("seconds", seconds, "beams", count));
                }
                default -> reset();
            }
            return;
        }
        if (status != null) reset();
    }

    private void fire(String suffix, Map<String, Object> fields) {
        triggers.fire(Id.of("dungeon.creeper_" + suffix), fields);
    }

    private void widen() {
        stable = 0;
        if (watch == null) watch = mobs.watchBlocks(CreeperScan.IDS, CreeperScan.HORIZONTAL, CreeperScan.VERTICAL);
    }

    /** The block search ends twelve blocks above the player. The room says where the other lanterns can be. */
    private void lookUp() {
        var frame = place.frame();
        if (frame == null || frame.equals(watched)) return;
        ceiling.forEach(Subscription::close);
        ceiling.clear();
        watched = frame;
        above = Set.copyOf(CreeperPlaces.high(frame));
        for (Vec3 p : above) ceiling.add(mobs.watchArea(p, p));
    }

    private void release() {
        if (need == null) return;
        if (watch != null) watch.close();
        events.close();
        bodies.close();
        need.close();
        ceiling.forEach(Subscription::close);
        ceiling.clear();
        watched = null;
        need = watch = bodies = events = null;
    }

    private void reset() {
        previous = game.tabList();
        release();
        memory = CreeperScan.Memory.EMPTY;
        visible = List.of();
        history = List.of();
        started = null;
        room = null;
        plan = null;
        lastRead = player = pending = null;
        status = null;
        nearest = -1;
        done = 0;
        state.clear();
        completed.clear();
        total.clear();
        high.clear();
        exact.clear();
        redraw();
    }

    private void scan() {
        if (need == null || mobs.player().isEmpty()) return;
        Vec3 before = player;
        player = mobs.player().orElseThrow();
        if (watch == null && player.distanceTo(lastRead) > 8) widen();
        var current = mobs.bodies().stream().filter(b -> CreeperScan.CREEPER.equals(b.type())).toList();
        var next = memory;
        if (watch != null && mobs.blocksAvailable()) {
            lastRead = player;
            next = memory.update(mobs.blocks());
            stable = room != null && current.equals(visible)
                    && next.blocks().keySet().equals(memory.blocks().keySet()) ? stable + 1 : 0;
            if (stable >= 10) {
                watch.close();
                watch = null;
            }
        }
        for (var area : ceiling.isEmpty() ? List.<BlockArea>of() : mobs.areas()) {
            if (area.ids().size() != 1 || !above.contains(area.min())) continue;
            var seen = next.observe(area.min(), area.ids().getFirst());
            if (!seen.equals(next)) next = seen;
        }
        // Order-independent block snapshot. Movement alone only changes guidance and reach.
        boolean moved = !player.equals(before);
        if (next.equals(memory) && current.equals(visible) && before != null && !(moved && current.size() > 1)) {
            if (moved && plan != null) {
                high.set((long) reach());
                redraw();
            }
            return;
        }
        visible = current;
        update(next);
    }

    private void change(BlockChanged event) {
        if (need == null || !(CreeperScan.IDS.contains(event.from()) || CreeperScan.IDS.contains(event.to()))) return;
        if (!memory.blocks().containsKey(event.position())) {
            widen();
            // The old id is also an observation, even outside the scan.
            if (CreeperScan.LANTERN.equals(event.from()))
                memory = memory.observe(event.position(), event.from());
        }
        var next = memory.change(event);
        if (!next.equals(memory) && player != null) update(next);
        else memory = next;
    }

    private void update(CreeperScan.Memory next) {
        var prior = memory;
        memory = next;
        var read = CreeperScan.read(visible, player, memory, place.frame());
        if (Objects.equals(room, read.room()) && room != null) {
            high.set((long) reach());
            redraw();
            return;
        }
        room = read.room();
        if (room == null) {
            if (watch == null) widen();
            plan = null;
            state.set(status = read.status());
            high.clear();
            total.clear();
            completed.clear();
            exact.clear();
            redraw();
            return;
        }
        var fixed = new ArrayList<>(history);
        int deviations = 0;
        if (pending != null && !Boolean.TRUE.equals(room.endpoints().get(pending))) pending = null;
        // Check planned completions first, including a link to an initially dark block.
        if (plan != null) {
            for (var beam : plan.beams()) {
                if (!beam.done() && Boolean.TRUE.equals(room.endpoints().get(beam.a()))
                        && Boolean.TRUE.equals(room.endpoints().get(beam.b()))) {
                    fixed.add(CreeperMatch.link(beam.a(), beam.b(), room.centre(), true));
                    if (beam.contains(pending)) pending = null;
                }
            }
            for (Vec3 p : room.endpoints().keySet().stream().sorted(CreeperMatch.ORDER).toList()) {
                if (!room.endpoints().get(p) || !Boolean.FALSE.equals(prior.blocks().get(p))
                        || fixed.stream().anyMatch(e -> e.contains(p))) continue;
                if (pending == null) pending = p;
                else {
                    fixed.add(CreeperMatch.link(pending, p, room.centre(), true));
                    pending = null;
                    deviations++;
                }
            }
        }
        plan = CreeperMatch.solve(room, player, fixed);
        history = plan.beams().stream().filter(CreeperMatch.Beam::done).toList();
        if (history.stream().anyMatch(e -> e.contains(pending))) pending = null;
        int old = done;
        done = history.size();
        long count = plan.beams().size();
        boolean found = started == null && count > 0;
        if (found) started = time.millis();
        state.set(status = count > 0 ? "plan" : "reading");
        completed.set((long) done);
        total.set(count);
        high.set((long) reach());
        exact.set(!plan.tentative());
        redraw();
        if (found) fire("found", Map.of("beams", count, "exact", !plan.tentative()));
        if (!found) for (long n = old + 1; n <= done; n++) fire("beam", Map.of("done", n, "left", count - n));
        for (int i = 0; i < deviations; i++) fire("off_plan", Map.of("left", count - done));
    }

    private int reach() {
        return place.frame() != null ? 0 : CreeperMatch.outOfReach(room, player, plan.isolated());
    }

    private void redraw() {
        nearest = -1;
        if (plan != null) {
            double best = Double.POSITIVE_INFINITY;
            for (int i = 0; i < plan.beams().size(); i++) {
                var beam = plan.beams().get(i);
                if (!beam.done() && beam.distance(player) < best) {
                    best = beam.distance(player);
                    nearest = i;
                }
            }
        }
        Card view = need != null && settings.get(HUD) ? view() : null;
        if (!Objects.equals(view, shown)) {
            shown = view;
            if (view == null) card.clear();
            else card.set(view);
        }
        if (plan == null || !settings.get(MARKS)) marks.clear();
        else marks.draw(plan.beams(), nearest, plan.tentative() ? room.centre() : null, settings.get(SHOW_DONE),
                ColorCode.of(settings.get(COLOR_NEXT), COLOR_NEXT), ColorCode.of(settings.get(COLOR_LATER), COLOR_LATER));
    }

    private Card view() {
        if ("no_creeper".equals(status)) return new Card(0, 0, "Creeper not seen", "No answer", Tone.DANGER);
        if (plan == null) return new Card(0, 0, "Reading the room", "Reading", Tone.WARNING);
        int count = plan.beams().size();
        boolean highTarget = reach() > 0;
        String hint = highTarget ? "Some lanterns out of reach: look up"
                : nearest >= 0 ? "Next: pair " + (nearest + 1)
                : count > 0 ? "All pairs hit" : "Reading the room";
        String chip = plan.tentative() ? "Not sure"
                : highTarget ? "Out of reach" : count > 0 && nearest < 0 ? "Done"
                : status.equals("plan") ? "Pairs found" : "Reading";
        Tone tone = switch (chip) {
            case "Pairs found" -> Tone.ACCENT;
            case "Done" -> Tone.SUCCESS;
            default -> Tone.WARNING;
        };
        return new Card(done, count, hint, chip, tone);
    }
}
