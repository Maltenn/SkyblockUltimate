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
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RegisterFeature(id = "fishing.totem")
public final class TotemOfCorruption implements Feature {
    public static final Setting<Boolean> HUD = Setting.toggle("fishing.totem.hud", true);
    public static final Setting<Boolean> OWN_ONLY = Setting.toggle("fishing.totem.own_only", true);
    /** The item: "Place a totem down for 5m, buffing only yourself within 30 blocks." Live recording 2026-12-14. */
    public static final Setting<Long> RANGE = Setting.wholeNumber("fishing.totem.range", 30, 4, 32);
    public static final Setting<Boolean> RING = Setting.toggle("fishing.totem.ring", true);
    public static final Setting<Boolean> HIDE_PARTICLES = Setting.toggle("fishing.totem.hide_particles", false).onlyIf(RING);
    public static final Setting<Boolean> LABEL = Setting.toggle("fishing.totem.label", true);
    public static final Setting<String> RING_COLOR = Setting.color("fishing.totem.ring_color", "A0BB9AF7").onlyIf(RING);
    public static final Setting<Long> WARN_SECONDS = Setting.wholeNumber("fishing.totem.warn_seconds", 10, 0, 60).main();
    public static final Setting<Boolean> WARN_SOUND = Setting.toggle("fishing.totem.warn_sound", true);
    public static final Setting<Boolean> RANGE_WARNING = Setting.toggle("fishing.totem.range_warning", true);

    public static final ValueKey<Long> SECONDS = ValueKey.of("fishing.totem_seconds", Long.class);
    public static final ValueKey<String> OWNER = ValueKey.of("fishing.totem_owner", String.class);
    public static final ValueKey<Boolean> OWN = ValueKey.of("fishing.totem_own", Boolean.class);
    public static final ValueKey<Boolean> IN_RANGE = ValueKey.of("fishing.totem_in_range", Boolean.class);
    public static final ValueKey<Long> DISTANCE = ValueKey.of("fishing.totem_distance", Long.class);
    public static final ValueKey<Long> CATCHES = ValueKey.of("fishing.totem_catches", Long.class);
    public static final ValueKey<Long> COUNT = ValueKey.of("fishing.totem_count", Long.class);
    static final ValueKey<Card> CARD = ValueKey.of("fishing.totem_card", Card.class);

    /** Closer than this a missing name tag means that the totem is gone. */
    private static final int TAG_RANGE = 24;
    /** How far outside the ring it is still drawn, so that one finds the way back. */
    private static final int BEYOND = 8;
    private final Map<Integer, PlacementState> tracked = new LinkedHashMap<>();
    private Mobs mobs;
    private Subscription demand;
    private Settings settings;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private WorldShapes.Handle shapes;
    private Drawing drawing;
    private MarkParticles cleanup;
    private Vec3 player;
    private Long session;
    private long longest;
    private ValuePublisher<Long> seconds, distance, catches, count;
    private ValuePublisher<String> owner;
    private ValuePublisher<Boolean> own, inRange;
    private ValuePublisher<Card> card;

