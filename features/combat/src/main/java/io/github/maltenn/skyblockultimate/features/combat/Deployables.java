package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextChanged;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.DeployablePatterns;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.combat.DeployableScan.Seen;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

@RegisterFeature(id = "combat.deployables")
public final class Deployables implements Feature {
    public static final Setting<Long> WARN_SECONDS = Setting.wholeNumber("combat.deployables.warn_seconds", 10, 0, 60);
    public static final Setting<Boolean> WARN_TITLE = Setting.toggle("combat.deployables.warn_title", false);
    public static final Setting<Boolean> WARN_SOUND = Setting.toggle("combat.deployables.warn_sound", false);
    public static final Setting<Boolean> WARN_OTHERS = Setting.toggle("combat.deployables.warn_others", false).more();
    public static final Setting<Boolean> RANGE_WARNING = Setting.toggle("combat.deployables.range_warning", true);
    public static final Setting<Boolean> REMIND = Setting.toggle("combat.deployables.remind", true);
    public static final Setting<Long> REMIND_DELAY_SECONDS = Setting.wholeNumber("combat.deployables.remind_delay_seconds", 5, 0, 30).more()
            .onlyIf(REMIND);
    public static final Setting<Boolean> SHOW_COVERED = Setting.toggle("combat.deployables.show_covered", true).more();
    public static final Setting<Boolean> SHOW_RANGE = Setting.toggle("combat.deployables.show_range", false);
    public static final Setting<Boolean> HIDE_FLAMES = Setting.toggle("combat.deployables.hide_flames", false);

    public static final ValueKey<String> ACTIVE = ValueKey.of("deployable.active", String.class);
    public static final ValueKey<String> ORB = ValueKey.of("deployable.orb", String.class);
    public static final ValueKey<Long> ORB_SECONDS = ValueKey.of("deployable.orb_seconds", Long.class);
    public static final ValueKey<String> FLARE = ValueKey.of("deployable.flare", String.class);
    public static final ValueKey<Long> FLARE_SECONDS = ValueKey.of("deployable.flare_seconds", Long.class);
    public static final ValueKey<Long> UMBERELLA_SECONDS = ValueKey.of("deployable.umberella_seconds", Long.class);
    public static final ValueKey<String> LANTERN = ValueKey.of("deployable.lantern", String.class);
    public static final ValueKey<Long> LANTERN_SECONDS = ValueKey.of("deployable.lantern_seconds", Long.class);
    public static final ValueKey<Long> SOONEST_SECONDS = ValueKey.of("deployable.soonest_seconds", Long.class);
    public static final ValueKey<String> OUT_OF_RANGE = ValueKey.of("deployable.out_of_range", String.class);

    static final Id TRACKER = Id.of("deployables");
    private static final Id TROPHY = Id.of("fishing.trophy_total");
    private static final ValueKey<Card> CARD = ValueKey.of("deployable.card", Card.class);
    private static final List<String> CATEGORIES = List.of("orb", "flare", "umberella", "lantern", "black_hole");
    private static final Duration WHOLE_EDGE = Duration.ofSeconds(5);
    /** A stand without a time by then has none to wait for. */
    private static final Duration UNTIMED = Duration.ofSeconds(3);

