package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import io.github.maltenn.skyblockultimate.api.ui.Comfort;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;

@RegisterFeature(id = "dungeons.map", islands = {"dungeon"})
public final class DungeonMap implements Feature {
    private static final String ID = "dungeons.map";
    public static final Setting<Long> CELL = Setting.wholeNumber(ID + ".cell", 10, 6, 16).more();
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> LEGEND = Setting.toggle(ID + ".legend", false).more();
    public static final Setting<Boolean> TEAM = Setting.toggle(ID + ".team", true);
    public static final Setting<Boolean> PLAYERS = Setting.toggle(ID + ".players", true);
    public static final Setting<Boolean> HEADS = Setting.toggle(ID + ".heads", true);
    public static final Setting<Boolean> LEAP_NAMES = Setting.toggle(ID + ".leap_names", true);
    public static final Setting<Boolean> SECRETS = Setting.toggle(ID + ".secrets", true);
    public static final Setting<Boolean> OWN_ARROW = Setting.toggle(ID + ".own_arrow", true).more();
    public static final Setting<Boolean> CHECKMARKS = Setting.toggle(ID + ".checkmarks", true);
    public static final Setting<Boolean> UNOPENED = Setting.toggle(ID + ".unopened", true).more();
    public static final Setting<Boolean> PUZZLE_NAMES = Setting.toggle(ID + ".puzzle_names", true);
    public static final Setting<Boolean> HIDE_IN_BOSS = Setting.toggle(ID + ".hide_in_boss", true);
    public static final Setting<String> ROOM_DONE = Setting.choice(ID + ".room_done", "secrets",
            "off", "cleared", "secrets", "both");
    public static final Setting<Boolean> ROOM_DONE_LINE = Setting.toggle(ID + ".room_done_line", true).more().onlyIfNot(ROOM_DONE, "off");
    public static final Setting<String> ROOM_DONE_SOUND = Setting.text(ID + ".room_done_sound", "none").more().onlyIfNot(ROOM_DONE, "off");
    public static final Setting<String> COLOR_ENTRANCE = color(Kind.ENTRANCE);
    public static final Setting<String> COLOR_NORMAL = color(Kind.NORMAL);
    public static final Setting<String> COLOR_PUZZLE = color(Kind.PUZZLE);
    public static final Setting<String> COLOR_TRAP = color(Kind.TRAP);
    public static final Setting<String> COLOR_MINIBOSS = color(Kind.MINIBOSS);
    public static final Setting<String> COLOR_FAIRY = color(Kind.FAIRY);
    public static final Setting<String> COLOR_BLOOD = color(Kind.BLOOD);
    public static final Setting<String> COLOR_UNOPENED = color(Kind.UNOPENED);
    /** In the order of {@link Kind}. */
    static final List<Setting<String>> COLORS = List.of(COLOR_ENTRANCE, COLOR_NORMAL, COLOR_PUZZLE, COLOR_TRAP,
            COLOR_MINIBOSS, COLOR_FAIRY, COLOR_BLOOD, COLOR_UNOPENED);
    static final ValueKey<Element> CARD = ValueKey.of("dungeons.map_card", Element.class);
    public static final ValueKey<Long> ROOMS = ValueKey.of("dungeon.map_rooms", Long.class);
    public static final ValueKey<Long> CLEARED = ValueKey.of("dungeon.map_cleared", Long.class);
    public static final ValueKey<Long> GREEN = ValueKey.of("dungeon.map_green", Long.class);
    public static final ValueKey<Long> HIDDEN = ValueKey.of("dungeon.map_unopened", Long.class);
    public static final ValueKey<Long> FAILED = ValueKey.of("dungeon.map_failed", Long.class);
    public static final ValueKey<String> ROOM = ValueKey.of("dungeon.map_room", String.class);
    public static final ValueKey<String> ROOM_STATE = ValueKey.of("dungeon.map_room_state", String.class);
    public static final ValueKey<Boolean> MARKS_UNSURE = ValueKey.of("dungeon.map_marks_unsure", Boolean.class);
    public static final ValueKey<Boolean> BLOOD_OPEN = ValueKey.of("dungeon.map_blood_open", Boolean.class);
    private static final MapMarks.Roster EMPTY = new MapMarks.Roster(List.of());
    /** Source: Odin MapRenderer.kt, which shows the names for the same two; OBSERVED */
    private static final Set<String> LEAPS = Set.of("SPIRIT_LEAP", "INFINITE_SPIRIT_LEAP");
    private static final KeptRun<MapSecrets> RUN = new KeptRun<>();

