package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "combat.kuudra_spots", islands = {"kuudras_hollow", "kuudra"})
public final class KuudraSpots implements Feature {
    private static final String PREFIX = "combat.kuudra_spots.";
    public static final Setting<Boolean> MARKERS = Setting.toggle(PREFIX + "markers", true);
    public static final Setting<Boolean> AIM = Setting.toggle(PREFIX + "aim", true);
    public static final Setting<String> ARC = Setting.choice(PREFIX + "arc", "high", "high", "low", "both").more();
    public static final Setting<String> TARGET = Setting.choice(PREFIX + "target", "place", "place", "look", "nearest").more();
    public static final Setting<Long> MIN_DISTANCE = Setting.wholeNumber(PREFIX + "min_distance", 8, 0, 40);
    public static final Setting<Boolean> SUPPLIES_ONLY = Setting.toggle(PREFIX + "supplies_only", true).more();
    public static final Setting<Boolean> SAFE_SPOTS = Setting.toggle(PREFIX + "safe_spots", true);
    public static final Setting<Boolean> STAND_SPOTS = Setting.toggle(PREFIX + "stand_spots", true).more();
    public static final Setting<String> OWN_SPOTS = Setting.text(PREFIX + "own_spots", "");
    public static final Setting<Boolean> ADD_HERE = Setting.toggle(PREFIX + "add_here", false);
    public static final Setting<Boolean> CLEAR_OWN = Setting.toggle(PREFIX + "clear_own", false);
    public static final Setting<Double> PITCH_OFFSET = Setting.number(PREFIX + "pitch_offset", 0, -5, 5);
    public static final Setting<Double> TOLERANCE_DEGREES = Setting.number(PREFIX + "tolerance_degrees", 1, 0.2, 5);
    public static final Setting<Double> TOLERANCE = Setting.number(PREFIX + "tolerance", 2, 0.5, 6);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> ALIGNED_SOUND = Setting.toggle(PREFIX + "aligned_sound", false).more();
    public static final Setting<Boolean> LANDING_LINE = Setting.toggle(PREFIX + "landing_line", true);
    public static final Setting<String> COLOR_TARGET = Setting.color(PREFIX + "color_target", "FF60DBFF");
    public static final Setting<String> COLOR_AIM = Setting.color(PREFIX + "color_aim", "E0FFCB62").onlyIf(AIM);
    public static final Setting<String> COLOR_SAFE = Setting.color(PREFIX + "color_safe", "FF71EFAC");

    public static final ValueKey<Double> DISTANCE = ValueKey.of("combat.kuudra_pearl_distance", Double.class);
    public static final ValueKey<Double> PITCH = ValueKey.of("combat.kuudra_pearl_pitch", Double.class);
    public static final ValueKey<Long> FLIGHT = ValueKey.of("combat.kuudra_pearl_flight_tenths", Long.class);
    public static final ValueKey<Boolean> ALIGNED = ValueKey.of("combat.kuudra_pearl_aligned", Boolean.class);
    public static final ValueKey<Long> LANDING = ValueKey.of("combat.kuudra_pearl_landing_tenths", Long.class);
    public static final ValueKey<Long> KNOWN = ValueKey.of("combat.kuudra_spots_known", Long.class);
    static final ValueKey<PearlCard> CARD = ValueKey.of("combat.kuudra_pearl_card", PearlCard.class);

    private FeatureContext context;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private Mobs mobs;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private WorldShapes.Handle shapes;
    private Subscription ticking;
    private ValuePublisher<Double> distance, pitch;
    private ValuePublisher<Long> flight, landing, known;
    private ValuePublisher<Boolean> aligned;
    private ValuePublisher<PearlCard> card;
    private final SafeSpots bundled = SafeSpots.BUNDLED;
    private List<SafeSpots.Spot> safe = List.of();
    private List<SafeSpots.Spot> stands = List.of();
    private List<SafeSpots.Spot> allStands = List.of();
    private SpotBook book;
    private String tier, saved;
    private boolean hauling;
    /** The run has begun and nothing has fallen yet, so there is nothing to throw towards. */
    private boolean waiting;
    private Vec3 origin, target;
    private PearlArc.Throw primary, secondary;
    private Flight pending;
    private Drawing drawn;