    private final Map<Integer, Instance> instances = new LinkedHashMap<>();
    private final Map<String, Instant> pending = new LinkedHashMap<>();
    private final Map<String, Instant> reminded = new HashMap<>();
    private final LaunchWatch launches = new LaunchWatch();
    private Mobs mobs;
    private PlayerPosition position;
    private DeployableScan scan;
    private SkyblockState state;
    private InstantSource clock;
    private Tracker tracker;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Values values;
    private boolean boss;
    private long trophies;
    private ValuePublisher<Card> card;
    private ValuePublisher<String> active;
    private ValuePublisher<String> orb;
    private ValuePublisher<Long> orbSeconds;
    private ValuePublisher<String> flare;
    private ValuePublisher<Long> flareSeconds;
    private ValuePublisher<Long> umberellaSeconds;
    private ValuePublisher<String> lantern;
    private ValuePublisher<Long> lanternSeconds;
    private ValuePublisher<Long> soonestSeconds;
    private ValuePublisher<String> outOfRange;
    private FeatureContext context;
    private RangeEdge edge;
    private RenderLimits.Handle limits;
    private Set<RenderLimits.Spot> calm = Set.of();
    private List<RangeEdge.Reach> reaches = List.of();
    private Subscription edgeTask;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        instances.clear();
        pending.clear();
        launches.reset();
        boss = false;
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        position = context.service(PlayerPosition.class);
        state = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(TRACKER);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        card = context.own(values.publish(CARD));
        active = context.own(values.publish(ACTIVE));
        orb = context.own(values.publish(ORB));
        orbSeconds = context.own(values.publish(ORB_SECONDS));
        flare = context.own(values.publish(FLARE));
        flareSeconds = context.own(values.publish(FLARE_SECONDS));
        umberellaSeconds = context.own(values.publish(UMBERELLA_SECONDS));
        lantern = context.own(values.publish(LANTERN));
        lanternSeconds = context.own(values.publish(LANTERN_SECONDS));
        soonestSeconds = context.own(values.publish(SOONEST_SECONDS));
        outOfRange = context.own(values.publish(OUT_OF_RANGE));
        edge = new RangeEdge(context.own(context.service(WorldShapes.class).add(List.of())));
        context.own((Subscription) () -> showEdges(List.of()));
        limits = context.own(context.service(RenderLimits.class).apply(RenderLimits.Limits.NONE));
        calm = Set.of();
        context.own(settings.onChange(HIDE_FLAMES, on -> refresh(clock.instant())));
        context.own(settings.onChange(SHOW_RANGE, on -> refresh(clock.instant())));
        context.on(MobsUpdated.class, this::read);
        context.on(ItemUsed.class, use -> launches.used(use.item().id(), use.eye(), clock.instant()));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), DeployablePatterns.REFUSED,
                match -> launches.refused()));
        context.on(GameContextChanged.class, event -> {
            reset();
            if (Islands.id(event.current().island().orElse("")).equals("glacite_mineshafts")) {
                schedule("mineshaft");
            }
        });
        trophies = values.get(TROPHY).map(v -> ((Number) v).longValue()).orElse(-1L);
        context.own(values.observe(TROPHY, value -> {
            long total = value.map(v -> ((Number) v).longValue()).orElse(-1L);
            if (trophies >= 0 && total > trophies && Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("crimson_isle")) {
                schedule("trophy_fishing");
            }
            trophies = total;
        }));
        context.scheduler().every(4, () -> {
            if (!instances.isEmpty() || !pending.isEmpty()) {
                refresh(clock.instant());
            }
        });
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.deployables").hiddenByDefault()
                .name("hud.combat.deployables")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.TOP_RIGHT, Anchor.BOTTOM_RIGHT, -8, -8, 1f))
                .show(Show.WHEN_ACTIVE).activity(ACTIVE).happening(v -> v.get(CARD).isPresent())
                .content(v -> v.get(CARD).map(Card::render).orElse(Element.EMPTY))
                .preview(ACTIVE, "Plasmaflux 42s · SOS Flare 2m 10s")
                .preview(CARD, new Card(List.of(new Row(DeployableKind.PLASMA, "42s left", .7f, Tone.NEUTRAL),
                        new Row(DeployableKind.SOS, "2m 10s left", 130f / 180, Tone.NEUTRAL)),
                        "+125% mana regen", List.of("Radiant covered by Plasmaflux"))).build()));
    }

    private void reset() {
        instances.clear();
        pending.clear();
        launches.reset();
        boss = false;
        refresh(clock.instant());
    }

    private void read(MobsUpdated event) {
        if (mobs.player().isEmpty()) {
            reset();
            return;
        }
        Instant now = clock.instant();
        var timer = state.compiled(DeployablePatterns.TIMER);
        var owner = state.compiled(DeployablePatterns.OWNER);
        if (scan == null || !scan.uses(timer, owner)) {
            scan = new DeployableScan(timer, owner);
        }
        boolean hadInstances = !instances.isEmpty();
        launches.player(mobs.player().get(), now);
        var stands = scan.read(mobs.nameTags(), mobs.heads(), mobs.heldHeads(), mobs.player().get(), now);
        if (hadInstances || !stands.isEmpty()) follow(stands, now, event.self());
        boolean up = mobs.ownBoss().isPresent();
        if (up && !boss) {
            schedule("slayer_boss");
        } else if (!up) {
            pending.remove("slayer_boss");
        }
        boss = up;
        if (hadInstances || !instances.isEmpty() || !pending.isEmpty()) {
            refresh(now);
        }
    }

    private void follow(List<Seen> stands, Instant now, String self) {
        var present = new HashSet<Integer>();
        stands.forEach(seen -> present.add(seen.id()));
        for (Seen seen : stands) {
            var instance = instances.get(seen.id());
            if (instance != null && instance.kind == seen.kind()) {
                instance.update(seen, now);
                continue;
            }
            var before = lost(seen, present);
            if (before == null) {
                instances.put(seen.id(), new Instance(seen, now));
            } else if (seen.end() == null) {
                // The one we know, or its replacement: its time will tell.
                present.add(before.seen.id());
                before.update(new Seen(before.seen.id(), before.kind, seen.position(), seen.distance(),
                        "", null, false), now);
            } else {
                instances.remove(before.seen.id());
                instances.put(seen.id(), before);
                before.update(seen, now);
            }
        }
        // Of two that appeared together, the one nearest to your click is yours.
        stands.stream().map(seen -> instances.get(seen.id())).filter(instance -> instance != null && !instance.kind.flare())
                .sorted(Comparator.comparingDouble(instance -> launches.distance(instance.kind, instance.seen.position())))
                .forEach(instance -> instance.decide(self, now));
        for (Seen seen : stands) {
            var instance = instances.get(seen.id());
            if (instance != null) {
                instance.tell(now);
            }
        }
        instances.values().removeIf(instance -> {
            if (present.contains(instance.seen.id())) {
                return false;
            }
            // Walking beyond capture distance can hide the tag before the two-second warning.
            var last = instance.seen;
            double distance = last.position().distanceTo(mobs.player().orElseThrow());
            if (distance > instance.kind.range && instance.end != null && !instance.expired) {
                instance.update(new Seen(last.id(), instance.kind, last.position(), distance,
                        last.owner(), null, last.estimated()), now);
                return false;
            }
            instance.expire();
            return true;
        });
    }

    /** The one we know that this must be, when its stand comes back as another entity. */
    private Instance lost(Seen seen, Set<Integer> present) {
        if (seen.kind().flare()) {
            return null;
        }
        for (Instance instance : instances.values()) {
            var at = instance.seen.position();
            if (instance.kind == seen.kind() && !instance.expired && instance.end != null
                    && !present.contains(instance.seen.id())
                    && Math.hypot(at.x() - seen.position().x(), at.z() - seen.position().z()) <= 1
                    && Math.abs(at.y() - seen.position().y()) <= 4
                    && (seen.owner().isEmpty() || instance.owner.isEmpty() || seen.owner().equals(instance.owner))
                    && (seen.end() == null || Duration.between(instance.end, seen.end()).abs().getSeconds() < 4)) {
                return instance;
            }
        }
        return null;
    }

    private final class Instance {
        final DeployableKind kind;
        /** A flare that burned before we saw it: {@link #end} is the latest it can end. */
        final boolean estimated;
        final Instant since;
        /** Placed while we were here, not one we walked or warped up to. */
        boolean fresh;
        /** Whose it is has been settled; an owner line can still correct it. */
        boolean decided;
        boolean told;
        boolean learned;
        boolean own;
        String owner = "";
        /** What a full meter stands for. */
        long full;
        Seen seen;
        Instant end;
        long lastRead = -1;
        Instant outside;
        /** It has covered us, so it can be left. */
        boolean reached;
        boolean selected;
        boolean warned;
        boolean left;
        boolean expired;

        Instance(Seen first, Instant now) {
            kind = first.kind();
            full = kind.duration;
            since = now;
            if (kind.flare()) {
                // A neighbour's launch looks the same as yours, so only your own click makes it yours.
                own = launches.claim(kind, first.position(), now);
                decided = true;
                estimated = !own && (first.estimated()
                        || !launches.saw(first.end().minusSeconds(kind.duration), first.distance()));
                fresh = !estimated;
            } else {
                estimated = false;
                fresh = launches.saw(now, first.distance());
            }
            update(first, now);
            expired = seconds(now) == 0;
        }

        /** An owner line decides, else your click, once the time shows that this one is new. */
        void decide(String self, Instant now) {
            boolean signed = !owner.isEmpty();
            if (!decided && (signed || end != null)) {
                decided = true;
                boolean mine = signed ? owner.equalsIgnoreCase(self)
                        : seconds(now) + Duration.between(since, now).getSeconds() >= kind.duration - 2;
                boolean clicked = mine && launches.claim(kind, seen.position(), since);
                own = signed ? mine : clicked;
                fresh |= clicked;
                // Your own hole that you come back to: no news that it is about to end.
                warned = own && !fresh && end != null && seconds(now) <= settings.get(WARN_SECONDS);
            } else if (signed) {
                own = owner.equalsIgnoreCase(self);
            }
        }

        /** Says once that it was placed, and remembers what you use. */
        void tell(Instant now) {
            if (!told && (end != null || !now.isBefore(since.plus(UNTIMED)))) {
                told = true;
                // One that was already there is no news, also when a warp shows it again.
                if (fresh && seconds(now) != 0) {
                    announce("placed", seconds(now));
                }
            }
            if (own && fresh && !learned && !expired) {
                learned = true;
                tracker.add(kind.category, 1);
                tracker.replace(kind.category + "_last", now.getEpochSecond());
                tracker.setLabel(kind.category, kind.label);
            }
        }

        void update(Seen next, Instant now) {
            seen = next;
            if (!next.owner().isEmpty()) {
                owner = next.owner();
            }
            // Repeated snapshots of the same whole second must not keep pushing expiry back.
            if (kind.flare()) {
                // The client's age starts over when the stand comes back into view: keep the first reading.
                if (end == null) {
                    end = next.end();
                }
            } else if (next.end() != null) {
                long reported = Duration.between(now, next.end()).getSeconds();
                if (lastRead != reported) {
                    end = next.end();
                }
                lastRead = reported;
                if (reported > full) {
                    full = Math.max(reported, 2L * kind.duration);
                }
            }
            if (next.inRange()) {
                reached = true;
                outside = null;
            } else if (selected && own && outside == null) {
                outside = now;
            }
        }

        boolean timed() {
            return end != null && !estimated;
        }

        long seconds(Instant now) {
            if (end == null) {
                return -1;
            }
            Duration remaining = Duration.between(now, end);
            return Math.max(0, remaining.getSeconds() + (remaining.getNano() == 0 ? 0 : 1));
        }

        void announce(String event, long seconds) {
            triggers.fire(Id.of("deployable." + event), Map.of("kind", kind.label, "category", kind.category,
                    "seconds", seconds, "own", own));
        }

        void expire() {
            if (!expired) {
                expired = true;
                triggers.fire(Id.of("deployable.expired"), Map.of("kind", kind.label,
                        "category", kind.category, "own", own));
            }
        }

        void check(Instant now, long seconds, long threshold) {
            if (!warned && !estimated && seconds > 0 && seconds <= threshold && (own || settings.get(WARN_OTHERS))) {
                warned = true;
                announce("expiring", seconds);
                String text = kind.label + " ends in " + seconds + "s";
                if (settings.get(WARN_TITLE)) {
                    alerts.title(text, 2);
                } else {
                    alerts.urgent(text, 3);
                }
                if (settings.get(WARN_SOUND)) {
                    alerts.sound(Alerts.Sound.WARNING);
                }
            }
            if (own && !left && outside != null && !now.isBefore(outside.plusSeconds(2))) {
                left = true;
                triggers.fire(Id.of("deployable.left_range"), Map.of("kind", kind.label,
                        "category", kind.category, "distance", seen.distance()));
                if (settings.get(RANGE_WARNING)) {
                    alerts.urgent("Out of " + kind.label + " range", 3);
                }
            }
        }
    }

    private void refresh(Instant now) {
        Map<String, Instance> winners = new HashMap<>();
        for (Instance instance : instances.values()) {
            instance.selected = false;
            if (instance.seconds(now) == 0) {
                instance.expire();
            }
            if (!instance.expired && instance.seen.inRange()) {
                winners.merge(instance.kind.category, instance, Deployables::stronger);
            }
        }
        var rows = new ArrayList<Row>();
        var hints = new ArrayList<String>();
        var summary = new StringJoiner(" · ");
        long threshold = settings.get(WARN_SECONDS);
        long soonest = Long.MAX_VALUE;
        String outside = null;
        for (String category : CATEGORIES) {
            var winner = winners.get(category);
            if (winner != null) {
                winner.selected = true;
                long seconds = winner.seconds(now);
                if (winner.own && seconds >= 0 && !winner.estimated) {
                    soonest = Math.min(soonest, seconds);
                }
                String time = time(seconds, winner.estimated);
                summary.add(winner.kind.label + (time.isEmpty() ? "" : " " + time));
                Tone tone = seconds >= 0 && seconds <= threshold ? Tone.WARNING : Tone.NEUTRAL;
                rows.add(new Row(winner.kind, time.isEmpty() ? "" : time + " left", fraction(winner, seconds), tone));
            }
        }
        for (Instance instance : instances.values()) {
            if (instance.expired) {
                continue;
            }
            long seconds = instance.seconds(now);
            instance.check(now, seconds, threshold);
            if (!instance.seen.inRange()) {
                if (instance.own && instance.outside != null) {
                    outside = instance.kind.label;
                }
                // Somebody else's is not yours to act on once you have walked away.
                if (instance.own && instance.reached) {
                    rows.add(new Row(instance.kind, "Out of range", fraction(instance, seconds), Tone.DANGER));
                }
            } else if (!instance.selected && settings.get(SHOW_COVERED)) {
                var winner = winners.get(instance.kind.category).kind;
                if (instance.kind != winner) {
                    hints.add(instance.kind.label + " covered by " + winner.label);
                }
            }
        }
        publish(orb, orbSeconds, winners.get("orb"), now);
        publish(flare, flareSeconds, winners.get("flare"), now);
        publish(lantern, lanternSeconds, winners.get("lantern"), now);
        publish(null, umberellaSeconds, winners.get("umberella"), now);
        set(soonestSeconds, soonest == Long.MAX_VALUE ? null : soonest);
        set(outOfRange, outside);
        set(active, winners.isEmpty() ? null : summary.toString());
        set(card, rows.isEmpty() ? null : new Card(List.copyOf(rows), mana(winners), List.copyOf(hints)));
        showEdges(settings.get(SHOW_RANGE) ? reaches(winners, now) : List.of());
        calm(settings.get(HIDE_FLAMES));
        pending.entrySet().removeIf(entry -> {
            if (now.isBefore(entry.getValue())) {
                return false;
            }
            remind(entry.getKey(), winners, now);
            return true;
        });
    }

    /**
     * The mana regeneration you get here. Only one deployable's buff applies, and nothing we know says which one
     * wins between an orb, a flare and the rest: when they differ, the highest is only the most it can be.
     */
    private static String mana(Map<String, Instance> winners) {
        int most = 0;
        int least = Integer.MAX_VALUE;
        for (var winner : winners.values()) {
            if (winner.kind != DeployableKind.BLACK_HOLE) {
                most = Math.max(most, winner.kind.mana);
                least = Math.min(least, winner.kind.mana);
            }
        }
        return most == 0 ? "" : (least < most ? "Up to +" : "+") + most + "% mana regen";
    }

    /** What covers you, and your own that you left when nothing as good took over. */
    private List<RangeEdge.Reach> reaches(Map<String, Instance> winners, Instant now) {
        var result = new ArrayList<RangeEdge.Reach>();
        for (Instance instance : instances.values()) {
            var winner = winners.get(instance.kind.category);
            boolean left = instance.own && instance.reached && !instance.expired && !instance.seen.inRange()
                    && (winner == null || winner.kind.tier < instance.kind.tier);
            if (instance == winner || left) {
                result.add(new RangeEdge.Reach(instance.seen.position(), instance.kind.range, !left,
                        instance.own && instance.fresh && now.isBefore(instance.since.plus(WHOLE_EDGE))));
            }
        }
        return result;
    }

    /** A flare burns on the spot, and its flames hide what stands behind it. */
    private void calm(boolean hide) {
        var next = new HashSet<RenderLimits.Spot>();
        if (hide) for (Instance instance : instances.values()) {
            if (instance.kind.flare() && !instance.expired)
                next.add(new RenderLimits.Spot(instance.seen.position(), 2.5, Set.of("minecraft:flame")));
        }
        if (next.equals(calm)) return;
        calm = next;
        limits.set(next.isEmpty() ? RenderLimits.Limits.NONE
                : RenderLimits.Limits.of(RenderLimits.Local.particles(next)));
    }

    /** Follows the player only while there is an edge to show. */
    private void showEdges(List<RangeEdge.Reach> next) {
        reaches = next;
        if (next.isEmpty()) {
            if (edgeTask != null) {
                edgeTask.close();
                edgeTask = null;
                edge.clear();
            }
        } else if (edgeTask == null) {
            edgeTask = context.scheduler().every(2, () ->
                    position.feet().or(mobs::player).ifPresent(feet -> edge.draw(reaches, feet)));
        }
    }

    /** Of two equal ones the row follows yours, then the one whose time is known, then the one that lasts. */
    private static Instance stronger(Instance a, Instance b) {
        if (a.kind != b.kind) {
            return a.kind.tier >= b.kind.tier ? a : b;
        }
        if (a.own != b.own) {
            return a.own ? a : b;
        }
        if (a.timed() != b.timed()) {
            return a.timed() ? a : b;
        }
        return a.end != null && b.end.isAfter(a.end) ? b : a;
    }

    private static void publish(ValuePublisher<String> name, ValuePublisher<Long> time, Instance winner, Instant now) {
        if (name != null) {
            set(name, winner == null ? null : winner.kind.label);
        }
        // A number cannot say "at most", so an estimate gives none.
        set(time, winner == null || winner.estimated || winner.seconds(now) < 0 ? null : winner.seconds(now));
    }

    private static <T> void set(ValuePublisher<T> publisher, T value) {
        if (value == null) {
            publisher.clear();
        } else {
            publisher.set(value);
        }
    }

    private void schedule(String reason) {
        pending.putIfAbsent(reason, clock.instant().plusSeconds(settings.get(REMIND_DELAY_SECONDS)));
    }

    private void remind(String reason, Map<String, Instance> winners, Instant now) {
        var previous = reminded.get(reason);
        if (previous != null && now.isBefore(previous.plusSeconds(60))) {
            return;
        }
        // Only one line per reason. Prefer the most recently placed missing category.
        CATEGORIES.stream().filter(c -> !winners.containsKey(c) && tracker.total(c) > 0)
                .filter(c -> tracker.total(c + "_last") >= now.minus(Duration.ofDays(7)).getEpochSecond())
                .max(Comparator.comparingDouble(c -> tracker.total(c + "_last")))
                .ifPresent(category -> tracker.label(category).ifPresent(label -> {
                    reminded.put(reason, now);
                    triggers.fire(Id.of("deployable.missing"), Map.of("category", category, "reason", reason));
                    if (settings.get(REMIND)) alerts.line("Place your " + label, 4);
                }));
    }

    private static float fraction(Instance instance, long seconds) {
        return seconds < 0 || instance.estimated ? -1 : Math.min(1f, (float) seconds / instance.full);
    }

    private static String time(long seconds, boolean estimated) {
        if (seconds < 0) {
            return "";
        }
        return (estimated ? "up to " : "") + SkyblockCalendar.countdown(seconds);
    }

    private record Row(DeployableKind kind, String time, float fraction, Tone tone) {}

    private record Card(List<Row> rows, String mana, List<String> hints) {
        Element render() {
            List<Element> elements = new ArrayList<>();
            for (var row : rows) {
                elements.add(Ui.itemRow(row.kind.item, row.kind.label, Span.of(row.time, row.tone.text())));
                if (row.fraction >= 0) {
                    elements.add(HealthLabel.meter(row.fraction, row.tone));
                }
            }
            if (!mana.isEmpty()) {
                elements.add(Ui.hint(mana));
            }
            hints.forEach(hint -> elements.add(Ui.hint(hint)));
            return Ui.card("Deployables", elements.toArray(Element[]::new));
        }
    }
}