    private DungeonMaps maps;
    private Subscription watch;
    private PlayerPosition player;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private Triggers triggers;
    private Alerts alerts;
    private RoomDone done;
    private ValuePublisher<Element> card;
    private ValuePublisher<Long> rooms, cleared, greens, unopened, failed;
    private ValuePublisher<String> room, state;
    private ValuePublisher<Boolean> unsure, blood;
    private boolean boss, dirty;
    private MapPicture picture;
    private MapLayout layout;
    private MapLayout runLayout;
    private int runId;
    private boolean bloodSeen;
    private boolean awaitingFloor;
    private MapDecoder grid, labelled;
    private MapPuzzleLinks links;
    private MapMarks.Roster roster;
    private MapMarks marks;
    private MapMarker frame;
    private int own;
    private String arrow;
    private RolePlanner.View seen;
    private ValuePublisher<RolePlanner.View> view;
    private ValuePublisher<MapCard> model;
    private ValuePublisher<Boolean> told;
    private ValuePublisher<TeamJobs.Cleared> rounds;
    private TeamJobs jobs = new TeamJobs();
    private List<TeamJobs.Job> doing = List.of();
    private int rested;
    /** The player, as the party list has them. */
    private String name = "";
    private final RunClock run = new RunClock();
    private final MapGlide glide = new MapGlide();
    private MapSecrets secrets = new MapSecrets();
    private List<MapMarks.Spot> steps = List.of(), shown = List.of();
    private MapMarks.Spot self;
    private List<ColorRef> colors = List.of();
    private boolean leaping;
    /** Null after a change of the settings or the hand. */
    private MapCard.Options options;
    private MapCard.Sheet sheet = new MapCard.Sheet();
    int decodes;

