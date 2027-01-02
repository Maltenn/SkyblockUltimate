package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.features.foraging.CritterSight.Sighting;
import io.github.maltenn.skyblockultimate.features.foraging.CritterSpots.Spot;

@RegisterFeature(id = "foraging.critters", islands = {"galatea", "foraging_2", "torrhus_canyon", "foraging_3", "lotus_atoll"})
public final class Critters implements Feature {
    private static final String PREFIX = "foraging.critters.";
    /** Mark Birries in Galatea ponds. */
    public static final Setting<Boolean> BIRRIES = Setting.toggle(PREFIX + "birries", true);
    /** Mark green Hideonleaf on Galatea. */
    public static final Setting<Boolean> HIDEONLEAF = Setting.toggle(PREFIX + "hideonleaf", true);
    public static final Setting<Boolean> SHELLWISE = Setting.toggle(PREFIX + "shellwise", true);
    public static final Setting<Boolean> CORALOT = Setting.toggle(PREFIX + "coralot", true);
    public static final Setting<Boolean> BLUE_JAY = Setting.toggle(PREFIX + "blue_jay", true);
    /** Mark Hideonsun in Torrhus Canyon. */
    public static final Setting<Boolean> HIDEONSUN = Setting.toggle(PREFIX + "hideonsun", true);
    /** Mark named Lotum frogs on Lotus Atoll. */
    public static final Setting<Boolean> LOTUM = Setting.toggle(PREFIX + "lotum", true);
    /** Follow the last frog hit or the nearest visible Lotum. */
    public static final Setting<String> LOTUM_LINE = Setting.choice(PREFIX + "lotum_line", "clicked",
            "clicked", "nearest", "off").more().onlyIf(LOTUM);
    /** Maximum distance to a live critter in blocks. */
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 32, 8, 48);
    /** Show live names and distances. */
    public static final Setting<String> MARK = MarkStyle.seen(PREFIX + "mark", MarkStyle.OUTLINE);
    /** Announce new sightings locally. */
    public static final Setting<Boolean> ALERT = Setting.toggle(PREFIX + "alert", false);
    /** Ping with sighting alerts. */
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false).more().onlyIf(ALERT);
    /** Remember sightings and suggest places to check. */
    public static final Setting<Boolean> SPOTS = Setting.toggle(PREFIX + "spots", true);
    public static final Setting<String> SPOT_MARK = MarkStyle.place(PREFIX + "spot_mark", MarkStyle.WALLS).onlyIf(SPOTS).more();
    /** Maximum number of places to mark. */
    public static final Setting<Long> SPOT_MARKERS = Setting.wholeNumber(PREFIX + "spot_markers", 1, 0, 10).onlyIf(SPOTS);
    /** Search distance for learned places in blocks. */
    public static final Setting<Long> SPOT_RANGE = Setting.wholeNumber(PREFIX + "spot_range", 200, 32, 500).onlyIf(SPOTS);
    /** Draw beams over suggested places. */
    public static final Setting<Boolean> SPOT_BEAM = Setting.toggle(PREFIX + "spot_beam", false).more().onlyIf(SPOTS);
    /** Seconds to skip a checked place. */
    public static final Setting<Long> RECHECK_SECONDS = Setting.wholeNumber(PREFIX + "recheck_seconds", 120, 10, 1800).onlyIf(SPOTS);
    /** Comma-separated kind=RRGGBB colours. */
    public static final Setting<String> COLOR = Setting.text(PREFIX + "color", "");
    static final Setting<String> SPOTS_DATA = Setting.text(PREFIX + "spots_data", "");

    public static final ValueKey<Long> NEARBY = ValueKey.of("foraging.critters_nearby", Long.class);
    public static final ValueKey<String> NEAREST = ValueKey.of("foraging.critter_nearest", String.class);
    public static final ValueKey<Double> DISTANCE = ValueKey.of("foraging.critter_nearest_distance", Double.class);
    public static final ValueKey<Long> KNOWN = ValueKey.of("foraging.critter_spots_known", Long.class);
    public static final ValueKey<Double> NEXT = ValueKey.of("foraging.critter_next_spot_distance", Double.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("foraging.critters_caught_session", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("foraging.critters_caught_total", Long.class);

    public static final ValueKey<Double> TARGET_DISTANCE = ValueKey.of("foraging.lotum_target_distance", Double.class);

    private final LotumMatch lotums = new LotumMatch();
    private FeatureContext context;
    private Subscription attacks;
    private Subscription uses;
    private Integer followed;
    private long hitAt;
    private long missingSince = -1;
    private ValuePublisher<Double> targetDistance;

    private final CritterSpots spots = new CritterSpots();
    private final Set<CritterKind> enabled = EnumSet.noneOf(CritterKind.class);
    private final Map<CritterKind, Long> alerted = new EnumMap<>(CritterKind.class);
    private final Map<CritterKind, Integer> colors = new EnumMap<>(CritterKind.class);
    private final TextMemo<CritterKind> names = new TextMemo<>(name -> CritterKind.byName(name).orElse(null));
    private CritterSight sight = new CritterSight();
    private VisibleBlocks blocks;
    /** Critters whose place is kept already. */
    private final Set<Integer> placed = new HashSet<>();
    private static final Told TOLD = new Told(java.time.Duration.ofMillis(CritterSight.FORGET_MS));
    private Told.News news;
    private boolean baseline;
    private String island = "";
    private Set<String> watchedTypes = Set.of();
    private Subscription watch;
    private boolean dirty;
    private long lastSave = -10_000;
    private long caughtUntil;
    private CritterLead lead;
    /** The line to the first place, under the same switch as its beam. */
    private WalkedPaths.Route way = WalkedPaths.Route.NONE;
    private WorldShapes.Handle path;
    private GuideLines.Line ground;
    /** The first place while it is marked. */
    private Spot led;
    private Settings settings;
    private Values values;
    private Mobs mobs;
    private PlayerPosition player;
    private InstantSource clock;
    private WorldShapes.Handle shapes, spotShapes;
    private Tracker tracker;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Long> nearby, known, session, total;
    private ValuePublisher<String> nearest;
    private ValuePublisher<Double> distance, next;
    private ValuePublisher<CritterCard> card;
    private Doing doing;

    @Override
    public void activate(FeatureContext context) {
        ShardCatches.SHARED.join(context);
        this.context = context;
        news = TOLD.open(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        blocks = context.service(VisibleBlocks.class);
        player = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        doing = context.service(Doing.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(Id.of("foraging_critters"));
        context.own(tracker.onReset(() -> redraw(clock.millis())));
        context.own(mobs.need());
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        spotShapes = context.own(context.service(WorldShapes.class).add(List.of()));
        spotShapes.style(SPOT_MARK);
        path = context.own(context.service(WorldShapes.class).add(List.of()));
        path.category(MarkerLook.ROUTE);
        lead = new CritterLead(context.service(WalkedPaths.class));
        ground = context.own(context.service(GuideLines.class).join(context.featureId(),
                GuideLines.Rank.CHOSEN, () -> redraw(clock.millis())));
        nearby = context.own(values.publish(NEARBY));
        known = context.own(values.publish(KNOWN));
        session = context.own(values.publish(SESSION));
        total = context.own(values.publish(TOTAL));
        nearest = context.own(values.publish(NEAREST));
        distance = context.own(values.publish(DISTANCE));
        targetDistance = context.own(values.publish(TARGET_DISTANCE));
        next = context.own(values.publish(NEXT));
        card = context.own(values.publish(CritterCard.KEY));
        context.own(context.service(Hud.class).add(CritterCard.widget()));
        spots.decode(settings.get(SPOTS_DATA));
        parseColors(settings.get(COLOR));
        context.own(() -> {
            if (watch != null) watch.close();
            attacks = null;
            if (uses != null) uses.close();
            uses = null;
            save();
        });
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> changeIsland()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> redraw(clock.millis())));
        context.own(values.observe(Invisibugs.DISTANCE, ignored -> redraw(clock.millis())));
        for (var setting : List.of(BIRRIES, HIDEONLEAF, HIDEONSUN, SHELLWISE, CORALOT, BLUE_JAY, LOTUM)) {
            context.own(settings.onChange(setting, ignored -> {
                subscribe();
                read();
            }));
        }
        context.own(settings.onChange(LOTUM_LINE, ignored -> {
            subscribe();
            redraw(clock.millis());
        }));
        context.own(settings.onChange(RANGE, ignored -> read()));
        for (var setting : List.of(SPOTS, SPOT_BEAM)) {
            context.own(settings.onChange(setting, ignored -> redraw(clock.millis())));
        }
        for (var setting : List.of(SPOT_MARKERS, SPOT_RANGE, RECHECK_SECONDS)) {
            context.own(settings.onChange(setting, ignored -> redraw(clock.millis())));
        }
        context.own(settings.onChange(COLOR, text -> {
            parseColors(text);
            way = WalkedPaths.Route.NONE;
            redraw(clock.millis());
        }));
        context.own(triggers.listen(Id.of("foraging.shard_gained"), this::caught));
        context.on(MobsUpdated.class, ignored -> read());
        context.on(FeatureKeyPressed.class, key -> {
            if (key.feature().equals(context.featureId())) skip();
        });
        context.scheduler().every(10, this::follow);
        context.own(doing.onChange(() -> redraw(clock.millis())));
        changeIsland();
    }

    private void changeIsland() {
        island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        baseline = true;
        followed = null;
        sight = new CritterSight();
        placed.clear();
        lead.rest();
        alerted.clear();
        subscribe();
        redraw(clock.millis());
    }

    private void subscribe() {
        enabled.clear();
        if (settings.get(BIRRIES)) enabled.add(CritterKind.BIRRIES);
        if (settings.get(HIDEONLEAF)) enabled.add(CritterKind.HIDEONLEAF);
        if (settings.get(HIDEONSUN)) enabled.add(CritterKind.HIDEONSUN);
        if (settings.get(SHELLWISE)) enabled.add(CritterKind.SHELLWISE);
        if (settings.get(CORALOT)) enabled.add(CritterKind.CORALOT);
        if (settings.get(BLUE_JAY)) enabled.add(CritterKind.BLUE_JAY);
        if (settings.get(LOTUM)) enabled.add(CritterKind.LOTUM);
        enabled.removeIf(kind -> !kind.livesOn(island));
        if (enabled.contains(CritterKind.LOTUM) && settings.get(LOTUM_LINE).equals("clicked")) {
            if (attacks == null) attacks = context.on(EntityAttacked.class,
                    event -> hit(event.id(), event.position(), event.atMillis()));
            if (uses == null) uses = context.on(EntityUsed.class,
                    event -> hit(event.id(), event.position(), event.atMillis()));
        } else {
            if (attacks != null) attacks.close();
            attacks = null;
            if (uses != null) uses.close();
            uses = null;
            followed = null;
        }
        var old = watch;
        watchedTypes = CritterKind.typeIds(enabled);
        watch = mobs.watchBodies(watchedTypes);
        if (old != null) old.close();
    }

    /** A left or a right click on a frog. */
    private void hit(int id, Vec3 at, long atMillis) {
        Sighting chosen = null;
        double best = 1.5;
        for (var s : sight.visible()) {
            if (s.kind() != CritterKind.LOTUM) continue;
            if (s.id() == id) {
                chosen = s;
                break;
            }
            double d = s.position().distanceTo(at);
            if (d <= best) {
                chosen = s;
                best = d;
            }
        }
        if (chosen == null) return;
        followed = chosen.id();
        hitAt = atMillis;
        missingSince = -1;
        redraw(clock.millis());
    }

    private Sighting target(long now, Optional<Vec3> here) {
        if (!enabled.contains(CritterKind.LOTUM)) return null;
        if (settings.get(LOTUM_LINE).equals("nearest")) {
            return here.flatMap(p -> sight.nearest(p, CritterKind.LOTUM)).orElse(null);
        }
        if (followed == null) return null;
        if (missingSince >= 0 && now - missingSince >= 3000 && missingSince + 3000 <= hitAt + 30_000) {
            followed = null;
            triggers.fire(Id.of("foraging.lotum_lost"), Map.of("seconds", (now - hitAt) / 1000L));
            return null;
        }
        if (now - hitAt >= 30_000) {
            followed = null;
            return null;
        }
        Sighting frog = sight.byId(followed);
        if (frog != null) missingSince = -1;
        else if (missingSince < 0) missingSince = now;
        return frog;
    }

    private Optional<Vec3> feet() {
        return player.feet().or(mobs::player);
    }

    private void read() {
        long now = clock.millis();
        var current = new ArrayList<Sighting>();
        var feet = feet();
        names.begin(ForagingPatterns.CRITTER.compiled());
        if (feet.isPresent() && enabled.contains(CritterKind.LOTUM)) {
            long range = settings.get(RANGE);
            for (var frog : lotums.read(mobs.nearby(), mobs.nameTags(), mobs.bodies())) {
                if (attached(frog.id())) continue;
                if (frog.position().distanceTo(feet.get()) <= range) current.add(frog);
            }
        } else if (feet.isPresent() && !enabled.isEmpty()) {
            Vec3 here = feet.get();
            long range = settings.get(RANGE);
            // A watched body has the final say on type and variant. Never add its tag back
            // through the name fallback if the body was rejected.
            var bodies = new LinkedHashMap<Integer, BodySeen>();
            for (var body : mobs.bodies()) {
                if (watchedTypes.contains(body.type()) && body.position().distanceTo(here) <= range) {
                    bodies.put(body.id(), body);
                }
            }
            for (var mob : mobs.nearby()) {
                var body = bodies.isEmpty() ? null : bodies.remove(mob.id());
                if (mob.position().distanceTo(here) > range) continue;
                var kind = names.get(mob.name());
                if (kind == null || !enabled.contains(kind) || attached(mob.id())) continue;
                if (body != null && CritterKind.of(body, island).orElse(null) != kind) continue;
                if (body == null && !kind.acceptsNameAlone()) continue;
                current.add(new Sighting(mob.id(), kind, mob.position(), mob.box(), true));
            }
            for (var body : bodies.values()) {
                var kind = CritterKind.of(body, island).orElse(null);
                if (kind == null || !enabled.contains(kind) || attached(body.id()) || conflictingTag(body, kind)) continue;
                current.add(new Sighting(body.id(), kind, body.position(), Optional.of(body.box()), false));
            }
        }
        var fresh = sight.update(current, now);
        for (var s : fresh) placed.remove(s.id());
        if (!fresh.isEmpty() && feet.isPresent()) fresh.stream().sorted(Comparator.comparingDouble(s -> s.position().distanceTo(feet.get())))
                .forEach(s -> seen(s, feet.get(), now));
        if (feet.isPresent()) baseline = false;
        if (settings.get(SPOTS) && feet.isPresent()) {
            var visible = sight.visible();
            for (var s : visible) place(s, feet.get(), now);
            spots.check(island, feet.get(), spot -> visible.stream().anyMatch(s ->
                    s.kind() == spot.kind() && s.position().distanceTo(spot.position()) <= 6), now);
        }
        redraw(now);
        if (dirty && now - lastSave >= 10_000) save();
    }

    private boolean attached(int id) {
        if (mobs.hasRider(id) || mobs.riding(id).isPresent()) return true;
        for (var end : mobs.leashed()) if (end.id() == id) return true;
        return false;
    }

    // A recording can contain the watched body and a loose mob tag without the normal MOB fact.
    private boolean conflictingTag(BodySeen body, CritterKind kind) {
        for (var mob : mobs.nearby()) {
            if (mob.box().isPresent()) continue;
            Vec3 p = mob.position();
            if (p.y() >= body.position().y() && p.y() <= body.box().max().y() + 1.5
                    && Math.abs(p.x() - body.position().x()) <= .5 && Math.abs(p.z() - body.position().z()) <= .5
                    && names.get(mob.name()) != kind) return true;
        }
        return false;
    }

    private void seen(Sighting s, Vec3 feet, long now) {
        var kind = s.kind();
        var p = s.position();
        double d = p.distanceTo(feet);
        triggers.fire(Id.of("foraging.critter_seen"), Map.of("kind", kind.id(), "x", (long) Math.floor(p.x()),
                "y", (long) Math.floor(p.y()), "z", (long) Math.floor(p.z()), "distance", rounded(d)));
        if (kind == CritterKind.LOTUM) return;
        if (!baseline && settings.get(ALERT) && now - alerted.getOrDefault(kind, -10_000L) >= 10_000) {
            alerted.put(kind, now);
            if (!news.again(island + " " + kind.id())) {
                alerts.asked(kind.display() + " · " + Math.round(d) + " m", 3);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
            }
        }
    }

    /** Critters load behind walls and under ground too. A place counts once its critter has been in sight. */
    private void place(Sighting s, Vec3 feet, long now) {
        if (s.kind() == CritterKind.LOTUM || placed.contains(s.id())) return;
        double middle = s.box().map(b -> (b.max().y() - b.min().y()) / 2).orElse(.5);
        if (!blocks.clearTo(feet, s.position().add(0, middle, 0))) return;
        placed.add(s.id());
        spots.learn(island, s.kind(), s.position(), now);
        dirty = true;
    }

    private void save() {
        if (!dirty) return;
        String data = spots.encode();
        if (!data.equals(settings.get(SPOTS_DATA))) settings.set(SPOTS_DATA, data);
        lastSave = clock.millis();
        dirty = false;
    }

    private void caught(Map<String, Object> fields) {
        if (!(fields.get("name") instanceof String name) || !(fields.get("count") instanceof Number amount)
                || amount.longValue() <= 0) return;
        CritterKind.byName(name).ifPresent(kind -> {
            long now = clock.millis();
            String key = "caught_" + kind.id();
            tracker.add(key, amount.longValue());
            tracker.add("all", amount.longValue());
            doing.did(Activity.CRITTERS, Doing.SURE);
            caughtUntil = now + 10_000;
            if (kind == CritterKind.LOTUM) followed = null;
            else feet().ifPresent(p -> spots.caught(island, kind, p, now));
            triggers.fire(Id.of("foraging.critter_caught"), Map.of("kind", kind.id(),
                    "count", amount.longValue(), "session", (long) tracker.session(key)));
            redraw(now);
        });
    }

    private void parseColors(String text) {
        colors.clear();
        for (String pair : text.split(",")) {
            String[] parts = pair.split("=", -1);
            if (parts.length != 2) continue;
            ColorCode.parse(parts[1]).ifPresent(color ->
                    CritterKind.byName(parts[0].replace('_', ' ')).ifPresent(k -> colors.put(k, 0xFF000000 | color)));
        }
    }

    private static double rounded(double d) { return Math.round(d * 10) / 10.0; }

    private void redraw(long now) {
        var marks = new ArrayList<Shape>();
        var spotMarks = new ArrayList<Shape>();
        var rows = new ArrayList<CritterCard.Row>();
        var here = feet();
        var visible = sight.visible();
        Sighting target = target(now, here);
        if (target == null || here.isEmpty()) targetDistance.clear();
        else targetDistance.set(rounded(target.position().distanceTo(here.get())));
        long count = visible.size();
        long learned = spots.count(island);
        long caught = (long) tracker.session("all");
        nearby.set(count);
        known.set(learned);
        session.set(caught);
        total.set((long) tracker.total("all"));
        if (here.isPresent() && count > 0) {
            Vec3 feet = here.get();
            var first = sight.nearest(feet).orElseThrow();
            // The round waits: the critter in sight comes first. The line stays ours for the next place.
            follow(null);
            nearest.set(first.kind().display());
            distance.set(rounded(first.position().distanceTo(feet)));
            next.clear();
            for (var s : visible) mark(s, marks, s == target ? feet : null);
            var look = player.look();
            if (target != null) {
                rows.add(new CritterCard.Row(target.kind().display(),
                        CritterCard.direction(feet, target.position(), look)));
            } else {
                var closest = new ArrayList<Sighting>();
                for (var kind : enabled) sight.nearest(feet, kind).ifPresent(closest::add);
                if (closest.size() > 1) closest.sort(Comparator.comparingDouble(s -> s.position().distanceTo(feet)));
                for (var s : closest) rows.add(new CritterCard.Row(s.kind().display(),
                        CritterCard.direction(feet, s.position(), look)));
            }
        } else {
            nearest.clear();
            distance.clear();
            int limit = settings.get(SPOT_MARKERS).intValue();
            long range = settings.get(SPOT_RANGE);
            // With the line switched off there is nothing to wait with.
            boolean waits = beams() && ground.waits();
            var places = here.isPresent() && settings.get(SPOTS) && limit > 0 && doing.begun(Activity.CRITTERS)
                    ? lead.order(here.get(), spots.next(island, here.get(), enabled, Integer.MAX_VALUE,
                            range + CritterLead.BEYOND, settings.get(RECHECK_SECONDS) * 1000, now), range, limit, now, waits)
                    : List.<Spot>of();
            if (places.isEmpty()) {
                next.clear();
                follow(null);
                ground.rest();
                if (here.isPresent() && !waits) lead.rest();
            } else {
                Vec3 feet = here.orElseThrow();
                Spot first = places.getFirst();
                follow(first);
                next.set(rounded(first.position().distanceTo(feet)));
                rows.add(new CritterCard.Row("Next spot", first.kind().display() + " · "
                        + CritterCard.direction(feet, first.position(), player.look())));
                for (var place : places) mark(place, spotMarks);
            }
        }
        shapes.set(marks);
        spotShapes.set(spotMarks);
        if (rows.isEmpty() && now >= caughtUntil && values.get(Invisibugs.DISTANCE).isEmpty()) card.clear();
        else card.set(new CritterCard(count, List.copyOf(rows), hint(caught, learned)));
    }

    /** Whoever says that they hunt critters gets the way as well. */
    private boolean beams() {
        return settings.get(SPOT_BEAM) || doing.picked().filter(Activity.CRITTERS::equals).isPresent();
    }

    /** The place marked first counts as checked, so the next one takes over. */
    private void skip() {
        if (led == null || beams() && ground.waits()) return;
        long now = clock.millis();
        spots.checked(led, now);
        redraw(now);
    }

    /** Also while the player stands still: ways load in the background. */
    private void follow() {
        var feet = led == null ? Optional.<Vec3>empty() : feet();
        var ended = feet.flatMap(here -> lead.ended(here, settings.get(RANGE)));
        if (ended.isEmpty()) {
            follow(led);
            return;
        }
        // No critter is in sight, or none of this would be shown.
        long now = clock.millis();
        spots.checked(ended.get(), now);
        redraw(now);
    }

    /** The way is followed without a line too: it tells when the player goes somewhere else. */
    private void follow(Spot first) {
        led = first;
        var next = first == null ? WalkedPaths.Route.NONE : feet().map(lead::follow).orElse(WalkedPaths.Route.NONE);
        if (!beams()) {
            next = WalkedPaths.Route.NONE;
            ground.rest();
        } else if (first != null) ground.lead(!next.isEmpty());
        if (next == way) return;
        way = next;
        path.set(next.isEmpty() ? List.of()
                : ParkQuests.line(next, colors.getOrDefault(first.kind(), first.kind().argb())));
    }

    private String hint(long caught, long learned) {
        if (caught == 0) return learned == 0 ? "" : learned + " " + Plural.of(learned, "spot") + " learned";
        StringBuilder hint = new StringBuilder("Caught " + caught);
        for (var kind : CritterKind.values()) {
            long number = (long) tracker.session("caught_" + kind.id());
            if (number > 0) hint.append(" · ").append(number).append(" ").append(kind.display());
        }
        return hint.toString();
    }

    private void mark(Sighting s, List<Shape> marks, Vec3 followFrom) {
        int color = colors.getOrDefault(s.kind(), s.kind().argb());
        Box box = s.box().orElseGet(() -> Box.around(s.position(), .6, .6));
        if (followFrom != null) {
            marks.add(new Shape.Line(followFrom.add(0, 1.5, 0), box.center(), color, false));
            marks.add(new Shape.Outline(box, (color & 0xFFFFFF) | 0x50000000, true, false));
        } else marks.add(new Shape.Outline(box, color, false, false));
        // The game already writes the name over one with a tag: only how far, and above that name.
        Vec3 top = new Vec3(box.center().x(), box.max().y() + (s.named() ? 1 : .5), box.center().z());
        marks.add(new Shape.Label(top, s.named() ? "" : s.kind().display(), color, false, true));
    }

    private void mark(Spot s, List<Shape> marks) {
        int color = colors.getOrDefault(s.kind(), s.kind().argb());
        Box box = Box.block(s.x(), s.y(), s.z());
        marks.add(new Shape.Outline(box, (color & 0xFFFFFF) | 0x80000000, false, true));
        if (beams()) marks.add(new Shape.Beam(box.center(), color));
        marks.add(new Shape.Label(box.center().add(0, 1, 0), s.kind().display() + " spot", color, true, true));
    }
}