    @Override
    public void activate(FeatureContext context) {
        mobs = context.service(Mobs.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        cleanup = new MarkParticles(context);
        Values values = context.service(Values.class);
        seconds = context.own(values.publish(SECONDS));
        distance = context.own(values.publish(DISTANCE));
        catches = context.own(values.publish(CATCHES));
        count = context.own(values.publish(COUNT));
        owner = context.own(values.publish(OWNER));
        own = context.own(values.publish(OWN));
        inRange = context.own(values.publish(IN_RANGE));
        card = context.own(values.publish(CARD));
        session = values.get(FishingTracker.CAUGHT_SESSION).orElse(null);
        context.own(values.observe(FishingTracker.CAUGHT_SESSION, value -> caught(value.orElse(null))));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        for (Setting<?> setting : List.of(HUD, OWN_ONLY, RANGE, RING, LABEL, RING_COLOR,
                WARN_SECONDS, WARN_SOUND, RANGE_WARNING, HIDE_PARTICLES)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> tick()));
        }
        context.own(context.service(Hud.class).add(widget()));
        context.on(MobsUpdated.class, this::read);
        context.own((Subscription) this::release);
        // Bound idle scanning to a short window. Entity capture samples every four ticks.
        context.scheduler().every(10, this::poll);
        context.scheduler().every(20, this::tick);
    }

    private void poll() {
        if (demand == null) demand = mobs.need();
        else if (tracked.isEmpty()) release();
    }

    private void release() {
        var old = demand;
        demand = null;
        if (old != null) old.close();
    }

    private void reset() {
        tracked.clear();
        longest = 0;
        player = null;
        clear();
        release();
    }

    private void read(MobsUpdated event) {
        player = mobs.player().orElse(null);
        if (player == null) {
            reset();
            return;
        }
        var found = TotemScan.DEFAULT.read(mobs.nameTags(), player);
        if (found.isEmpty() && tracked.isEmpty()) return;
        if (demand == null) demand = mobs.need();
        Instant now = clock.instant();
        for (var state : tracked.values()) state.visible = false;
        for (var seen : found) longest = Math.max(longest, seen.seconds().orElse(0));
        for (var seen : found) {
            var state = tracked.computeIfAbsent(seen.id(), ignored -> new PlacementState());
            state.visible = true;
            state.misses = 0;
            var timer = state.timer;
            boolean firstTime = !timer.timed() && seen.seconds().isPresent();
            timer.observe(seen, now, event.self());
            if (firstTime) triggers.fire(Id.of("fishing.totem_placed"),
                    Map.of("own", timer.own(), "owner", timer.owner(), "seconds", timer.seconds(now)));
        }
        for (var state : tracked.values()) {
            var timer = state.timer;
            if (state.visible) continue;
            if (timer.inRange(player, TAG_RANGE)) {
                if (++state.misses >= 2 || timer.timed() && timer.seconds(now) <= 3) state.expire();
            } else {
                state.misses = 0;
                if (!timer.timed()) state.expire();
            }
        }
        refresh(now);
    }

    private int radius() {
        return settings.get(RANGE).intValue();
    }

    private void caught(Long total) {
        Long previous = session;
        session = total;
        if (tracked.isEmpty()) return;
        Instant now = clock.instant();
        if (total != null && previous != null && total > previous) {
            for (var state : tracked.values()) {
                var timer = state.timer;
                if (!state.ended && timer.own() && !timer.expired(now) && timer.inRange(player, radius())) {
                    state.caught += total - previous;
                }
            }
        }
        refresh(now);
    }

    private final class PlacementState {
        final TotemClock timer = new TotemClock(longest);
        boolean visible, ended, warned, left;
        int misses;
        long caught;
        Instant outside, nextWarning;

        void expire() {
            if (ended) return;
            ended = true;
            triggers.fire(Id.of("fishing.totem_expired"),
                    Map.of("own", timer.own(), "owner", timer.owner(), "catches", caught));
        }

        void warn(Instant now, double blocks) {
            if (!timer.own()) return;
            long leftSeconds = timer.seconds(now);
            if (!warned && leftSeconds > 0 && leftSeconds <= settings.get(WARN_SECONDS)) {
                warned = true;
                alerts.notice("minecraft:totem_of_undying", "Totem ends in " + leftSeconds + "s", 2);
                if (settings.get(WARN_SOUND)) alerts.sound(Alerts.Sound.WARNING);
                triggers.fire(Id.of("fishing.totem_expiring"), Map.of("seconds", leftSeconds, "own", true));
            }
            if (blocks <= radius()) {
                outside = null;
                left = false;
            } else if (outside == null) {
                outside = now;
            } else if (!left && !now.isBefore(outside.plusSeconds(2))
                    && (nextWarning == null || !now.isBefore(nextWarning))) {
                left = true;
                nextWarning = now.plusSeconds(30);
                if (settings.get(RANGE_WARNING)) alerts.urgent("Outside your totem", 2);
                triggers.fire(Id.of("fishing.totem_left_range"), Map.of("distance", Math.round(blocks)));
            }
        }
    }

    private void tick() {
        if (!tracked.isEmpty()) refresh(clock.instant());
    }

    private void refresh(Instant now) {
        PlacementState chosen = null;
        double nearest = Double.POSITIVE_INFINITY;
        long live = 0;
        var iterator = tracked.values().iterator();
        while (iterator.hasNext()) {
            var state = iterator.next();
            var timer = state.timer;
            double blocks = timer.seen().position().distanceTo(player);
            if (timer.expired(now)) state.expire();
            if (state.ended) {
                if (!state.visible && (blocks <= TAG_RANGE || timer.forget(now) || !timer.timed())) iterator.remove();
                continue;
            }
            live++;
            state.warn(now, blocks);
            if (!timer.own() && settings.get(OWN_ONLY)) continue;
            // With one common radius the nearest in each ownership group is also first in range.
            if (chosen == null || timer.own() && !chosen.timer.own()
                    || timer.own() == chosen.timer.own() && blocks < nearest) {
                chosen = state;
                nearest = blocks;
            }
        }
        if (chosen == null) clear();
        else show(chosen, now, nearest, live);
    }

    private void clear() {
        seconds.clear();
        owner.clear();
        own.clear();
        inRange.clear();
        distance.clear();
        catches.clear();
        count.clear();
        card.clear();
        draw(null);
    }

    private void show(PlacementState state, Instant now, double blocks, long live) {
        var timer = state.timer;
        var seen = timer.seen();
        long left = timer.seconds(now);
        boolean inside = blocks <= radius();
        long rounded = Math.round(blocks);
        Long caught = timer.own() && session != null ? state.caught : null;
        if (timer.timed()) seconds.set(left);
        else seconds.clear();
        if (caught != null) catches.set(caught);
        else catches.clear();
        owner.set(timer.owner());
        own.set(timer.own());
        distance.set(rounded);
        inRange.set(inside);
        count.set(live);

        String time = timer.timed() ? SkyblockCalendar.countdown(Duration.ofSeconds(left)) : "";
        String who = timer.own() ? "" : timer.owner();
        Tone tone = !timer.own() ? Tone.NEUTRAL : !inside ? Tone.WARNING
                : timer.timed() && left <= settings.get(WARN_SECONDS) ? Tone.WARNING : Tone.NEUTRAL;
        if (settings.get(HUD)) {
            card.set(new Card(time, timer.fraction(now), tone, who, inside, rounded, caught, live - 1));
        } else card.clear();

        boolean ring = settings.get(RING), label = settings.get(LABEL);
        if (state.visible && blocks <= radius() + BEYOND && (ring || label)) {
            String text = !label ? "" : time.isEmpty() ? who.isEmpty() ? "Totem" : who
                    : who.isEmpty() ? time : who + " · " + time;
            draw(new Drawing(seen.id(), seen.position(), seen.bottom(), seen.top(),
                    ring ? radius() : 0, text, settings.get(RING_COLOR)));
        } else draw(null);
    }

    private void draw(Drawing next) {
        if (next != null && next.radius > 0 && settings.get(HIDE_PARTICLES) && (next.argb() >>> 24) != 0)
            cleanup.totem(next.center);
        cleanup.publish();
        if (Objects.equals(drawing, next)) return;
        drawing = next;
        shapes.set(next == null ? List.of() : next.build());
    }

    private record Drawing(int id, Vec3 center, double bottom, double top, int radius, String text, String color) {
        private int argb() {
            return ColorCode.of(color, RING_COLOR);
        }

        List<Shape> build() {
            List<Shape> result = new ArrayList<>(49);
            int tint = argb();
            if (radius > 0) {
                Vec3 feet = new Vec3(center.x(), bottom - 1.5, center.z());
                Vec3 start = feet.add(radius, 0, 0);
                Vec3 from = start;
                for (int i = 1; i <= 48; i++) {
                    double angle = i * Math.TAU / 48;
                    Vec3 to = i == 48 ? start : feet.add(radius * Math.cos(angle), 0, radius * Math.sin(angle));
                    result.add(new Shape.Line(from, to, tint, false));
                    from = to;
                }
            }
            if (!text.isEmpty()) {
                result.add(new Shape.Label(new Vec3(center.x(), top + .5, center.z()), text, tint, false, false));
            }
            return result;
        }
    }

    private static HudWidget widget() {
        return HudWidget.builder("fishing.totem").name("hud.fishing.totem")
                .placement(new Placement(new Placement.Target.Widget(Id.of("fishing.species")),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, 0, 4, 1f)).takesTurns("fishing.tracker", 10)
                // The label above the totem has the time: the card is for one that runs out or is out of reach.
                .show(Show.WHEN_ACTIVE).happening(v -> v.get(CARD).filter(c -> c.tone() == Tone.WARNING).isPresent())
                .content(v -> v.get(CARD).map(Card::render).orElse(Element.EMPTY))
                .preview(CARD, new Card("1m 42s", .68f, Tone.NEUTRAL, "", true, 8, 4L, 2)).build();
    }

    record Card(String time, float fraction, Tone tone, String owner, boolean inside, long distance,
                Long caught, long others) {
        Element render() {
            List<Element> rows = new ArrayList<>();
            if (fraction >= 0) rows.add(Ui.meter(fraction, tone));
            if (!owner.isEmpty()) rows.add(Ui.row("Owner", owner, Tone.NEUTRAL));
            rows.add(Ui.row(inside ? "In range" : "Out of range", distance + " m away", tone));
            if (caught != null) rows.add(Ui.row("Caught here", caught.toString()));
            if (others > 0) rows.add(Ui.row("Other totems", others + " nearby"));
            return Ui.card(time.isEmpty() ? Ui.header("Totem") : Ui.header("Totem", Ui.value(time + " left", tone)), rows);
        }
    }
}