    @Override public void activate(FeatureContext context) {
        DungeonClock.READING.join(context);
        TeamReading.READING.join(context);
        maps = context.service(DungeonMaps.class);
        player = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        values = context.service(Values.class);
        card = context.own(values.publish(CARD));
        rooms = context.own(values.publish(ROOMS));
        cleared = context.own(values.publish(CLEARED));
        greens = context.own(values.publish(GREEN));
        unopened = context.own(values.publish(HIDDEN));
        failed = context.own(values.publish(FAILED));
        room = context.own(values.publish(ROOM));
        state = context.own(values.publish(ROOM_STATE));
        unsure = context.own(values.publish(MARKS_UNSURE));
        blood = context.own(values.publish(BLOOD_OPEN));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Dungeon map")
                .placement(Placement.screen(Anchor.TOP_LEFT, 8, 80)).show(Show.ALWAYS)
                .content(v -> {
                    var base = v.get(CARD).orElse(Element.EMPTY);
                    if (base == Element.EMPTY || !v.get(HudWidget.EXPANDED).orElse(false)
                            || !settings.get(PUZZLE_NAMES)) return base;
                    return v.get(PuzzleStatus.NAMES).filter(n -> !n.isBlank())
                            .<Element>map(n -> Element.column(2, base, Ui.card(Ui.line(n)))).orElse(base);
                }).preview(CARD, MapCard.preview()).build()));
        for (var key : List.of(HUD, LEGEND, TEAM, PLAYERS, HEADS, LEAP_NAMES, SECRETS, OWN_ARROW, CHECKMARKS, UNOPENED,
                PUZZLE_NAMES, HIDE_IN_BOSS, CELL))
            context.own(settings.onChange(key, ignored -> restyle()));
        for (var key : COLORS) context.own(settings.onChange(key, ignored -> paint()));
        paint();
        RUN.open(context);
        told = context.own(values.publish(TeamJobs.SHOWN));
        rounds = context.own(values.publish(TeamJobs.Cleared.KEY));
        model = context.own(values.publish(MapCard.KEY));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> hold()));
        hold();
        view = context.own(values.publish(RolePlanner.View.KEY));
        context.own(values.observe(SpeedrunRoles.MARK, ignored -> dirty = true));
        context.own(values.observe(DungeonRooms.TABLE, ignored -> dirty = true));
        context.own(values.observe(Comfort.SAFE_COLORS, ignored -> restyle()));
        context.own(this::stop);
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.START, ignored -> start()));
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, ignored -> {
            boss = true;
            if (settings.get(HIDE_IN_BOSS)) stop();
        }));
        start();
        context.on(SidebarChanged.class, event -> sidebar(DungeonText.lines(event.sidebar())));
        sidebar(DungeonText.lines(context.service(SkyblockState.class).sidebar()));
        context.scheduler().every(1, this::tick);
    }

    private static Setting<String> color(Kind kind) {
        return Setting.color(ID + ".color_" + key(kind), MapPalette.hex(kind)).more();
    }

    private void paint() {
        var next = new ArrayList<ColorRef>();
        for (var kind : Kind.values()) next.add(MapPalette.fill(kind, settings.get(COLORS.get(kind.ordinal()))));
        colors = List.copyOf(next);
        restyle();
    }

    private void restyle() {
        options = null;
        dirty = true;
    }

    private void hold() {
        boolean next = values.get(SkyblockValues.HELD_ITEM).filter(item -> LEAPS.contains(item.id())).isPresent();
        if (next == leaping) return;
        leaping = next;
        restyle();
    }

    /** What the bar said about a room is only shown while the player is in it, so a rejoin brings it back from here. */
    private void sidebar(List<String> lines) {
        boolean started = run.floor() != null;
        var before = secrets;
        if (run.update(lines) && started) secrets = new MapSecrets();
        secrets = RUN.sync(values, run, clock.millis(), secrets);
        dirty |= before != secrets;
    }

    private void start() {
        stop();
        boss = false;
        runLayout = null;
        bloodSeen = false;
        links = new MapPuzzleLinks();
        done = new RoomDone();
        secrets = new MapSecrets();
        jobs = new TeamJobs();
        tick();
    }

    private void stop() {
        if (watch != null) watch.close();
        watch = null;
        clear();
    }

    private void clear() {
        if (picture == null) return;
        done.clearPosition();
        picture = null;
        grid = labelled = null;
        layout = null;
        roster = null;
        for (var output : List.of(card, rooms, cleared, greens, unopened, failed, room, state, unsure, blood))
            output.clear();
        view.clear();
        model.clear();
        told.clear();
        doing = List.of();
        marks = null;
        glide.clear();
        steps = shown = List.of();
        self = null;
        seen = null;
    }

    private void tick() {
        if (!maps.available() || (boss && settings.get(HIDE_IN_BOSS))
                || !"dungeon".equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))) {
            if (watch != null) stop();
            return;
        }
        if (watch == null) watch = maps.watch();
        var next = maps.latest().orElse(null);
        if (next == null) {
            clear();
            return;
        }
        boolean changed = !next.equals(picture) || (awaitingFloor && values.get(DungeonRun.FLOOR).isPresent());
        long now = clock.millis();
        if (changed) read(next, now);
        if (grid == null) return;
        links.tab(values.get(MapPuzzleLinks.BOARD).orElse(null), now);
        if (links.resolve(now)) {
            labelled = grid.labelled(links);
            dirty = true;
        }
        var team = values.get(MapMarks.ROSTER).orElse(EMPTY);
        boolean moved = changed || roster != team;
        if (moved) {
            if (roster != team) {
                name = "";
                for (var mate : team.mates()) if (mate.self()) name = mate.name();
            }
            roster = team;
            var placed = MapMarks.place(picture, layout, grid, team, marks == null ? List.of() : marks.spots());
            dirty |= marks == null || !placed.players().equals(marks.players());
            marks = placed;
            if (marks.unsure()) unsure.set(true);
            else unsure.clear();
        }
        int tile = frame == null ? player.feet().map(MapMarks::feet).orElse(-1) : layout.tile(frame.x(), frame.y());
        var here = grid.tiles().get(tile);
        if (here == null || !here.discovered()) tile = -1;
        var bar = values.get(SkyblockValues.ROOM_SECRETS_TOTAL).flatMap(all -> values.get(SkyblockValues.ROOM_SECRETS_FOUND)
                .map(some -> new MapSecrets.Count(some.intValue(), all.intValue()))).orElse(null);
        dirty |= secrets.read(tile < 0 ? null : here, bar, now);
        if (!boss) {
            done.move(tile, here, now);
            MapRoom check;
            while ((check = done.next(now)) != null) notice(labelled.tiles().get(check.first()));
        }
        var look = player.look().orElse(null);
        String heading = frame == null ? "" : MapMarks.arrow(look == null ? frame.rotation() * 22.5 : look.yaw());
        var names = values.get(DungeonRooms.TABLE).map(DungeonRooms.Table::names).orElse(Map.of());
        // Times on it move in steps of five seconds.
        if (moved || ++rested >= 10) {
            rested = 0;
            var busy = jobs.read(marks, labelled, team.mates(), names, now);
            if (!busy.equals(doing)) {
                doing = busy;
                dirty = true;
            }
            rounds.set(jobs.cleared());
        }
        var walked = glide.step(marks.spots());
        var mates = walked == steps ? shown : rounded(walked);
        steps = walked;
        var me = frame == null ? null : MapMarks.self(player.feet().orElse(null), frame, layout);
        if (me != null) me = rounded(me);
        dirty |= !mates.equals(shown) || !Objects.equals(me, self);
        shown = mates;
        self = me;
        if (!dirty && tile == own && heading.equals(arrow)) return;
        own = tile;
        arrow = heading;
        dirty = false;
        if (own < 0) {
            room.clear();
            state.clear();
        } else {
            room.set(key(here.kind()));
            state.set(key(here.state()));
        }
        var picked = new RolePlanner.View(labelled, marks.players(), own, names, secrets.rooms(), name);
        if (!picked.equals(seen)) view.set(seen = picked);
        if (options == null) options = new MapCard.Options(settings.get(CELL).intValue(), settings.get(LEGEND),
                settings.get(PLAYERS), settings.get(OWN_ARROW), settings.get(CHECKMARKS),
                settings.get(UNOPENED), settings.get(PUZZLE_NAMES), settings.get(SECRETS), settings.get(HEADS),
                leaping && settings.get(LEAP_NAMES), colors, Comfort.safeColors(values));
        var drawing = new MapCard(labelled, layout, new MapMarks(marks.players(), marks.unsure(), shown), self, own, arrow,
                options, names, secrets.rooms(), values.get(SpeedrunRoles.MARK).orElse(-1),
                settings.get(TEAM) ? doing : List.of());
        model.set(drawing);
        if (settings.get(HUD)) card.set(MapCard.render(drawing, sheet));
        else card.clear();
        if (settings.get(HUD) && !drawing.jobs().isEmpty()) told.set(true);
        else told.clear();
    }

    /** Half a pixel is less than anyone sees, and the card rests while nobody walks. */
    private static MapMarks.Spot rounded(MapMarks.Spot spot) {
        return new MapMarks.Spot(Math.round(spot.x() * 2) / 2.0, Math.round(spot.y() * 2) / 2.0, spot.name(), spot.cls());
    }

    private static List<MapMarks.Spot> rounded(List<MapMarks.Spot> spots) {
        var out = new MapMarks.Spot[spots.size()];
        for (int i = 0; i < out.length; i++) out[i] = rounded(spots.get(i));
        return List.of(out);
    }

    private void read(MapPicture next, long now) {
        if (grid != null && next.sameColors(picture)) {
            // Somebody moved. The rooms are read again when they change.
            picture = next;
            frame = own(next);
            return;
        }
        if (!MapLayout.showsRooms(next)) {
            clear();
            picture = next;
            return;
        }
        String floor = values.get(DungeonRun.FLOOR).orElse("");
        // No grid is found while the arrow is between two squares, in a doorway or inside a big room. The run's grid stays.
        var found = MapLayout.find(next, floor)
                .or(() -> runId == next.mapId() ? Optional.ofNullable(runLayout) : Optional.empty());
        awaitingFloor = found.isEmpty() && floor.isEmpty();
        if (found.isEmpty()) {
            clear();
            picture = next;
            return;
        }
        var geometry = found.get();
        boolean baseline = picture == null || next.mapId() != picture.mapId() || !geometry.equals(layout);
        if (runLayout != null && (runId != next.mapId() || !runLayout.equals(geometry))) {
            links = new MapPuzzleLinks();
            done = new RoomDone();
            bloodSeen = false;
            blood.clear();
        }
        runLayout = geometry;
        runId = next.mapId();
        picture = next;
        layout = geometry;
        frame = own(next);
        decodes++;
        var decoded = MapDecoder.decode(next, layout);
        if (!baseline && decoded.equals(grid)) return;
        var previous = baseline ? null : grid;
        grid = decoded;
        labelled = links.hasLabels() ? grid.labelled(links) : grid;
        if (grid.rooms().stream().noneMatch(MapRoom::discovered)) {
            clear();
            picture = next;
            return;
        }
        dirty = true;
        long seen = 0, white = 0, green = 0, lost = 0;
        for (var r : grid.rooms()) {
            if (!r.discovered()) continue;
            seen++;
            if (r.kind() == Kind.BLOOD) bloodSeen = true;
            if (r.state() == State.WHITE) white++;
            if (r.state() == State.GREEN) green++;
            if (r.state() == State.FAILED) lost++;
            if (previous != null) transition(previous, r, now);
            else if (!boss) done.observe(r, null);
        }
        if (bloodSeen) blood.set(true);
        count(rooms, seen);
        count(cleared, white + green);
        count(greens, green);
        count(unopened, grid.rooms().size() - seen);
        count(failed, lost);
    }

    private static MapMarker own(MapPicture map) {
        for (var mark : map.markers()) if (mark.type().equals("frame")) return mark;
        return null;
    }

    private void transition(MapDecoder previous, MapRoom r, long now) {
        var old = previous.tiles().get(r.first());
        State before = old != null && old.kind() == r.kind() ? old.state() : null;
        if (before == r.state()) return;
        if (!boss) done.observe(r, before);
        if (before == null) return;
        links.changed(r, now);
        var fields = new HashMap<String, Object>();
        fields.put("type", key(r.kind()));
        fields.put("state", key(r.state()));
        fields.put("tile", r.first() % 6 + "," + r.first() / 6);
        String puzzle = labelled.tiles().get(r.first()).puzzle();
        if (!puzzle.isEmpty()) fields.put("puzzle", puzzle);
        triggers.fire(Id.of("dungeons.map_room_state"), fields);
    }

    private void notice(MapRoom check) {
        String name = RoomDone.name(check, values.get(DungeonRooms.TABLE).map(DungeonRooms.Table::names).orElse(Map.of()));
        var fields = new HashMap<String, Object>();
        fields.put("type", key(check.kind()));
        fields.put("state", key(check.state()));
        if (!name.isEmpty()) fields.put("room", name);
        triggers.fire(Id.of("dungeons.room_done"), fields);

        String mode = settings.get(ROOM_DONE);
        if (!mode.equals("both") && !mode.equals(check.state() == State.WHITE ? "cleared" : "secrets")) return;
        if (settings.get(ROOM_DONE_LINE)) alerts.line(RoomDone.line(check.state(), name) + left(check), 2);
        SoundChoice.parse(settings.get(ROOM_DONE_SOUND))
                .filter(choice -> choice.kind() != SoundChoice.Kind.NONE).ifPresent(alerts::play);
    }

    /** A cleared room may still have secrets. */
    private String left(MapRoom check) {
        String count = secrets.text(check);
        return count.isEmpty() ? "" : " · " + count;
    }

    private static String key(Enum<?> value) { return value.name().toLowerCase(Locale.ROOT); }

    private static void count(ValuePublisher<Long> output, long value) {
        if (value > 0) output.set(value);
        else output.clear();
    }
}