    private record Flight(long end, double distance, double miss, boolean shortOf) {}
    private record Drawing(Vec3 target, Vec3 eye, List<SafeSpots.Spot> nearby) {}

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        mobs = context.service(Mobs.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        context.own(mobs.need());
        context.own((Subscription) this::stop);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.meaning(0x71EFAC, Tone.SUCCESS);
        distance = context.own(values.publish(DISTANCE));
        pitch = context.own(values.publish(PITCH));
        flight = context.own(values.publish(FLIGHT));
        aligned = context.own(values.publish(ALIGNED));
        landing = context.own(values.publish(LANDING));
        known = context.own(values.publish(KNOWN));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.kuudra_spots").takesTurns("combat.kuudra_overview", 20)
                .name("Kuudra pearl throws").placement(Placement.below(Id.of("combat.kuudra_build"), 4))
                .show(Show.WHEN_ACTIVE).activity(CARD).happening(v -> v.get(CARD).isPresent())
                .content(PearlCard::content).preview(CARD, PearlCard.preview()).build()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), KuudraPatterns.ELLE, m -> {
            String text = m.group("text");
            if (KuudraPrePatterns.START.compiled().matcher(text).matches()) waiting = true;
            else if (KuudraPrePatterns.FELL.compiled().matcher(text).matches()) waiting = false;
            if (KuudraPatterns.SUPPLIES.compiled().matcher(text).matches()) {
                hauling = true;
                waiting = false;
            }
            for (var end : List.of(KuudraPatterns.COLLECTED, KuudraPatterns.READY,
                    KuudraPatterns.LAIR, KuudraPatterns.CLEARED, KuudraPatterns.END)) {
                if (end.compiled().matcher(text).matches()) hauling = false;
            }
            refresh();
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.RECOVERED, m -> {
            waiting = false;
            if (m.number("count") == m.number("total")) {
                hauling = false;
                refresh();
            }
        }));
        context.on(MobsUpdated.class, e -> scan());
        context.on(ItemUsed.class, this::used);
        context.own(values.observe(SkyblockValues.SERVER, v -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, v -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, v -> reset()));
        context.own(values.observe(SkyblockValues.AREA, v -> {
            if (!tier().isEmpty() && !tier().equals(tier)) load();
        }));
        context.own(values.observe(SkyblockValues.HELD_ITEM, v -> refresh()));
        for (var key : List.of(MARKERS, AIM, ARC, TARGET, MIN_DISTANCE, SUPPLIES_ONLY, SAFE_SPOTS, STAND_SPOTS, OWN_SPOTS,
                PITCH_OFFSET, TOLERANCE_DEGREES, TOLERANCE, HUD, ALIGNED_SOUND, LANDING_LINE,
                COLOR_TARGET, COLOR_AIM, COLOR_SAFE)) {
            context.own(settings.onChange(key, v -> {
                if (key == ARC) origin = null;
                configure();
            }));
        }
        for (var action : List.of(ADD_HERE, CLEAR_OWN)) {
            context.own(settings.onChange(action, v -> {
                if (!settings.get(action) || !here()) return;
                settings.set(action, false);
                if (action == CLEAR_OWN) settings.set(OWN_SPOTS, "");
                else context.service(PlayerPosition.class).feet().ifPresent(feet -> {
                    String text = settings.get(OWN_SPOTS);
                    settings.set(OWN_SPOTS, SafeSpots.add(text, feet, "Spot " + (SafeSpots.own(text).size() + 1)));
                });
            }));
        }
        reset();
    }

    private boolean here() {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).filter("kuudras_hollow"::equals).isPresent();
    }

    private String tier() {
        var match = KuudraPatterns.TIER.compiled().matcher(values.get(SkyblockValues.AREA).orElse(""));
        return match.matches() ? match.group("tier") : "";
    }

    private void reset() {
        hauling = true;
        waiting = false;
        load();
    }

    private void load() {
        pending = null;
        origin = null;
        tier = tier();
        saved = tracker.label("drops" + tier).orElse("");
        book = SpotBook.decode(saved);
        book.newRun();
        if (here()) save();
        configure();
    }

    private void configure() {
        drawn = null;
        safe = SafeSpots.merge(SafeSpots.own(settings.get(OWN_SPOTS)), bundled.spots(), tier,
                settings.get(SAFE_SPOTS), settings.get(STAND_SPOTS));
        allStands = SafeSpots.stands(bundled.spots(), tier);
        stands = settings.get(STAND_SPOTS) ? allStands : List.of();
        refresh();
    }

    private void save() {
        if (!book.takeChanged()) return;
        String text = book.encode();
        if (text.equals(saved)) return;
        saved = text;
        if (text.isEmpty()) tracker.removeLabel("drops" + tier);
        else tracker.setLabel("drops" + tier, text);
    }

    private void scan() {
        if (!here()) return;
        if (hauling) {
            int before = book.size();
            book.learn(mobs.nameTags());
            mobs.player().ifPresent(book::visit);
            save();
            for (int n = before + 1; n <= book.size(); n++) {
                triggers.fire(Id.of("combat.kuudra_spot_learned"), Map.of("known", (long) n));
            }
        }
        refresh();
    }

    private void stop() {
        if (ticking != null) ticking.close();
        ticking = null;
    }

    private static boolean pearl(SkyblockItem item) {
        return item.id().endsWith("ENDER_PEARL");
    }

    private static Vec3 top(Vec3 block) { return block.add(.5, 1, .5); }
    private static double wrap(double angle) { return (angle + 540) % 360 - 180; }
    private static double tenth(double n) { return Math.round(n * 10) / 10.0; }

    private String pile() {
        var spot = CrateSpot.atDrop(target);
        return spot == null ? "" : spot.label;
    }

    /** The open pile this standing place is for, or null. Square takes the pile Crate priority names. */
    private Vec3 ownPile(Vec3 feet, List<Vec3> open) {
        for (var stand : allStands) {
            var crate = stand.crate();
            if (crate == null || feet.distanceTo(top(stand.block())) > 4) continue;
            var pickup = values.get(KuudraPriority.PICKUP).orElse("");
            if (crate == CrateSpot.SQUARE || pickup.equals(crate.id)) {
                crate = values.get(KuudraPriority.DROP).map(CrateSpot::parse).orElse(crate);
            }
            for (var point : open) if (CrateSpot.atDrop(point) == crate) return point;
            return null;
        }
        return null;
    }

    private Vec3 choose(Vec3 feet, Look look) {
        var candidates = book.targets();
        if (settings.get(TARGET).equals("place")) {
            var own = ownPile(feet, candidates);
            if (own != null) return own;
        }
        boolean facing = look != null && !settings.get(TARGET).equals("nearest");
        long min = settings.get(MIN_DISTANCE);
        Vec3 best = null;
        double least = 0;
        for (var point : candidates) {
            var top = top(point);
            double range = feet.distanceTo(top);
            if (range < min) continue;
            double measure = facing ? Math.abs(wrap(PearlArc.bearing(feet, top) - look.yaw())) : range;
            if (best == null || measure < least) {
                best = point;
                least = measure;
            }
        }
        return best;
    }

    private void solve(Vec3 eye, Vec3 block) {
        if (origin != null && block.equals(target) && origin.distanceTo(eye) <= .05) return;
        target = block;
        origin = eye;
        String mode = settings.get(ARC);
        primary = PearlArc.solve(eye, top(block), mode.equals("low") ? PearlArc.Arc.LOW : PearlArc.Arc.HIGH)
                .orElse(null);
        secondary = mode.equals("both") ? PearlArc.solve(eye, top(block), PearlArc.Arc.LOW).orElse(null) : null;
        drawn = null;
    }

    private double corrected(PearlArc.Throw aim) {
        return Math.clamp(aim.pitch() + settings.get(PITCH_OFFSET), -90, 90);
    }

    private void refresh() {
        if (book == null) return;
        boolean active = here();
        boolean allowed = active && (hauling || !settings.get(SUPPLIES_ONLY));
        boolean held = allowed && values.get(SkyblockValues.HELD_ITEM).filter(KuudraSpots::pearl).isPresent();
        boolean showSafe = allowed && !safe.isEmpty();
        var position = context.service(PlayerPosition.class);
        Vec3 feet = held || showSafe ? position.feet().orElse(null) : null;
        Look look = held ? position.look().orElse(null) : null;
        Vec3 chosen = held && !waiting && feet != null ? choose(feet, look) : null;
        if (chosen != null) {
            if (ticking == null) ticking = context.scheduler().every(2, this::refresh);
            solve(feet.add(0, 1.62, 0), chosen);
        } else {
            stop();
            origin = target = null;
            primary = secondary = null;
        }
        update(known, active ? (long) book.size() : null);
        Double range = chosen == null ? null : tenth(feet.distanceTo(top(chosen)));
        Double needed = primary == null ? null : corrected(primary);
        Long duration = primary == null ? null : Math.round(primary.ticks() / 2);
        double turn = look == null || primary == null ? 0 : wrap(primary.yaw() - look.yaw());
        double error = look == null || needed == null ? 0 : look.pitch() - needed;
        boolean ready = look != null && primary != null
                && Math.max(Math.abs(turn), Math.abs(error)) <= settings.get(TOLERANCE_DEGREES);
        if (ready && !values.get(ALIGNED).orElse(false) && settings.get(ALIGNED_SOUND)) alerts.sound(Alerts.Sound.PING);
        update(distance, range);
        update(pitch, needed);
        update(flight, duration);
        update(aligned, chosen == null ? null : ready);

        long now = clock.millis();
        if (!allowed || pending != null && now >= pending.end + 1000) pending = null;
        long left = pending == null ? 0 : Math.max(0, (pending.end - now + 99) / 100);
        update(landing, left > 0 ? left : null);
        PearlCard display = null;
        if (settings.get(HUD)) {
            if (pending != null) display = PearlCard.landing(pending.distance, left, missText());
            else if (range != null) display = PearlCard.guide(range, needed, duration, look, error, turn, ready,
                    primary == null ? 0 : primary.yaw());
        }
        update(card, display);
        draw(feet, showSafe, held);
    }

    private static <T> void update(ValuePublisher<T> publisher, T value) {
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    private String missText() {
        return pending.miss <= settings.get(TOLERANCE) ? "on target"
                : tenth(pending.miss) + " m " + (pending.shortOf ? "short" : "long");
    }

    private void used(ItemUsed event) {
        if (target == null || !pearl(event.item()) || !here()) return;
        var goal = top(target);
        pending = null;
        PearlArc.land(event.eye(), event.look(), goal.y()).ifPresent(hit -> {
            double dx = hit.point().x() - goal.x(), dz = hit.point().z() - goal.z();
            double miss = Math.hypot(dx, dz);
            double range = tenth(event.eye().add(0, -1.62, 0).distanceTo(goal));
            pending = new Flight(event.atMillis() + Math.round(hit.ticks() * 50), range, miss,
                    dx * event.look().x() + dz * event.look().z() < 0);
            boolean ok = miss <= settings.get(TOLERANCE);
            if (!ok && settings.get(LANDING_LINE)) alerts.urgent("Pearl " + missText(), 2);
            triggers.fire(Id.of("combat.kuudra_pearl_thrown"), Map.of("distance", range,
                    "flight_seconds", hit.ticks() / 20, "miss", miss, "on_target", ok));
        });
        refresh();
    }

    private int color(Setting<String> key) {
        return ColorCode.of(settings.get(key), key);
    }

    private void draw(Vec3 feet, boolean showSafe, boolean held) {
        List<SafeSpots.Spot> nearby = List.of();
        if (showSafe && feet != null) {
            SafeSpots.Spot stand = null;
            for (var spot : safe) {
                if (spot.stand() || feet.distanceTo(spot.block()) > 60) continue;
                if (nearby.isEmpty()) nearby = new ArrayList<>();
                nearby.add(spot);
            }
            if (held) for (var spot : stands) {
                double range = feet.distanceTo(spot.block());
                if (range <= 60 && (stand == null || range < feet.distanceTo(stand.block()))) stand = spot;
            }
            // One place to throw from is enough: the nearest. A mark already there does for it.
            if (stand != null && !SafeSpots.marked(stand, nearby)) {
                if (nearby.isEmpty()) nearby = new ArrayList<>();
                nearby.add(stand);
            }
        }
        var state = new Drawing(target, origin, nearby);
        if (state.equals(drawn)) return;
        drawn = state;
        var list = new ArrayList<Shape>();
        if (target != null && settings.get(MARKERS)) {
            marker(list, target, primary == null ? "Out of reach" : pile(), color(COLOR_TARGET), true);
        }
        if (primary != null && settings.get(AIM)) {
            int argb = color(COLOR_AIM);
            aim(list, primary, argb);
            if (secondary != null) aim(list, secondary, ((argb >>> 25) << 24) | (argb & 0xffffff));
        }
        for (var spot : nearby) {
            if (list.size() > 14) break;
            marker(list, spot.block(), spot.text(), color(spot.stand() ? COLOR_TARGET : COLOR_SAFE), false);
        }
        shapes.set(List.copyOf(list));
    }

    private static void marker(List<Shape> list, Vec3 point, String label, int color, boolean destination) {
        var box = Box.block((int) point.x(), (int) point.y(), (int) point.z());
        list.add(new Shape.Outline(destination ? box.grow(.05) : box, color, false, true));
        list.add(new Shape.Label(top(point).add(0, .35, 0), label, color, true, destination));
    }

    private void aim(List<Shape> list, PearlArc.Throw solution, int color) {
        var d = PearlArc.direction(solution.yaw(), corrected(solution));
        var center = origin.add(8 * d.x(), 8 * d.y(), 8 * d.z());
        list.add(new Shape.Outline(Box.around(center.add(0, -.075, 0), .15, .15), color, true, true));
    }
}
