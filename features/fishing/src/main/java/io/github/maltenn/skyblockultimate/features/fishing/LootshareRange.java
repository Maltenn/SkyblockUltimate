package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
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
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.fishing.LootshareBook.Sample;
import io.github.maltenn.skyblockultimate.features.fishing.LootshareBook.Verdict;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Local range estimates checked against the game's assistance messages (#465). */
@RegisterFeature(id = "fishing.lootshare")
public final class LootshareRange implements Feature {
    private static final String PREFIX = "fishing.lootshare.";
    public static final Setting<Double> RADIUS = Setting.number(PREFIX + "radius", 30.0, 5, 64);
    public static final Setting<String> MIN_RARITY = Setting.text(PREFIX + "min_rarity", "legendary");
    public static final Setting<String> CREATURES = Setting.text(PREFIX + "creatures", "").more();
    public static final Setting<Boolean> HELPER = Setting.toggle(PREFIX + "helper", false);
    public static final Setting<Boolean> RING = Setting.toggle(PREFIX + "ring", true);
    public static final Setting<Long> RINGS = Setting.wholeNumber(PREFIX + "rings", 1, 1, 3).onlyIf(RING);
    public static final Setting<Boolean> EDGE_LABEL = Setting.toggle(PREFIX + "edge_label", true).more().onlyIf(RING);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> LEFT_ALERT = Setting.toggle(PREFIX + "left_alert", true);
    public static final Setting<Boolean> MISSED_ALERT = Setting.toggle(PREFIX + "missed_alert", false).more();
    public static final Setting<Boolean> CALL_ALERT = Setting.toggle(PREFIX + "call_alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final Setting<Long> CONFIRM_SECONDS = Setting.wholeNumber(PREFIX + "confirm_seconds", 5, 1, 15);
    public static final Setting<Long> FORGET_MINUTES = Setting.wholeNumber(PREFIX + "forget_minutes", 6, 1, 15);
    public static final Setting<String> COLOR_INSIDE = Setting.color(PREFIX + "color_inside", "FF9ECE6A");
    public static final Setting<String> COLOR_EDGE = Setting.color(PREFIX + "color_edge", "FFE0AF68");
    public static final Setting<String> COLOR_OUTSIDE = Setting.color(PREFIX + "color_outside", "99C0CAF5");

    public static final ValueKey<String> TARGET = ValueKey.of("fishing.lootshare_target", String.class);
    public static final ValueKey<Double> DISTANCE = ValueKey.of("fishing.lootshare_distance", Double.class);
    public static final ValueKey<Double> MARGIN = ValueKey.of("fishing.lootshare_margin", Double.class);
    public static final ValueKey<Boolean> IN = ValueKey.of("fishing.lootshare_in", Boolean.class);
    public static final ValueKey<Long> VISIBLE = ValueKey.of("fishing.lootshare_visible", Long.class);
    public static final ValueKey<Long> INSIDE = ValueKey.of("fishing.lootshare_inside", Long.class);
    public static final ValueKey<Long> SHARED = ValueKey.of("fishing.lootshares_session", Long.class);
    public static final ValueKey<Long> MISSED_SESSION = ValueKey.of("fishing.lootshare_missed_session", Long.class);
    public static final ValueKey<Double> FARTHEST = ValueKey.of("fishing.lootshare_farthest", Double.class);
    private static final ValueKey<Card> CARD = ValueKey.of("fishing.lootshare_card", Card.class);

    /** A loot share came in. */
    static final Id RECEIVED = Id.of("fishing.lootshare_received");

    private ValuePublisher<String> target;
    private ValuePublisher<Double> distance;
    private ValuePublisher<Double> margin;
    private ValuePublisher<Boolean> inRange;
    private ValuePublisher<Long> visible;
    private ValuePublisher<Long> inside;
    private ValuePublisher<Long> shared;
    private ValuePublisher<Long> missedSession;
    private ValuePublisher<Double> farthest;
    private ValuePublisher<Card> card;
    private final RareCreatures creatures = new RareCreatures();
    private final SpeciesCounter counter = new SpeciesCounter();
    private final LootshareBook book = new LootshareBook();
    private final Map<Integer, Vec3> bodies = new HashMap<>();
    private Settings settings;
    private Values values;
    private Mobs mobs;
    private Subscription need;
    private Scheduler scheduler;
    private boolean drawQueued;
    private WorldShapes.Handle shapes;
    private Tracker tracker;
    private InstantSource clock;
    private Triggers triggers;
    private Alerts alerts;
    private Instant lastCall;
    private Instant lastRead;
    private double radius;
    private int green;
    private int amber;
    private int outside;

    @Override
    public void activate(FeatureContext context) {
        FishingActivity.READING.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(Id.of("fishing_lootshare"));
        context.own(tracker.onReset(() -> {
            book.clearBest();
            publish();
        }));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        target = context.own(values.publish(TARGET));
        distance = context.own(values.publish(DISTANCE));
        margin = context.own(values.publish(MARGIN));
        inRange = context.own(values.publish(IN));
        visible = context.own(values.publish(VISIBLE));
        inside = context.own(values.publish(INSIDE));
        shared = context.own(values.publish(SHARED));
        missedSession = context.own(values.publish(MISSED_SESSION));
        farthest = context.own(values.publish(FARTHEST));
        card = context.own(values.publish(CARD));
        creatures.keepEnds();
        context.own((Subscription) this::release);
        scheduler = context.scheduler();
        // Let a cast settle for one tick. Catches, helper mode and tracked bodies acquire immediately.
        context.own(values.observe(FishingTracker.ACTIVE, active -> {
            if (active.orElse(false)) scheduler.after(1, this::demand);
            else demand();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        SeaCreatureSpecies.listen(context, counter, clock, (species, inline) -> {
            Instant now = clock.instant();
            int count = counter.count(now, inline, true);
            if (allowed()) {
                creatures.caught(species, count, now);
                demand();
            }
        });
        SeaCreatureSpecies.cocoons(context, species -> {
            if (allowed()) creatures.cocooned(species, clock.instant());
        });
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), LootsharePatterns.SHARE, ignored -> received()));
        context.own(chat.on(context.featureId(), LootsharePatterns.CALL, ignored -> called()));
        context.on(MobsUpdated.class, event -> {
            if (!allowed()) return;
            Instant now = clock.instant();
            boolean tracked = creatures.tracking();
            creatures.snapshot(event.mobs(), mobs.player(), now);
            if (!tracked && !creatures.tracking()) {
                drain(now);
                return;
            }
            lastRead = now;
            bodies.clear();
            for (Mob mob : event.mobs()) {
                if (mob.box().isPresent()) bodies.put(mob.id(), mob.position());
            }
            read(now);
        });
        context.on(MobDied.class, event -> {
            if (!allowed() || !creatures.tracking()) return;
            Instant now = clock.instant();
            creatures.died(event.id(), now);
            book.died(event.id());
            drain(now);
            publish();
        });
        context.scheduler().every(20, this::tick);
        context.own(settings.onChange(MIN_RARITY, ignored -> configure()));
        context.own(settings.onChange(CREATURES, ignored -> configure()));
        context.own(settings.onChange(FORGET_MINUTES, ignored -> configure()));
        for (Setting<?> setting : List.of(RADIUS, HELPER, RING, RINGS, EDGE_LABEL, HUD, COLOR_INSIDE,
                COLOR_EDGE, COLOR_OUTSIDE, CONFIRM_SECONDS, LEFT_ALERT, MISSED_ALERT, CALL_ALERT, SOUND)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        configure();
        context.own(context.service(Hud.class).add(widget()));
    }

    private boolean allowed() { return allowed(values); }

    static boolean allowed(Values values) {
        return switch (values.get(SkyblockValues.ISLAND).orElse("")) {
            case "dungeon", "kuudra", "kuudras_hollow" -> false;
            default -> true;
        };
    }

    private void demand() {
        if (!allowed() || !(settings.get(HELPER) || creatures.tracking()
                || values.get(FishingTracker.ACTIVE).orElse(false))) release();
        else if (need == null) need = mobs.need();
    }

    private void release() {
        Subscription old = need;
        need = null;
        if (old != null) old.close();
    }

    private void reset() {
        counter.cancel();
        creatures.clear();
        bodies.clear();
        lastRead = null;
        book.clearTracks();
        lastCall = null;
        publish();
    }

    private void configure() {
        creatures.configure(settings.get(MIN_RARITY), settings.get(FORGET_MINUTES), settings.get(CREATURES));
        refresh();
    }

    private void refresh() {
        radius = settings.get(RADIUS);
        green = ColorCode.of(settings.get(COLOR_INSIDE), COLOR_INSIDE);
        amber = ColorCode.of(settings.get(COLOR_EDGE), COLOR_EDGE);
        outside = ColorCode.of(settings.get(COLOR_OUTSIDE), COLOR_OUTSIDE);
        book.confirmSeconds(settings.get(CONFIRM_SECONDS));
        Instant now = clock.instant();
        if (lastRead == null || !now.isBefore(lastRead.plusSeconds(10))) {
            book.ended(List.of(), now);
            publish();
        }
        else read(lastRead);
    }

    private void read(Instant now) {
        var live = creatures.fights(now).stream()
                .filter(f -> bodies.containsKey(f.mobId()) && mobs.player().isPresent()).toList();
        var changes = book.update(live, radius, 1, now);
        drain(now);
        for (var change : changes) {
            if (change instanceof LootshareBook.Left left) {
                String name = left.species().name();
                triggers.fire(Id.of("fishing.lootshare_left"), Map.of("name", name,
                        "species", left.species().key(), "distance", left.distance()));
                if (settings.get(LEFT_ALERT)) {
                    alerts.urgent("Leaving lootshare · " + name + " " + Math.round(left.distance()) + " m", 2);
                    if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
                }
            }
        }
        publish();
    }

    private void drain(Instant now) {
        creatures.drain();
        book.ended(creatures.drainEnded(), now);
    }

    private void tick() {
        if (!allowed()) return;
        Instant now = clock.instant();
        if (creatures.tracking()) {
            creatures.advance(now);
            drain(now);
            if (!creatures.tracking()) {
                bodies.clear();
                lastRead = null;
                book.update(List.of(), radius, 1, now);
            }
        } else if (!book.pending() && tracker.session("shared") == values.get(SHARED).orElse(0L)
                && tracker.session("missed") == values.get(MISSED_SESSION).orElse(0L)) return;
        for (Verdict v : book.expire(now)) {
            if (v.inRange()) tracker.add("in_range_kills", 1);
            if (!v.own() && !v.inRange() && !v.received()) {
                tracker.add("missed", 1);
                if (settings.get(MISSED_ALERT)) {
                    alerts.asked("Missed lootshare · " + v.species().name() + " " + Math.round(v.distance()) + " m", 3);
                }
            }
            triggers.fire(Id.of("fishing.lootshare_result"), Map.of("species", v.species().key(),
                    "name", v.species().name(), "distance", v.distance(), "own", v.own(),
                    "in_range", v.inRange(), "received", v.received()));
        }
        publish();
    }

    private void received() {
        if (!allowed()) return;
        if (tracker.session("shared") == 0) book.clearBest();
        var match = book.received(clock.instant());
        tracker.add("shared", 1);
        if (match.isEmpty()) tracker.add("unmatched", 1);
        else {
            double best = tracker.label("farthest").flatMap(SavedNumbers::decimal).orElse(-1.0);
            if (book.farthestConfirmed() > best) tracker.setLabel("farthest", Double.toString(book.farthestConfirmed()));
        }
        triggers.fire(RECEIVED, Map.of("matched", match.isPresent(),
                "distance", match.map(Verdict::distance).orElse(-1.0)));
        publish();
    }

    private void called() {
        if (!allowed()) return;
        Instant now = clock.instant();
        if (lastCall != null && now.isBefore(lastCall.plusSeconds(5))) return;
        lastCall = now;
        Sample s = book.target().orElse(null);
        String name = s == null ? "" : s.species().name();
        boolean covered = s != null && s.covered();
        String result = s == null ? "no creature seen" : name + (covered ? " in range"
                : " " + blocks(radius - s.distance()) + " m too far");
        if (settings.get(CALL_ALERT)) {
            alerts.notice("minecraft:fishing_rod", "Lootshare · " + result, 2);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        }
        triggers.fire(Id.of("fishing.lootshare_called"), Map.of("in_range", covered,
                "distance", s == null ? -1.0 : s.distance(), "name", name));
    }

    private record Circle(int id, Vec3 centre, double radius, boolean inside, int argb, List<Shape.Line> lines) {}
    private List<Circle> circles = List.of();
    private Shape.Label label;

    private Circle circle(Sample s) {
        Vec3 centre = bodies.get(s.mobId());
        int argb = s.own() ? (green & 0xffffff) | ((green >>> 25) << 24)
                : Math.abs(radius - s.distance()) < 3 ? amber : s.inside() ? green : outside;
        for (Circle c : circles) {
            if (c.id() == s.mobId() && c.inside() == s.inside() && c.argb() == argb
                    && c.radius() == radius && c.centre().distanceTo(centre) <= .5) return c;
        }
        return new Circle(s.mobId(), centre, radius, s.inside(), argb, LootshareRing.ring(centre, radius, 48, argb));
    }

    /** Well inside there is nothing to do: the circle shows where it ends only when you get close to that. */
    private boolean near(Sample s) {
        double spare = radius - s.distance();
        return spare <= EDGE_NEAR && spare >= -EDGE_FAR;
    }

    /** How close to the edge it shows, from inside and from outside. */
    private static final double EDGE_NEAR = 8;
    private static final double EDGE_FAR = 16;

    private void draw(Sample main, List<Sample> live) {
        List<Circle> next = List.of();
        Shape.Label edge = null;
        if (main != null && settings.get(RING) && mobs.player().isPresent()) {
            List<Circle> chosen = new ArrayList<>(3);
            if (near(main)) chosen.add(circle(main));
            int extra = settings.get(RINGS).intValue() - 1;
            if (extra > 0) {
                live.stream().filter(s -> s != main && near(s))
                        .sorted(Comparator.comparingDouble(Sample::distance)).limit(extra)
                        .map(this::circle).forEach(chosen::add);
            }
            next = chosen;
            if (!next.isEmpty() && next.getFirst().id() == main.mobId() && settings.get(EDGE_LABEL)) {
                Circle c = next.getFirst();
                Vec3 point = LootshareRing.edgePoint(c.centre(), mobs.player().orElseThrow(), radius);
                edge = new Shape.Label(point.add(0, .25, 0),
                        blocks(radius - main.distance()) + (main.inside() ? " m to spare" : " m too far"), c.argb(), false, false);
            }
        }
        if (next.equals(circles) && java.util.Objects.equals(label, edge)) return;
        circles = next;
        label = edge;
        List<Shape> all = new ArrayList<>();
        for (Circle c : circles) all.addAll(c.lines());
        if (label != null) all.add(label);
        shapes.set(all);
    }

    private static long blocks(double margin) { return (long) Math.abs(margin); }
    private static double tenth(double d) { return Math.round(d * 10) / 10.0; }

    private void publish() {
        demand();
        Sample s = book.target().orElse(null);
        List<Sample> live = book.visible();
        // Coalesce non-urgent first draws deep inside the circle. Recheck visibility at draw time.
        if (s != null && radius - s.distance() > 16 && circles.isEmpty() && settings.get(RING)) {
            if (!drawQueued) {
                drawQueued = true;
                scheduler.after(1, () -> {
                    drawQueued = false;
                    draw(book.target().orElse(null), book.visible());
                });
            }
        } else draw(s, live);
        if (s == null) {
            target.clear();
            distance.clear();
            margin.clear();
            inRange.clear();
        } else {
            target.set(s.species().name());
            distance.set(tenth(s.distance()));
            margin.set(radius - s.distance());
            inRange.set(s.covered());
        }
        long count = live.stream().filter(Sample::inside).count();
        visible.set((long) live.size());
        inside.set(count);
        long shares = Math.round(tracker.session("shared"));
        long misses = Math.round(tracker.session("missed"));
        if (shares == 0) book.clearBest();
        shared.set(shares);
        missedSession.set(misses);
        double best = book.farthestConfirmed();
        if (best < 0) farthest.clear();
        else farthest.set(tenth(best));
        if (!allowed() || !settings.get(HUD) || s == null && !book.pending() && shares + misses == 0) card.clear();
        else card.set(new Card(s, radius, count, live.size(), shares, misses, best));
    }

    private record Card(Sample sample, double radius, long inside, int visible, long shared, long missed, double best) {}

    private static HudWidget widget() {
        Sample thunder = new Sample(1, SeaCreatureCatalog.byKey("thunder").orElseThrow(), false,
                24, Instant.EPOCH, true, true, 42);
        return HudWidget.builder("fishing.lootshare").name("hud.fishing.lootshare").hiddenByDefault()
                .placement(new Placement(new Placement.Target.Widget(Id.of("fishing.fights")),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, 0, 4, 1f))
                .content(LootshareRange::content).activity(VISIBLE, SHARED, MISSED_SESSION)
                .preview(VISIBLE, 3L).preview(SHARED, 3L).preview(MISSED_SESSION, 1L)
                .preview(CARD, new Card(thunder, 30, 2, 3, 3, 1, 24)).build();
    }

    static Element content(ValueReader values) {
        Card c = values.get(CARD).orElse(null);
        if (c == null) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        Sample s = c.sample();
        Element header = Ui.header("Lootshare");
        if (s != null) {
            double remaining = c.radius() - s.distance();
            boolean edge = Math.abs(remaining) < 3;
            Tone tone = s.own() ? Tone.NEUTRAL : edge ? Tone.WARNING : s.inside() ? Tone.SUCCESS : Tone.DANGER;
            header = Ui.header("Lootshare", Ui.value(s.own() ? "Yours" : edge ? "At the edge"
                    : s.inside() ? "In range" : "Too far", tone));
            rows.add(Ui.row(s.species().name(), blocks(remaining) + (remaining >= 0 ? " m to spare" : " m too far")));
            rows.add(Ui.meter((float) Math.min(1, s.distance() / c.radius()), s.own() ? Tone.ACCENT : tone));
            if (s.percent() >= 0) rows.add(Ui.row("Health", Math.round(s.percent()) + "%"));
        } else if (c.shared() + c.missed() == 0) rows.add(Ui.hint("Waiting for the loot message"));
        if (c.visible() > 1) rows.add(Ui.row("Creatures in range", c.inside() + "/" + c.visible()));
        if (c.shared() + c.missed() > 0) rows.add(Ui.row("This session", c.shared() + " shared · " + c.missed() + " missed"));
        if (c.best() > c.radius()) rows.add(Ui.row("Farthest share", tenth(c.best()) + " m"));
        return Ui.card(header, rows);
    }
}
