package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ClipboardText;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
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
    public static final Setting<Boolean> LOCKED = Setting.toggle(PREFIX + "locked", true);
    /** What you placed and named yourself keeps its name. */
    public static final Setting<String> MARK = MarkStyle.seen(PREFIX + "mark", MarkStyle.OUTLINE);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 32, 8, 64).more();
    public static final Setting<Boolean> BUILT_IN = Setting.toggle(PREFIX + "built_in", true);
    public static final Setting<Boolean> ROUTE = Setting.toggle(PREFIX + "route", true);
    public static final Setting<Boolean> BREAK_WALLS = Setting.toggle(PREFIX + "break_walls", true).onlyIf(ROUTE);
    public static final Setting<String> ROUTES = Setting.text(PREFIX + "routes", "").more();
    public static final Setting<String> SAVED = Setting.text(PREFIX + "saved", "").more();
    public static final ValueKey<Long> MARKS = ValueKey.of("dungeon.room_marks", Long.class);
    public static final ValueKey<Long> KNOWN = ValueKey.of("dungeon.room_known_secrets", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.room_known_left", Long.class);
    /** Secrets on the way kept for this room. */
    public static final ValueKey<Long> ON_ROUTE = ValueKey.of("dungeon.room_route_secrets", Long.class);
    /** Known and placed secrets of this room that are still open, by world block. */
    static final ValueKey<Places> PLACES = ValueKey.of("dungeons.room_places", Places.class);

    /** The door out of this room that the ground is lit to now, so that nobody draws a second line there. */
    static final ValueKey<Vec3> WAY_OUT = ValueKey.of("dungeons.room_way_out", Vec3.class);

    record Places(String room, Map<Vec3, String> open) {}

    private static final class Run {
        final Set<RoomMark.Spot> taken = new HashSet<>();
        /** Where the player stood and took nothing: a teammate was there before. The way leads past these. */
        final Set<RoomMark.Spot> passed = new HashSet<>();
        /** Corners of chests that said they are locked, until a lever opens something in the room. */
        final Set<Vec3> locked = new HashSet<>();
        /** Secrets found by the whole team, as the action bar shows them for the room. */
        final Map<String, Integer> found = new HashMap<>();
        boolean ended;
    }

    /** The reach of a hand from the eyes. */
    private static final double BESIDE = 4.5;
    private static final int UNREAD = 1_000;
    private static final int LOCKED_COLOR = 0xFFFF5555;
    /** The action bar still shows the room before this long. */
    private static final long SETTLE_MS = 1500;
    private static final KeptRun<Run> RUN = new KeptRun<>();
    /** So that Undo still works after a warp. */
    private static final Kept<RoomMarkCommand.LastImport> IMPORT = new Kept<>(RoomMarkCommand.LastImport::new);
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
    private WorldShapes.Handle shapes, way, locks;
    private RoomRoutes routes;
    private final RouteRecorder recorder = new RouteRecorder();
    private final RouteGuide guide = new RouteGuide();
    private RoomWays ways;
    private GuideLines lines;
    private List<Shape> drawn = List.of();
    /** The secret that the way leads to has its own mark. */
    private RoomRoute.Step lead;
    /** What we know of this room beyond the player's own book. */
    private List<RoomMark> builtIn = List.of();
    /** The secrets the way leads to, null after a change. */
    private Map<RoomGoal, RoomMark> goals;
    private List<RoomGoal> open = List.of();
    private String count = "";
    private RoomGoal near;
    private int waited;
    private String savedRoutes;
    private ValuePublisher<Places> places;
    private ValuePublisher<Vec3> wayOut;
    /** Charges of the Dungeonbreaker the player carries, -1 for none, {@link #UNREAD} for one whose lore says nothing. */
    private int charges = -1;
    private Vec3 struck;
    private long struckAt;
    /** The game lets nobody break anything in this room. */
    private boolean solid;
    private ValuePublisher<Long> onRoute;
    private ValuePublisher<Long> marks, known, left;
    private RoomInfo room;
    /** The boss fight in progress. There is no other room then. */
    private BossRoom.Place boss;
    private String saved, server;
    private SecretSignals signals;
    private int hold = 350;
    private boolean started, listening, green;
    private boolean live = true, holdsWarp, conduit, warps, warping;
    private Vec3 lastFeet;
    private Vec3 clicked;
    private long enteredAt, clickedAt, knownCount, leftCount;

    @Override public void activate(FeatureContext context) {
        live = true;
        BossRoom.READING.join(context);
        RoomReading.READING.join(context);
        RUN.open(context);
        boss = context.service(Values.class).get(BossRoom.PLACE).orElse(null);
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
        way = context.own(context.service(WorldShapes.class).add(List.of()));
        locks = context.own(context.service(WorldShapes.class).add(List.of()));
        drawn = List.of();
        lead = null;
        lines = context.service(GuideLines.class);
        ways = new RoomWays(context.service(GroundBlocks.class));
        context.own(ways::leave);
        places = context.own(values.publish(PLACES));
        onRoute = context.own(values.publish(ON_ROUTE));
        wayOut = context.own(values.publish(WAY_OUT));
        charges = -1;
        context.on(InventorySnapshot.class, this::tools);
        context.on(BlockBroken.class, e -> {
            if (!values.get(SkyblockValues.HELD_ITEM).map(SkyblockItem::id).orElse("").equals("DUNGEONBREAKER")) return;
            struck = e.position();
            struckAt = time.millis();
            recorder.dug();
        });
        routes = new RoomRoutes(context.service(ClipboardText.class), time, () -> room, this::saveRoutes);
        savedRoutes = settings.get(ROUTES);
        routes.load(savedRoutes);
        context.own(settings.onChange(ROUTES, text -> {
            if (savedRoutes.equals(text)) return;
            savedRoutes = text;
            routes.load(text);
            refresh();
        }));
        context.on(ItemUsed.class, e -> {
            if (listening && e.item() != null) recorder.used(e.item().id(), e.sneaking(), e.atMillis());
        });
        saved = settings.get(SAVED);
        book.load(saved);
        context.own(settings.onChange(SAVED, text -> {
            if (saved.equals(text)) return;
            saved = text;
            book.load(text);
            refresh();
        }));
        var commands = context.service(ModCommands.class);
        context.own(context.service(ChatPatterns.class).on(context.featureId(), BreakerPatterns.FORBIDDEN, m -> {
            if (m.text().contains("in this room")) solid = true;
            else if (struck != null && time.millis() - struckAt < SecretSignals.CONFIRM_MS) ways.barred(struck);
        }));
        context.own(context.service(ModCommands.class).add(context.featureId(), "room",
                new RoomMarkCommand(book, () -> boss == null ? room : new RoomInfo(boss.room(), "boss", "", Set.of(), BossRoom.FRAME),
                        () -> boss, m -> boss == null || fits(m), player, context.service(ClipboardText.class), time, this::save, context.service(ListEditor.class), this::list, routes, IMPORT.open(context),
                        (line, button, input) -> commands.offer(context.featureId(), line, button, "room", input))));
        context.own(() -> live = false);
        context.own(this::release);
        for (var setting : List.of(PLACED, SECRETS, LEARN, HIDE_TAKEN, LOCKED, MARK, RANGE, ROUTE, BUILT_IN, BREAK_WALLS))
            context.own(settings.onChange(setting, _ -> refresh()));
        context.own(values.observe(DungeonRooms.INFO, _ -> updateRoom()));
        context.own(values.observe(DungeonMap.ROOM_STATE, _ -> updateRoom()));
        context.own(values.observe(BossRoom.PLACE, next -> {
            boss = next.orElse(null);
            updateRoom();
        }));
        context.own(values.observe(Teammates.MY_CLASS, _ -> {
            if (boss != null) refresh();
        }));
        context.on(SidebarChanged.class, e -> sidebar(e.sidebar()));
        context.on(ConnectionSample.class, sample -> {
            if (sample.fresh() || !sample.pings().isEmpty()) hold = SecretSignals.holdMillis(sample.pings());
            signals.configure(hold, "opened");
        });
        context.on(BlockUsed.class, this::click);
        context.on(SecretsShown.class, this::count);
        context.on(ItemGained.class, e -> {
            if (listening) accept(signals.gained(e.id(), e.name(), time.millis()));
        });
        context.on(SoundHeard.class, this::heard);
        var chat = context.service(ChatPatterns.class);
        Map.of(PersonalSecrets.SEARCHED, "searched", SecretChime.LOCKED, "locked",
                SecretChime.USED, "lever_used", SecretChime.OPENED, "lever_opened")
                .forEach((pattern, kind) -> context.own(chat.on(context.featureId(), pattern, _ -> {
                    if (listening) accept(signals.line(kind, time.millis()));
                    if (listening && kind.equals("searched")) searched();
                    if (listening && kind.equals("locked")) locked();
                    if (listening && kind.equals("lever_opened")) unlocked();
                })));
        context.own(chat.on(context.featureId(), SecretSignals.REFILL, m -> {
            if (signals != null) signals.refilled(m.group("item"), time.millis());
        }));
        context.own(chat.on(context.featureId(), DungeonCallouts.DEATH, m -> {
            if (m.group("text").startsWith("You ")) recorder.died();
        }));
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, _ -> end()));
        context.own(chat.on(context.featureId(), SplitCues.OPEN, _ -> {
            if ("E".equals(clock.floor())) end();
        }));
        context.own(chat.on(context.featureId(), DungeonStats.TEAM_SCORE, _ -> end()));
        sidebar(context.service(SkyblockState.class).sidebar());
        context.scheduler().every(2, () -> {
            if (listening) accept(signals.tick(time.millis()));
            follow();
        });
        context.scheduler().every(1, ways::think);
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
            if (boss != null || room != null && room.frame() != null) draw(false);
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
        var next = run.ended || boss != null || !"dungeon".equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))
                ? null : values.get(DungeonRooms.INFO).orElse(null);
        if (room != null && (next == null || !room.name().equals(next.name())
                || Collections.disjoint(room.cells(), next.cells()))) {
            waiting.clear();
            clicked = null;
            signals.discardPending();
        }
        if (next == null || room == null || !room.name().equals(next.name())
                || Collections.disjoint(room.cells(), next.cells())) {
            recorder.reset();
            solid = false;
            enteredAt = time.millis();
        }
        room = next;
        if (signals != null) signals.single(room == null || room.frame() == null ? Set.of() : RoomSecrets.chests(room.name(), room.frame()));
        refresh();
        if (listening && room.frame() != null && !waiting.isEmpty()) {
            var ready = List.copyOf(waiting);
            waiting.clear();
            accept(ready, false);
        }
    }

    private void release() {
        watches.forEach(Subscription::close);
        watches.clear();
    }

    private void refresh() {
        boolean wanted = started && room != null && (settings.get(LEARN)
                || ((settings.get(SECRETS) || settings.get(PLACED)) && settings.get(HIDE_TAKEN))
                || settings.get(ROUTE) || settings.get(LOCKED));
        if (wanted != listening) {
            listening = wanted;
            if (!wanted) {
                release();
                signals.discardPending();
                waiting.clear();
                clicked = null;
                recorder.reset();
            } else {
                if (sounds.available()) {
                    watches.add(mobs.need());
                    watches.add(mobs.watchBodies(Set.of("minecraft:bat")));
                }
                watches.add(sounds.watch(Set.of(SecretChime.DEATH, SecretChime.HARP)));
            }
        }
        if (room != null && room.frame() != null && book.settle(room.name(), room.frame().top())) {
            saved = book.save();
            settings.set(SAVED, saved);
        }
        goals = null;
        builtIn = List.of();
        long open = room == null ? 0 : open();
        green = room != null && (open == 0 || values.get(DungeonMap.ROOM_STATE).filter("green"::equals).isPresent());
        if (room == null) {
            marks.clear();
            known.clear();
            left.clear();
            onRoute.clear();
            if (boss != null) {
                var now = book.inRoom(boss.room()).stream().filter(this::fits).filter(book::shown).toList();
                marks.set((long) now.size());
                warps = now.stream().anyMatch(RoomMark::warp);
            }
        } else {
            long placed = 0;
            warps = false;
            knownCount = leftCount = 0;
            builtIn = room.frame() != null && settings.get(BUILT_IN)
                    ? RoomSecrets.open(room.name(), room.frame(), mine()) : List.of();
            for (var m : builtIn) if (m.counts() && !green && !run.taken.contains(m.spot())) leftCount++;
            for (var m : mine()) {
                if (!m.learned() && book.shown(m)) {
                    placed++;
                    warps |= m.warp();
                }
                if (!m.known() || !m.counts()) continue;
                knownCount++;
                if (!green && !run.taken.contains(m.spot())) leftCount++;
            }
            leftCount = Math.min(leftCount, open);
            marks.set(placed);
            known.set(knownCount);
            left.set(leftCount);
            onRoute.set(routes.secrets(room.name()));
        }
        publishPlaces();
        drawLocks();
        draw(true);
        follow();
    }

    private boolean fits(RoomMark m) { return m.fits(boss, values.get(Teammates.MY_CLASS).orElse("")); }

    private List<RoomMark> all() {
        var all = new ArrayList<>(mine());
        all.addAll(builtIn);
        return all;
    }

    private List<RoomMark> mine() {
        var marks = book.inRoom(room.name());
        if (room.frame() == null) return marks;
        return marks.stream().filter(m -> !m.learned() || !RoomSecrets.isKey(room.name(), room.frame(), m.kind(), m.position())).toList();
    }

    /** Secrets that nobody has found, as far as the action bar said. */
    private long open() {
        Integer found = run.found.get(room.name());
        return found == null ? Long.MAX_VALUE : values.get(DungeonRooms.SECRETS).orElse(Long.MAX_VALUE) - found;
    }

    private void count(SecretsShown shown) {
        if (room == null || time.millis() - enteredAt < SETTLE_MS || shown.found() > shown.total()
                || values.get(DungeonRooms.SECRETS).orElse(-1L) != shown.total()) return;
        Integer before = run.found.put(room.name(), shown.found());
        if (before != null && before == shown.found()) return;
        // Which secret it was is not known: the wait beside one begins anew.
        waited = 0;
        refresh();
    }

    private void publishPlaces() {
        if (room == null || room.frame() == null || green) {
            places.clear();
            return;
        }
        var open = new HashMap<Vec3, String>();
        for (var m : all()) {
            if (m.secret() && (m.known() || !m.learned() && book.shown(m)) && !run.taken.contains(m.spot()))
                open.put(room.frame().toWorld(m.position()), m.label().isEmpty() ? RoomMark.kindName(m.kind()) : m.label());
        }
        places.set(new Places(room.name(), Map.copyOf(open)));
    }

    /** Remembers the steps, and leads along the way kept for this room. */
    private void follow() {
        Vec3 feet = room == null || !listening ? null : player.feet().orElse(null);
        boolean inside = feet != null && RoomWalk.belongs((int) Math.floor(feet.x()), (int) Math.floor(feet.z()), room.cells());
        if (inside && settings.get(LEARN)) recorder.feet(feet, time.millis());
        List<Shape> next = List.of();
        RoomRoute.Step target = null;
        Vec3 lit = null;
        var out = door();
        if (room == null || !listening || room.frame() == null || green && out == null || !settings.get(ROUTE)) ways.leave();
        else if (inside && out != null) {
            // The way to another room goes first. A line the player asked for by name has said so already.
            breaker();
            ways.enter(room, feet, List.of(out), List.of());
            var way = ways.lead(feet);
            if (way != null && !way.points().isEmpty()) {
                next = guide.draw(way, "", feet, ways::stands, charges);
                lit = out.block();
            }
        } else if (inside) {
            breaker();
            if (goals == null) open = List.copyOf((goals = goals()).keySet());
            pass(feet);
            // Nothing to lead to: the blocks of the room are not read.
            if (open.stream().allMatch(RoomGoal::lever)) ways.leave();
            else ways.enter(room, feet, open, routes.in(room.name()));
            // The way to another room, or a line the player asked for, goes first.
            var way = values.get(SpeedrunRoles.LINE_SHOWN).orElse(false) || values.get(DoorKeys.LINE_SHOWN).orElse(false)
                    || lines.outranked(GuideLines.Rank.CHOSEN)
                    ? null : ways.lead(feet);
            if (way != null) {
                next = guide.draw(way, count, feet, ways::stands, charges);
                target = way.goal().step();
            }
        }
        if (!Objects.equals(lit, this.lit)) {
            this.lit = lit;
            if (lit == null) wayOut.clear();
            else wayOut.set(lit);
        }
        if (next.equals(drawn)) return;
        drawn = next;
        way.set(next);
        if (Objects.equals(target, lead)) return;
        lead = target;
        draw(true);
    }

    private Vec3 lit;

    /** The first door on the way of the role, when it leads out of this room. */
    private RoomGoal door() {
        if (room == null || room.frame() == null) return null;
        Vec3 door = values.get(SpeedrunRoles.DOOR).orElse(null);
        if (door == null) return null;
        Vec3 block = RoomMark.block(door.add(0, -1.5, 0)), local = room.frame().toRelative(block);
        return RoomMark.inBounds((int) local.x(), (int) local.y(), (int) local.z())
                ? new RoomGoal(new RoomRoute.Step(RoomRoute.DOOR, (int) local.x(), (int) local.y(), (int) local.z()), block) : null;
    }

    private void breaker() { ways.breaker(charges >= 0 && !solid && settings.get(BREAK_WALLS)); }

    private void tools(InventorySnapshot now) {
        int next = -1;
        for (int slot = 0; slot < 36 && next < 0; slot++) {
            var item = now.slots().get(slot);
            if (item != null && item.id().equals("DUNGEONBREAKER")) next = BreakerReading.read(item).map(c -> (int) c.charges()).orElse(UNREAD);
        }
        charges = next;
    }

    /** What is open in this room, each secret once. */
    private Map<RoomGoal, RoomMark> goals() {
        var open = new LinkedHashMap<RoomGoal, RoomMark>();
        var seen = new LinkedHashMap<RoomRoute.Step, RoomMark>();
        int secrets = 0, left = 0;
        for (var m : all()) {
            if (!m.secret() || !m.known() && (m.learned() || !settings.get(PLACED) || !book.shown(m))) continue;
            var step = new RoomRoute.Step(m.kind(), m.x(), m.y(), m.z());
            // A mark somebody placed may stand on a found secret. Found and listed ones are each their own, also side by side.
            if (seen.entrySet().stream().anyMatch(o -> !(o.getValue().known() && m.known()) && RoomRoute.same(o.getKey(), step))) continue;
            seen.put(step, m);
            boolean taken = run.taken.contains(m.spot());
            if (!step.kind().equals("lever")) {
                secrets++;
                if (!taken) left++;
            }
            if (!taken && !run.passed.contains(m.spot()) && !run.locked.contains(room.frame().toWorld(m.position()))) open.put(new RoomGoal(step, room.frame().toWorld(m.position())), m);
        }
        count = secrets - left + 1 + "/" + secrets;
        return open;
    }

    /**
     * Four seconds beside a secret without taking it, while the action bar counts more finds than the player's own. Ten
     * while it was not read. Never while it says that nobody else found one: a fight beside a chest is no reason.
     */
    private void pass(Vec3 feet) {
        RoomGoal here = null;
        for (var goal : open) {
            // As far as the way goes: it ends where the secret can be clicked.
            if (goal.lever() || goal.centre().distanceTo(feet.add(0, 1.62, 0)) > BESIDE) continue;
            here = goal;
            break;
        }
        waited = here != null && here.equals(near) ? waited + 1 : 0;
        near = here;
        if (waited < 40) return;
        Integer found = run.found.get(room.name());
        if (found == null ? waited < 100 : found - own(run.taken) <= own(run.passed)) return;
        waited = 0;
        run.passed.add(goals.get(here).spot());
        open = List.copyOf((goals = goals()).keySet());
    }

    /** Secrets of this room among these, as the game counts them. */
    private long own(Set<RoomMark.Spot> spots) {
        long count = 0;
        for (var spot : spots) if (spot.room().equals(room.name()) && !spot.kind().equals("lever") && !spot.kind().equals(RoomMark.KEY)) count++;
        return count;
    }

    private static String kind(String type) { return type.equals("trapped_chest") ? "chest" : type; }

    /** Only for a secret seen often enough not to be loot. */
    private void remember(String kind, Vec3 block) {
        var found = recorder.take(room.name(), room.frame(), kind, block);
        if (found == null || !routes.offer(found.route(), found.whole())) return;
        savedRoutes = routes.save();
        settings.set(ROUTES, savedRoutes);
    }

    private void saveRoutes() {
        savedRoutes = routes.save();
        settings.set(ROUTES, savedRoutes);
        refresh();
    }

    private void draw(boolean dirty) {
        Vec3 feet = boss == null && (room == null || room.frame() == null) ? null : player.feet().orElse(null);
        if (!dirty && (feet == null ? lastFeet == null : lastFeet != null && feet.distanceTo(lastFeet) < 2)) return;
        lastFeet = feet;
        if (feet == null) {
            shapes.set(List.of());
            return;
        }
        var options = new RoomMarkShapes.Options(settings.get(PLACED), settings.get(SECRETS),
                MarkStyle.named(settings.get(MARK)), settings.get(HIDE_TAKEN), settings.get(RANGE).intValue(), warping);
        // Nothing in a boss room is a secret that can be taken.
        shapes.set(boss != null ? RoomMarkShapes.draw(book.inRoom(boss.room()).stream().filter(this::fits).toList(),
                BossRoom.FRAME, feet, options, Set.of(), false, book::shown, null)
                : RoomMarkShapes.draw(all(), room.frame(), feet, options, run.taken, green, book::shown, lead));
    }

    private void click(BlockUsed event) {
        if (!listening || !room.cells().contains(RoomGrid.cell(event.position()))) return;
        if (event.block().equals("minecraft:chest") || event.block().equals("minecraft:trapped_chest")) {
            clicked = event.position();
            clickedAt = time.millis();
        }
        if (event.block().equals("minecraft:redstone_block")) placeKey(event.position());
        accept(signals.click(event.block(), event.position(), time.millis()));
    }

    /** A teammate emptied the chest that was just clicked: its mark and the way to it are done, and nothing is learned. */
    private void searched() {
        if (clicked == null || room == null || room.frame() == null || time.millis() - clickedAt > SecretSignals.CONFIRM_MS) return;
        Vec3 local = room.frame().toRelative(clicked);
        var ours = ours("chest", local);
        boolean done = run.locked.remove(clicked);
        done |= book.learn(room.name(), "chest", local, run.taken, false).isPresent();
        done |= book.take(room.name(), "chest", local, run.taken);
        if (ours != null) done |= run.taken.add(ours.spot());
        if (done) refresh();
    }

    /** The way leads elsewhere until the chest opens. It stays an open secret. */
    private void locked() {
        if (clicked == null || room == null || time.millis() - clickedAt > SecretSignals.CONFIRM_MS) return;
        if (run.locked.add(clicked)) refresh();
    }

    /** Which chest the lever opens is not said, so every one of this room is worth a look again. */
    private void unlocked() {
        if (room != null && run.locked.removeIf(chest -> room.cells().contains(RoomGrid.cell(chest)))) refresh();
    }

    private void drawLocks() {
        var marks = new ArrayList<Shape>();
        if (room != null && listening && !green && settings.get(LOCKED)) for (var chest : run.locked) {
            if (!room.cells().contains(RoomGrid.cell(chest))) continue;
            marks.add(new Shape.Outline(new Box(chest, chest.add(1, 1, 1)).grow(.02), LOCKED_COLOR, false, false));
            marks.add(new Shape.Label(chest.add(.5, 1.25, .5), "Locked", LOCKED_COLOR, false, false));
        }
        locks.set(marks);
    }

    /** Counts only for the player who took the key. */
    private void placeKey(Vec3 block) {
        if (room.frame() == null || run.taken.stream().noneMatch(s -> s.room().equals(room.name()) && s.kind().equals(RoomMark.KEY))) return;
        var hole = RoomSecrets.taken(builtIn, RoomMark.KEYHOLE, room.frame().toRelative(block), run.taken);
        if (hole != null && run.taken.add(hole.spot())) refresh();
    }

    private void heard(SoundHeard sound) {
        if (!listening || sound.relative()) return;
        if (sound.id().equals(SecretChime.HARP)) accept(signals.harp(sound.position(), time.millis()));
        if (sound.id().equals(SecretChime.DEATH)) player.feet().ifPresent(feet ->
                accept(signals.batDeath(sound.position(), sound.volume(), feet,
                        mobs.bodiesAvailable() ? Optional.of(mobs.bodies()) : Optional.empty(), time.millis())));
    }

    private void accept(List<SecretSignals.Chime> finds) { accept(finds, true); }

    /** @param now false for finds from before the rotation was known: the steps since do not lead to them */
    private void accept(List<SecretSignals.Chime> finds, boolean now) {
        if (finds.isEmpty()) return;
        for (var find : finds) {
            Vec3 p = find.position() == null ? player.feet().orElse(null) : find.position();
            if (p == null || room == null || !room.cells().contains(RoomGrid.cell(p))) continue;
            Vec3 block = RoomMark.block(p);
            if (find.kind().equals("item") && clicked != null && time.millis() - clickedAt <= SecretSignals.CONFIRM_MS
                    && block.distanceTo(clicked) <= 3) continue;
            boolean learning = settings.get(LEARN);
            String kind = kind(find.kind());
            if (kind.equals("chest") && run.locked.remove(block)) refresh();
            if (learning) recorder.reach(kind, block, time.millis());
            if (room.frame() == null) {
                if (waiting.size() < 8) waiting.add(new SecretSignals.Chime(find.kind(), find.confirmed(), block));
                continue;
            }
            Vec3 local = room.frame().toRelative(block);
            if (RoomSecrets.isKey(room.name(), room.frame(), find.kind(), local)) {
                recorder.drop(kind, block);
                for (var m : RoomSecrets.open(room.name(), room.frame(), List.of())) if (m.kind().equals(RoomMark.KEY)) run.taken.add(m.spot());
                refresh();
                continue;
            }
            var ours = ours(kind, local);
            boolean exact = kind.equals("chest") && RoomSecrets.chests(room.name(), room.frame()).contains(block);
            var result = book.learn(room.name(), find.kind(), local, run.taken, learning, exact);
            // After learning, which counts a find only once.
            boolean placed = book.take(room.name(), find.kind(), local, run.taken) || ours != null;
            if (ours != null) run.taken.add(ours.spot());
            if (result.isEmpty()) {
                recorder.drop(kind, block);
                if (placed) refresh();
                continue;
            }
            var hit = result.get();
            if (ours != null || hit.mark().known()) remember(kind, block);
            else recorder.drop(kind, block);
            if (learning) save();
            else refresh();
            if (hit.fresh()) triggers.fire(Id.of("dungeons.room_secret_learned"),
                    Map.of("room", room.name(), "kind", hit.mark().kind(), "known", knownCount));
            else if (hit.mark().known()) triggers.fire(Id.of("dungeons.room_secret_taken"),
                    Map.of("room", room.name(), "kind", hit.mark().kind(), "left", leftCount));
        }
    }

    /** The built-in place of this find, unless one the player knows is nearer. */
    private RoomMark ours(String kind, Vec3 local) {
        var ours = RoomSecrets.taken(builtIn, kind, local, run.taken);
        return ours == null || mine().stream().anyMatch(m -> m.known() && m.kind().equals(kind)
                && m.position().distanceTo(local) < ours.position().distanceTo(local)) ? null : ours;
    }

    private void save() {
        saved = book.save();
        settings.set(SAVED, saved);
        refresh();
    }
}
