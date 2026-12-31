package io.github.maltenn.skyblockultimate.features.world.lobby;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.LobbyPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.world.collect.Lead;
import io.github.maltenn.skyblockultimate.features.world.lobby.LobbyPlaces.Place;
import java.time.Duration;
import java.time.InstantSource;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The presents Hypixel hides in its lobbies in December, outside SkyBlock. Nothing happens until the player clicks one,
 * and it all leaves half an hour after the last one: most people only pass through a lobby. Every winter has new places,
 * so a list is only used in its own.
 */
@RegisterFeature(id = "world.lobby_hunt", where = RegisterFeature.Where.HYPIXEL)
public final class LobbyHunt implements Feature {
    private static final String PREFIX = "world.lobby_hunt.";
    public static final Setting<Boolean> MARKERS = Setting.toggle(PREFIX + "markers", true);
    public static final Setting<Long> MAX_MARKERS = Setting.wholeNumber(PREFIX + "max_markers", 3, 1, 40);
    public static final Setting<Boolean> BEAM = Setting.toggle(PREFIX + "beam", true);
    public static final Setting<String> MARK = MarkStyle.place(PREFIX + "mark", MarkStyle.WALLS);
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "line", true);

    static final ValueKey<Long> LEFT = ValueKey.of("world.lobby_presents_left", Long.class);
    static final ValueKey<Double> DISTANCE = ValueKey.of("world.lobby_present_distance", Double.class);
    static final Id FOUND = Id.of("world.lobby_present_found");
    static final Id TRACKER = Id.of("world_lobby_hunt");
    static final int COLOR = 0xFFFF7A7A;
    static final long GUIDES = Duration.ofMinutes(30).toMillis();
    /** How far marks shine through walls. */
    private static final int NEAR = 48;
    /** Close enough to a way in to be led on from there. */
    private static final int INSIDE = 5;
    /** Until when the player is looking for presents. */
    private static final AcrossWarps<AtomicLong> UNTIL = new AcrossWarps<>(AtomicLong::new);

    private FeatureContext context;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private PlayerPosition position;
    private Tracker tracker;
    private AtomicLong until;
    private LobbyBook book;
    private String lobby = "";
    private Lead<Place> lead;
    private GuideLines.Line ground;
    private WorldShapes.Handle marks, line;
    private List<Shape> marked = List.of(), drawn = List.of();
    private final Set<Vec3> entered = new HashSet<>();
    private Place led, stood;
    private Subscription timer;
    private ValuePublisher<Long> left;
    private ValuePublisher<Double> distance;
    private ValuePublisher<LobbyCard> card;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        if (LobbyPlaces.BUNDLED.year() != winter(clock)) return;
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        position = context.service(PlayerPosition.class);
        tracker = context.service(Trackers.class).account(TRACKER);
        until = UNTIL.of(values);
        var enabled = Setting.toggle(context.featureId() + ".enabled", true);
        context.own(() -> {
            if (!settings.get(enabled)) UNTIL.forget(values);
        });
        book = LobbyBook.restore(LobbyPlaces.BUNDLED, tracker.label("found").orElse(""));
        lead = new Lead<>(context.service(WalkedPaths.class), settings, Place::center, Place::distance, true);
        var shapes = context.service(WorldShapes.class);
        marks = context.own(shapes.add(List.of()));
        marks.category(MarkerLook.HELPERS);
        marks.style(MARK);
        line = context.own(shapes.add(List.of()));
        line.category(MarkerLook.ROUTE);
        ground = context.own(context.service(GuideLines.class).join(context.featureId(), GuideLines.Rank.STARTED, this::step));
        left = context.own(values.publish(LEFT));
        distance = context.own(values.publish(DISTANCE));
        card = context.own(values.publish(LobbyCard.CARD));
        context.own(context.service(Hud.class).add(LobbyCard.widget()));
        context.own(this::stop);
        for (var setting : List.of(MARKERS, MAX_MARKERS, MARK, BEAM, LINE)) context.own(settings.onChange(setting, ignored -> step()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), LobbyPatterns.PRESENT, m -> found(m.number("found"), m.number("total"))));
        context.own(chat.on(context.featureId(), LobbyPatterns.PRESENT_AGAIN, m -> again()));
        context.own(chat.on(context.featureId(), LobbyPatterns.PRESENTS_ALL, m -> all()));
        context.own(values.observe(SkyblockValues.LOBBY, ignored -> enter()));
        context.own(values.observe(SkyblockValues.ALPHA, ignored -> enter()));
        enter();
    }

    /** The winter a date belongs to: the event may run into the new year. */
    static int winter(InstantSource clock) {
        LocalDate day = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
        return day.getMonthValue() <= 2 ? day.getYear() - 1 : day.getYear();
    }

    /** The test network has an event of its own, if any. */
    private void enter() {
        String now = values.get(SkyblockValues.ALPHA).orElse(false) ? "" : values.get(SkyblockValues.LOBBY).orElse("");
        if (!now.equals(lobby)) {
            lobby = now;
            lead.clear();
            entered.clear();
            led = stood = null;
        }
        run();
    }

    private void found(long count, long total) {
        if (lobby.isEmpty()) return;
        var hit = book.tick(lobby, position.feet());
        look();
        Map<String, Object> fields = new HashMap<>(Map.of("lobby", LobbyPlaces.name(lobby), "found", count, "total", total,
                "left", (long) book.missing(lobby).size()));
        hit.ifPresent(p -> fields.putAll(Map.of("x", (long) p.x(), "y", (long) p.y(), "z", (long) p.z())));
        context.service(Triggers.class).fire(FOUND, Map.copyOf(fields));
    }

    /** No news, it only corrects the list. */
    private void again() {
        if (lobby.isEmpty()) return;
        book.tick(lobby, position.feet());
        look();
    }

    private void all() {
        if (lobby.isEmpty()) return;
        book.all();
        look();
    }

    private void look() {
        until.set(clock.millis() + GUIDES);
        tracker.setLabel("found", book.save());
        run();
    }

    private boolean guiding() { return !lobby.isEmpty() && clock.millis() < until.get() && !book.done(); }

    private void run() {
        if (!guiding()) {
            stop();
            clear();
            return;
        }
        if (timer == null) timer = context.scheduler().every(10, this::step);
        step();
    }

    private void step() {
        if (timer == null) return;
        if (!guiding()) {
            run();
            return;
        }
        Vec3 feet = position.feet().orElse(null);
        List<Place> missing = book.missing(lobby);
        if (feet == null || missing.isEmpty()) {
            clear();
            // With places left here only the player is missing, for a moment.
            var next = missing.isEmpty() ? book.next(lobby) : Optional.<LobbyBook.Next>empty();
            next.ifPresent(n -> card.set(new LobbyCard(0, null, LobbyPlaces.name(n.lobby()), n.left())));
            return;
        }
        missing = missing.stream().sorted(Comparator.comparingDouble(p -> p.distance(feet))).toList();
        boolean lines = settings.get(MARKERS) && settings.get(LINE);
        Place target = choose(feet, missing, lines && ground.waits());
        if (target == null) {
            clear();
            return;
        }
        Vec3 aim = aim(feet, target);
        double away = target.distance(feet);
        left.set((long) missing.size());
        distance.set(Math.round(away * 10) / 10.0);
        card.set(new LobbyCard(missing.size(), Math.round(away), "", 0));
        mark(settings.get(MARKERS) ? marks(feet, target, aim, missing) : List.of());
        if (!lines) ground.rest();
        draw(lines && ground.lead(true) ? List.of(new Shape.Guide(aim, false, COLOR, false)) : List.of());
    }

    /** The nearest, but a place the player stood at is kept until it is found or left behind, so that it counts as empty. */
    private Place choose(Vec3 feet, List<Place> missing, boolean waits) {
        if (waits) {
            stood = null;
            return lead.pause(feet, missing);
        }
        if (lead.there(feet)) stood = lead.target();
        Place target = lead.choose(feet, missing, stood == null || !stood.equals(lead.target()));
        if (stood != null && !stood.equals(target)) stood = null;
        return target;
    }

    /** The first way in that the player has not passed yet, or the present. A way passed for one present counts for the next. */
    private Vec3 aim(Vec3 feet, Place target) {
        if (target != led) {
            entered.retainAll(target.ways());
            led = target;
        }
        if (target.distance(feet) <= INSIDE) return target.center();
        // Whoever stands at an inner way is past the outer ones.
        for (int i = target.ways().size() - 1; i >= 0; i--) {
            if (target.ways().get(i).distanceTo(feet) <= INSIDE) entered.addAll(target.ways().subList(0, i + 1));
        }
        return target.ways().stream().filter(w -> !entered.contains(w)).findFirst().orElse(target.center());
    }

    private List<Shape> marks(Vec3 feet, Place target, Vec3 aim, List<Place> missing) {
        List<Shape> next = new ArrayList<>();
        for (Place place : lead.marked(missing, settings.get(MAX_MARKERS).intValue())) {
            boolean through = place.distance(feet) <= NEAR;
            next.add(new Shape.Outline(Box.block(place.x(), place.y(), place.z()), COLOR, false, through));
            next.add(new Shape.Label(place.center().add(0, 1.2, 0), "Present", COLOR, through, true));
        }
        boolean outside = !aim.equals(target.center());
        // The way in is no present: an outline there stands for the name when names are off.
        if (outside && !MarkStyle.named(settings.get(MARK))) {
            next.add(new Shape.Outline(Box.around(aim, 1, 2), COLOR, false, aim.distanceTo(feet) <= NEAR));
        }
        if (outside) next.add(new Shape.Label(aim.add(0, 1.7, 0), "Way in", COLOR, aim.distanceTo(feet) <= NEAR, true));
        if (settings.get(BEAM)) next.add(new Shape.Beam(aim, COLOR));
        return List.copyOf(next);
    }

    private void mark(List<Shape> next) {
        if (next.equals(marked)) return;
        marked = next;
        marks.set(next);
    }

    private void draw(List<Shape> next) {
        if (next.equals(drawn)) return;
        drawn = next;
        line.set(next);
    }

    private void clear() {
        lead.rest();
        stood = null;
        left.clear();
        distance.clear();
        card.clear();
        mark(List.of());
        draw(List.of());
        ground.rest();
    }

    private void stop() {
        if (timer != null) timer.close();
        timer = null;
    }
}
