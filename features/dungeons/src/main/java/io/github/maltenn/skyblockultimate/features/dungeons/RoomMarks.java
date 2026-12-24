package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ClipboardText;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "dungeons.room_marks", islands = {"dungeon"})
public final class RoomMarks implements Feature {
    private static final String PREFIX = "dungeons.room_marks.";
    public static final Setting<Boolean> PLACED = Setting.toggle(PREFIX + "placed", true);
    public static final Setting<Boolean> SECRETS = Setting.toggle(PREFIX + "secrets", true);
    public static final Setting<Boolean> LEARN = Setting.toggle(PREFIX + "learn", true).more();
    public static final Setting<Boolean> HIDE_TAKEN = Setting.toggle(PREFIX + "hide_taken", true);
    public static final Setting<Boolean> LABELS = Setting.toggle(PREFIX + "labels", true);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 32, 8, 64).more();
    public static final Setting<String> SAVED = Setting.text(PREFIX + "saved", "").more();
    public static final ValueKey<Long> MARKS = ValueKey.of("dungeon.room_marks", Long.class);
    public static final ValueKey<Long> KNOWN = ValueKey.of("dungeon.room_known_secrets", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.room_known_left", Long.class);

    private static final class Run {
        final Set<RoomMark.Spot> taken = new HashSet<>();
        boolean ended;
    }

    private static final KeptRun<Run> RUN = new KeptRun<>();
    private final RunClock clock = new RunClock();
    private final RoomMarkBook book = new RoomMarkBook();
    private final List<SecretSignals.Chime> waiting = new ArrayList<>();
    private final List<Subscription> watches = new ArrayList<>();
    private Run run = new Run();
    private Values values;
    private Settings settings;
    private Triggers triggers;
    private InstantSource time;
    private PlayerPosition player;
    private Mobs mobs;
    private Sounds sounds;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> marks, known, left;
    private RoomInfo room;
    private String saved, server;
    private SecretSignals signals;
    private int hold = 350;
    private boolean started, listening, green;
    private boolean live = true, holdsWarp, conduit, warps, warping;
    private Vec3 lastFeet;
    private Vec3 clicked;
    private long clickedAt, knownCount, leftCount;

    @Override public void activate(FeatureContext context) {
        live = true;
        RUN.open(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        mobs = context.service(Mobs.class);
        sounds = context.service(Sounds.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        marks = context.own(values.publish(MARKS));
        known = context.own(values.publish(KNOWN));
        left = context.own(values.publish(LEFT));
        saved = settings.get(SAVED);
        book.load(saved);
        context.own(settings.onChange(SAVED, text -> {
            if (saved.equals(text)) return;
            saved = text;
            book.load(text);
            refresh();
        }));
        context.own(context.service(ModCommands.class).add(context.featureId(), "room",
                new RoomMarkCommand(book, () -> room, player, context.service(ClipboardText.class), time, this::save, context.service(ListEditor.class), this::list)));
        context.own(() -> live = false);
        context.own(this::release);
        for (var setting : List.of(PLACED, SECRETS, LEARN, HIDE_TAKEN, LABELS, RANGE))
            context.own(settings.onChange(setting, _ -> refresh()));
        context.own(values.observe(DungeonRooms.INFO, _ -> updateRoom()));
        context.own(values.observe(DungeonMap.ROOM_STATE, _ -> updateRoom()));
        context.on(SidebarChanged.class, e -> sidebar(e.sidebar()));
        context.on(ConnectionSample.class, sample -> {
            if (sample.fresh() || !sample.pings().isEmpty()) hold = SecretSignals.holdMillis(sample.pings());
            signals.configure(hold, "opened");
        });
        context.on(BlockUsed.class, this::click);
        context.on(ItemGained.class, e -> {
            if (listening) accept(signals.gained(e.id(), e.name(), time.millis()));
        });
        context.on(SoundHeard.class, this::heard);
        var chat = context.service(ChatPatterns.class);
        Map.of(PersonalSecrets.SEARCHED, "searched", SecretChime.LOCKED, "locked",
                SecretChime.USED, "lever_used", SecretChime.OPENED, "lever_opened")
                .forEach((pattern, kind) -> context.own(chat.on(context.featureId(), pattern, _ -> {
                    if (listening) accept(signals.line(kind, time.millis()));
                })));
        context.own(chat.on(context.featureId(), SecretSignals.REFILL, m -> {
            if (signals != null) signals.refilled(m.group("item"), time.millis());
        }));
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, _ -> end()));
        context.own(chat.on(context.featureId(), SplitCues.OPEN, _ -> {
            if ("E".equals(clock.floor())) end();
        }));
        context.own(chat.on(context.featureId(), DungeonStats.TEAM_SCORE, _ -> end()));
        sidebar(context.service(SkyblockState.class).sidebar());
        context.scheduler().every(2, () -> {
            if (listening) accept(signals.tick(time.millis()));
        });
        context.own(values.observe(SkyblockValues.HELD_ITEM, _ -> hold()));
        hold();
        // Sneaking is only read with an Etherwarp item in hand and a spot to land on in this room.
        context.scheduler().every(2, () -> {
            boolean next = holdsWarp && warps && (conduit || player.sneaking());
            if (next == warping) return;
            warping = next;
            draw(true);
        });
        context.scheduler().every(10, () -> {
            if (room != null && room.frame() != null) draw(false);
        });
    }

    /** Reading the held item costs nothing until it changes. */
    private void hold() {
        var item = values.get(SkyblockValues.HELD_ITEM).orElse(null);
        String id = item == null ? "" : item.id();
        conduit = id.equals("ETHERWARP_CONDUIT");
        holdsWarp = conduit || (id.equals("ASPECT_OF_THE_VOID") || id.equals("ASPECT_OF_THE_END"))
                && item.number("ethermerge").orElse(0).intValue() == 1;
    }

    private EditList list(String name) {
        return new RoomMarkList(book, name, this::save, () -> settings.get(SECRETS),
                shown -> settings.set(SECRETS, shown), () -> live);
    }

    private void sidebar(Sidebar side) {
        String next = values.get(SkyblockValues.SERVER).orElse(null);
        boolean reset = clock.update(DungeonText.lines(side))
                || (server != null && next != null && !next.equals(server));
        if (next != null) server = next;
        boolean first = signals == null;
        if (reset) run = new Run();
        Run before = run;
        run = RUN.sync(values, clock, time.millis(), run);
        if (reset || first || before != run || (clock.started() && !started)) {
            signals = new SecretSignals(time.millis());
            signals.configure(hold, "opened");
            waiting.clear();
            clicked = null;
        }
        if (reset || first || before != run || started != clock.started()) {
            started = clock.started();
            updateRoom();
        }
    }

    private void end() {
        run.ended = true;
        updateRoom();
    }

    private void updateRoom() {
        var next = run.ended || !"dungeon".equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))
                ? null : values.get(DungeonRooms.INFO).orElse(null);
        if (room != null && (next == null || !room.name().equals(next.name())
                || Collections.disjoint(room.cells(), next.cells()))) {
            waiting.clear();
            clicked = null;
            signals.discardPending();
        }
        room = next;
        green = values.get(DungeonMap.ROOM_STATE).filter("green"::equals).isPresent();
        refresh();
        if (listening && room.frame() != null && !waiting.isEmpty()) {
            var ready = List.copyOf(waiting);
            waiting.clear();
            accept(ready);
        }
    }

    private void release() {
        watches.forEach(Subscription::close);
        watches.clear();
    }

    private void refresh() {
        boolean wanted = started && room != null && (settings.get(LEARN)
                || ((settings.get(SECRETS) || settings.get(PLACED)) && settings.get(HIDE_TAKEN)));
        if (wanted != listening) {
            listening = wanted;
            if (!wanted) {
                release();
                signals.discardPending();
                waiting.clear();
                clicked = null;
            } else {
                if (sounds.available()) {
                    watches.add(mobs.need());
                    watches.add(mobs.watchBodies(Set.of("minecraft:bat")));
                }
                watches.add(sounds.watch(Set.of(SecretChime.DEATH, SecretChime.HARP)));
            }
        }
        if (room == null) {
            marks.clear();
            known.clear();
            left.clear();
        } else {
            long placed = 0;
            warps = false;
            knownCount = leftCount = 0;
            for (var m : book.inRoom(room.name())) {
                if (!m.learned() && book.shown(m)) {
                    placed++;
                    warps |= m.warp();
                }
                if (!m.known()) continue;
                knownCount++;
                if (!green && !run.taken.contains(m.spot())) leftCount++;
            }
            marks.set(placed);
            known.set(knownCount);
            left.set(leftCount);
        }
        draw(true);
    }

    private void draw(boolean dirty) {
        Vec3 feet = room == null || room.frame() == null ? null : player.feet().orElse(null);
        if (!dirty && (feet == null ? lastFeet == null : lastFeet != null && feet.distanceTo(lastFeet) < 2)) return;
        lastFeet = feet;
        if (feet == null) {
            shapes.set(List.of());
            return;
        }
        var options = new RoomMarkShapes.Options(settings.get(PLACED), settings.get(SECRETS),
                settings.get(LABELS), settings.get(HIDE_TAKEN), settings.get(RANGE).intValue(), warping);
        shapes.set(RoomMarkShapes.draw(book.inRoom(room.name()), room.frame(), feet, options, run.taken, green, book::shown));
    }

    private void click(BlockUsed event) {
        if (!listening || !room.cells().contains(RoomGrid.cell(event.position()))) return;
        if (event.block().equals("minecraft:chest") || event.block().equals("minecraft:trapped_chest")) {
            clicked = event.position();
            clickedAt = time.millis();
        }
        accept(signals.click(event.block(), event.position(), time.millis()));
    }

    private void heard(SoundHeard sound) {
        if (!listening || sound.relative()) return;
        if (sound.id().equals(SecretChime.HARP)) accept(signals.harp(sound.position(), time.millis()));
        if (sound.id().equals(SecretChime.DEATH)) player.feet().ifPresent(feet ->
                accept(signals.batDeath(sound.position(), sound.volume(), feet,
                        mobs.bodiesAvailable() ? Optional.of(mobs.bodies()) : Optional.empty(), time.millis())));
    }

    private void accept(List<SecretSignals.Chime> finds) {
        if (finds.isEmpty()) return;
        for (var find : finds) {
            Vec3 p = find.position() == null ? player.feet().orElse(null) : find.position();
            if (p == null || room == null || !room.cells().contains(RoomGrid.cell(p))) continue;
            Vec3 block = RoomMark.block(p);
            if (find.kind().equals("item") && clicked != null && time.millis() - clickedAt <= SecretSignals.CONFIRM_MS
                    && block.distanceTo(clicked) <= 3) continue;
            if (room.frame() == null) {
                if (waiting.size() < 8) waiting.add(new SecretSignals.Chime(find.kind(), find.confirmed(), block));
                continue;
            }
            boolean learning = settings.get(LEARN);
            Vec3 local = room.frame().toRelative(block);
            var result = book.learn(room.name(), find.kind(), local, run.taken, learning);
            // After learning, which counts a find only once.
            boolean placed = book.take(room.name(), find.kind(), local, run.taken);
            if (result.isEmpty()) {
                if (placed) refresh();
                continue;
            }
            var hit = result.get();
            if (learning) save();
            else refresh();
            if (hit.fresh()) triggers.fire(Id.of("dungeons.room_secret_learned"),
                    Map.of("room", room.name(), "kind", hit.mark().kind(), "known", knownCount));
            else if (hit.mark().known()) triggers.fire(Id.of("dungeons.room_secret_taken"),
                    Map.of("room", room.name(), "kind", hit.mark().kind(), "left", leftCount));
        }
    }

    private void save() {
        saved = book.save();
        settings.set(SAVED, saved);
        refresh();
    }
}
