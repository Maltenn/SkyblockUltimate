package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.world.GuideLineInput.Target;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

/** A single local destination, valid only on the island where it was requested. */
@RegisterFeature(id = "world.guide_line")
public final class GuideLine implements Feature {
    private static final String PREFIX = "world.guide_line.";
    public static final Setting<Long> RADIUS = Setting.wholeNumber(PREFIX + "radius", 3, 1, 16);
    public static final Setting<Boolean> CLEAR = Setting.toggle(PREFIX + "clear_on_arrival", true);
    public static final Setting<Boolean> BEAM = Setting.toggle(PREFIX + "beam", true);
    public static final Setting<Boolean> WALLS = Setting.toggle(PREFIX + "through_walls", true);
    public static final Setting<String> COLOR = Setting.color(PREFIX + "color", "FF7AA2F7");
    public static final Setting<Boolean> NOTIFY = Setting.toggle(PREFIX + "notify", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final Setting<Boolean> FOLLOW = Setting.toggle(PREFIX + "follow_chat", false);

    /** Also stays true while one line replaces another, and while a way out of danger is drawn instead. */
    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("world.guide_line_active", Boolean.class);
    static final ValueKey<String> TARGET = ValueKey.of("world.guide_line_target", String.class);
    static final ValueKey<String> NAME = ValueKey.of("world.guide_line_name", String.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of("world.guide_line_distance", Long.class);
    static final ValueKey<Long> ETA = ValueKey.of("world.guide_line_eta", Long.class);
    static final ValueKey<String> BEARING = ValueKey.of("world.guide_line_bearing", String.class);
    static final Id COMMAND = Id.of("world.guide_line_command");
    static final Id SET = Id.of("world.guide_line_set");
    static final Id REACHED = Id.of("world.guide_line_reached");
    static final Id CLEARED = Id.of("world.guide_line_cleared");
    static final Id GUIDE = Id.of("world.guide_line_guide");
    static final Id GUIDED_ARRIVAL = Id.of("world.guide_line_guided_arrival");

    private FeatureContext context;
    private Settings settings;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private PlayerPosition player;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<String> coordinates, name, bearing;
    private ValuePublisher<Long> distance, eta;
    private String island;
    private Subscription shares, timer;
    private WorldShapes.Handle shapes, path;
    private WalkedPaths.Trail trail;
    private Route route = Route.NONE;
    /** The place of the line that runs: among what the player asked for, or among the tasks for one nobody asked for. */
    private GuideLines.Line ground, asked, offered;
    /** Whether our line is drawn, and not a way out of danger. */
    private boolean leads;
    private GuideLineShapes style;
    private GuideLineTrack track;
    private Vec3 lastFeet;
    private double drawnHeight = Double.NaN;
    private String direction;
    private long metres = -1;
    private long seconds = -1;
    private int ticks;
    /** Whether arrival needs no line: the player sees the NPC they were led to. */
    private boolean silent;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        player = context.service(PlayerPosition.class);
        trail = context.service(WalkedPaths.class).trail();
        Runnable redraw = () -> {
            if (track != null) player.feet().ifPresent(this::draw);
        };
        asked = context.own(context.service(GuideLines.class).join(context.featureId(), GuideLines.Rank.ASKED, redraw));
        offered = context.own(context.service(GuideLines.class).join(context.featureId(), GuideLines.Rank.TASK, redraw));
        ground = asked;
        Values values = context.service(Values.class);
        active = context.own(values.publish(ACTIVE));
        coordinates = context.own(values.publish(TARGET));
        name = context.own(values.publish(NAME));
        bearing = context.own(values.publish(BEARING));
        distance = context.own(values.publish(DISTANCE));
        eta = context.own(values.publish(ETA));
        active.set(false);
        island = values.get(SkyblockValues.ISLAND).orElse("");
        context.own(values.observe(SkyblockValues.ISLAND, next -> {
            String previous = island;
            island = next.orElse("");
            if (!island.equals(previous)) clear("island");
        }));
        context.own(triggers.listen(COMMAND, data -> command((String) data.get("text"))));
        context.own(triggers.listen(GUIDE, data -> {
            String label = (String) data.get("name");
            set(new Target((int) data.get("x"), OptionalInt.of((int) data.get("y")), (int) data.get("z"),
                    label.substring(0, Math.min(24, label.length()))), "area", player.feet().orElse(null),
                    Boolean.TRUE.equals(data.get("quiet")), Boolean.TRUE.equals(data.get("offered")));
            silent = track != null && Boolean.TRUE.equals(data.get("silent"));
        }));
        context.own(triggers.listen(GUIDED_ARRIVAL, ignored -> {
            if (track != null) {
                checkArrival(track.target, 0, settings.get(RADIUS));
                clear("arrived");
            }
        }));
        context.own(() -> {
            follow(false);
            clear("off");
        });
        follow(settings.get(FOLLOW));
        context.own(settings.onChange(FOLLOW, this::follow));
        restyle();
        for (var key : List.of(BEAM, WALLS, COLOR)) context.own(settings.onChange(key, ignored -> restyle()));
        for (var key : List.of(RADIUS, CLEAR, NOTIFY, SOUND)) {
            context.own(settings.onChange(key, ignored -> {
                if (track != null) player.feet().ifPresent(feet -> update(feet, false));
            }));
        }
    }

    private void restyle() {
        int color = ColorCode.of(settings.get(COLOR), COLOR);
        style = new GuideLineShapes(color, settings.get(WALLS), settings.get(BEAM));
        drawnHeight = Double.NaN;
        if (track != null) player.feet().ifPresent(this::draw);
    }

    private void follow(boolean enabled) {
        if (shares != null) shares.close();
        shares = enabled ? triggers.listen(ChatCoords.ADDED, data -> {
            if (track == null && !island.isEmpty()) {
                set(new Target((int) data.get("x"), OptionalInt.of((int) data.get("y")),
                        (int) data.get("z"), (String) data.get("sender")), "chat", player.feet().orElse(null));
            }
        }) : null;
    }

    private void command(String text) {
        if (island.isEmpty()) return;
        var feet = player.feet();
        var result = GuideLineInput.resolve(text, feet, context.service(Waypoints.class).savedOn(island));
        switch (result.request()) {
            case GuideLineInput.Status ignored -> reply(track == null ? "No line yet. Try /sbu line 100 70 -50 or /sbu line and a waypoint's name" : status());
            case GuideLineInput.Off ignored -> {
                reply(track == null ? "No line to end" : "Line ended");
                clear("command");
            }
            case GuideLineInput.Problem problem -> reply(problem.message());
            case Target target -> set(target, result.source(), feet.orElse(null));
        }
    }

    private void reply(String message) {
        alerts.chat(message);
    }

    private String status() {
        return "Line to " + track.target.label() + (metres < 0 ? "" : " · " + metres + " m");
    }

    private void set(Target target, String source, Vec3 feet) {
        set(target, source, feet, false, false);
    }

    /** @param unasked a line the player did not ask for: it waits for what they began themselves */
    private void set(Target target, String source, Vec3 feet, boolean quiet, boolean unasked) {
        clear("replaced");
        var lane = unasked ? offered : asked;
        if (lane != ground) {
            ground.rest();
            ground = lane;
        }
        var next = new GuideLineTrack(target, clock.millis());
        if (feet != null && next.distance(feet) <= settings.get(RADIUS)) {
            active.set(false);
            ground.rest();
            if (quiet) return;
            if (!source.equals("chat")) reply("Already there");
            return;
        }
        track = next;
        coordinates.set(target.coordinates());
        if (!target.name().isBlank()) name.set(target.name());
        active.set(true);
        leads = ground.lead(true);
        ticks = 0;
        timer = context.scheduler().every(1, this::tick);
        if (feet != null) update(feet, true);
        if (!quiet) replyStatus(source);
        publishSet(target, source);
    }

    private void replyStatus(String source) {
        if (!source.equals("chat")) reply(status());
    }

    private void publishSet(Target target, String source) {
        triggers.fire(SET, Map.of("x", target.x(), "y", target.y().orElse(-1), "z", target.z(),
                "has_y", target.y().isPresent(), "name", target.name(), "distance", metres, "source", source));
    }

    private void tick() {
        Vec3 feet = player.feet().orElse(null);
        if (feet == null) {
            track.resetSpeed();
            publishEta(-1);
            ticks = 0;
            lastFeet = null;
            return;
        }
        boolean sample = lastFeet == null || ++ticks == 10;
        if (sample) ticks = 0;
        if (sample || !feet.equals(lastFeet)) update(feet, sample);
    }

    private void update(Vec3 feet, boolean sample) {
        Target target = track.target;
        double d = track.distance(feet);
        long radius = settings.get(RADIUS);
        if (sample) track.sample(d, clock.millis());
        publishEta(track.eta(d));
        if (Math.round(d) != metres) distance.set(metres = Math.round(d));
        if (!feet.equals(lastFeet) || Double.isNaN(drawnHeight)) {
            lastFeet = feet;
            String next = IncomingShares.compass(target.x() + .5 - feet.x(), target.z() + .5 - feet.z());
            if (!next.equals(direction)) bearing.set(direction = next);
            draw(feet);
        } else if (sample) {
            // The way itself can change under a player who stands still: ways are read in the background.
            draw(feet);
        }
        checkArrival(target, d, radius);
    }

    private void checkArrival(Target target, double d, long radius) {
        var arrived = track;
        if (track.reached(d, radius)) {
            if (settings.get(NOTIFY) && !silent) alerts.asked("Arrived · " + target.label(), 2);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
            triggers.fire(REACHED, Map.of("x", target.x(), "y", target.y().orElse(-1), "z", target.z(),
                    "name", target.name(), "seconds", Math.max(0, clock.millis() - track.started) / 1000));
        }
        // Who heard of the arrival may have led on already.
        if (track == arrived && d <= radius && settings.get(CLEAR)) clear("arrived");
    }

    private void publishEta(long next) {
        if (seconds == next) return;
        seconds = next;
        if (seconds < 0) eta.clear();
        else eta.set(seconds);
    }

    private void draw(Vec3 feet) {
        Target target = track.target;
        double x = target.x() + .5, z = target.z() + .5;
        boolean ours = ground.lead(true);
        Route next = !ours ? Route.NONE : target.y().isPresent() ? trail.to(feet, new Vec3(x, target.y().getAsInt() + .5, z)) : trail.to(feet, x, z);
        // The renderer moves the near end. The rest stays put unless the target has no height of its own.
        double height = target.y().isPresent() ? 0 : feet.y() + 1;
        boolean changed = Double.isNaN(drawnHeight) || next != route || ours != leads;
        if (!changed && Math.abs(height - drawnHeight) < .05) return;
        drawnHeight = height;
        route = next;
        leads = ours;
        var drawing = style.draw(target, height, next);
        // The first is the line from the player. Marks and arrival stay without it.
        shapes = show(shapes, ours ? drawing : drawing.subList(1, drawing.size()));
        // The way itself only changes from place to place, not with every step.
        if (changed && (path != null || !next.isEmpty())) path = show(path, next.lines(style.color(), style.throughWalls()));
    }

    private WorldShapes.Handle show(WorldShapes.Handle handle, List<Shape> drawing) {
        if (handle == null) {
            handle = context.service(WorldShapes.class).add(drawing);
            handle.category(MarkerLook.SHARED);
        } else handle.set(drawing);
        return handle;
    }

    private void clear(String reason) {
        if (track == null) return;
        timer.close();
        timer = null;
        if (shapes != null) shapes.close();
        if (path != null) path.close();
        shapes = path = null;
        route = Route.NONE;
        lastFeet = null;
        drawnHeight = Double.NaN;
        direction = null;
        metres = seconds = -1;
        track = null;
        silent = false;
        if (!reason.equals("replaced")) {
            active.set(false);
            ground.rest();
        }
        coordinates.clear();
        name.clear();
        bearing.clear();
        distance.clear();
        eta.clear();
        triggers.fire(CLEARED, Map.of("reason", reason));
    }
}
