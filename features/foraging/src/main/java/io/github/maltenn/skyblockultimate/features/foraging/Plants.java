package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;
import java.util.stream.Collectors;

/** Marks Lushlilac, Sea Lumies and Ruby Veilshroom you can see. Read-only, depth-tested only. */
@RegisterFeature(id = "foraging.plants", islands = {"galatea", "foraging_2", "torrhus_canyon", "foraging_3"})
public final class Plants implements Feature {
    private static final String PREFIX = "foraging.plants.";
    public static final Setting<Boolean> LUSHLILAC = Setting.toggle(PREFIX + "lushlilac", true);
    public static final Setting<Boolean> SEA_LUMIES = Setting.toggle(PREFIX + "sea_lumies", true);
    public static final Setting<Long> SEA_LUMIES_MIN = Setting.wholeNumber(PREFIX + "sea_lumies_min", 3, 1, 4).onlyIf(SEA_LUMIES);
    public static final Setting<Boolean> VEILSHROOM = Setting.toggle(PREFIX + "veilshroom", true);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 32, 12, 32);
    /** How far to look for plants in plain sight, 0 for only the near scan. */
    public static final Setting<Long> FAR_RANGE = Setting.wholeNumber(PREFIX + "far_range", 96, 0, 160);
    public static final Setting<Long> MEMORY_RANGE = Setting.wholeNumber(PREFIX + "memory_range", 64, 16, 128);
    public static final Setting<String> MARK = MarkStyle.seen(PREFIX + "mark", MarkStyle.OUTLINE);
    public static final Setting<Long> LABELS = Setting.wholeNumber(PREFIX + "labels", 3, 0, 10).onlyIf(MARK, MarkStyle.NAME);
    public static final Setting<Boolean> BEAM = Setting.toggle(PREFIX + "beam", false);
    public static final Setting<Boolean> CARD = Setting.toggle(PREFIX + "card", true);
    public static final Setting<String> LUSHLILAC_COLOR = Setting.color(PREFIX + "lushlilac_color", "FF55FF").onlyIf(LUSHLILAC);
    public static final Setting<String> SEA_LUMIES_COLOR = Setting.color(PREFIX + "sea_lumies_color", "55FFFF").onlyIf(SEA_LUMIES);
    public static final Setting<String> VEILSHROOM_COLOR = Setting.color(PREFIX + "veilshroom_color", "AA00AA").onlyIf(VEILSHROOM);

    public static final ValueKey<Long> NEARBY = ValueKey.of("foraging.plants_nearby", Long.class);
    public static final ValueKey<Long> LUSH = ValueKey.of("foraging.lushlilacs_nearby", Long.class);
    public static final ValueKey<Long> SEA = ValueKey.of("foraging.sea_lumies_nearby", Long.class);
    public static final ValueKey<Long> RUBY = ValueKey.of("foraging.veilshrooms_nearby", Long.class);
    public static final ValueKey<Double> DISTANCE = ValueKey.of("foraging.plant_distance", Double.class);
    public static final ValueKey<Long> PICKED = ValueKey.of("foraging.plants_picked_session", Long.class);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("foraging.plants_available", Boolean.class);
    public static final ValueKey<Boolean> COUNTS = ValueKey.of("foraging.plant_counts_available", Boolean.class);

    private ValuePublisher<Long> nearby;
    private ValuePublisher<Long> lush;
    private ValuePublisher<Long> sea;
    private ValuePublisher<Long> ruby;
    private ValuePublisher<Double> distance;
    private ValuePublisher<Long> picked;
    private ValuePublisher<Boolean> available;
    private ValuePublisher<Boolean> counts;
    private ValuePublisher<PlantCard> card;
    private Values values;
    private Mobs mobs;
    private BlockChanges changes;
    private PlayerPosition player;
    private Settings settings;
    private Triggers triggers;
    private InstantSource clock;
    private WorldShapes.Handle shapes;
    private Subscription need, watch, live;
    private VisibleBlocks sight;
    private VisibleBlocks.Survey survey = VisibleBlocks.Survey.NONE;
    private List<SightedBlock> sighted = List.of();
    private Set<String> ids = Set.of();
    private PlantSpots spots;
    private final Set<Vec3> seen = new HashSet<>();
    private final Map<PlantKind, Integer> colors = new EnumMap<>(PlantKind.class);
    /** "This session" runs until the game closes, and every warp starts the feature again. */
    private static final AcrossWarps<long[]> PICKUPS = new AcrossWarps<>(() -> new long[1]);
    private long[] pickups;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        nearby = context.own(values.publish(NEARBY));
        lush = context.own(values.publish(LUSH));
        sea = context.own(values.publish(SEA));
        ruby = context.own(values.publish(RUBY));
        distance = context.own(values.publish(DISTANCE));
        picked = context.own(values.publish(PICKED));
        available = context.own(values.publish(AVAILABLE));
        counts = context.own(values.publish(COUNTS));
        pickups = PICKUPS.of(values);
        picked.set(pickups[0]);
        card = context.own(values.publish(PlantCard.KEY));
        context.own(context.service(Hud.class).add(PlantCard.widget()));
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        changes = context.service(BlockChanges.class);
        sight = context.service(VisibleBlocks.class);
        triggers = context.service(Triggers.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        shapes.category(MarkerLook.HELPERS);
        context.own(this::release);
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> changeIsland()));
        context.on(MobsUpdated.class, ignored -> scan());
        context.on(BlockChanged.class, event -> {
            if (live == null || !(ids.contains(event.from()) || ids.contains(event.to()))) return;
            spots.changed(event);
            refresh();
        });
        context.on(BlockMined.class, e -> touch(e.position(), e.atMillis()));
        context.on(BlockUsed.class, e -> touch(e.position(), e.atMillis()));
        context.own(settings.onChange(RANGE, ignored -> rewatch()));
        context.own(settings.onChange(FAR_RANGE, ignored -> {
            look();
            refresh();
        }));
        for (var setting : List.of(LUSHLILAC, SEA_LUMIES, VEILSHROOM, SEA_LUMIES_MIN, MEMORY_RANGE,
                LABELS, BEAM, CARD)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        for (var setting : List.of(LUSHLILAC_COLOR, SEA_LUMIES_COLOR, VEILSHROOM_COLOR)) {
            context.own(settings.onChange(setting, ignored -> {
                colors.clear();
                refresh();
            }));
        }
        context.scheduler().every(10, this::refresh);
        changeIsland();
    }

    private void release() {
        if (live != null) live.close();
        if (watch != null) watch.close();
        if (need != null) need.close();
        live = watch = need = null;
        survey.close();
        survey = VisibleBlocks.Survey.NONE;
        sighted = List.of();
    }

    private void changeIsland() {
        release();
        seen.clear();
        var kinds = PlantKind.forIsland(values.get(SkyblockValues.ISLAND).orElse(""));
        spots = new PlantSpots(kinds);
        ids = kinds.stream().map(k -> k.block).collect(Collectors.toSet());
        if (!ids.isEmpty()) {
            need = mobs.need();
            rewatch();
            look();
            if (changes.available()) live = changes.watch(ids);
        }
        refresh();
    }

    private void look() {
        survey.close();
        survey = VisibleBlocks.Survey.NONE;
        int range = settings.get(FAR_RANGE).intValue();
        if (need != null && range > 0) survey = sight.survey(ids, range);
    }

    private void rewatch() {
        if (need == null) return;
        var previous = watch;
        watch = mobs.watchBlocks(ids, settings.get(RANGE).intValue(), 12);
        if (previous != null) previous.close();
    }

    private void scan() {
        if (watch == null || !mobs.blocksAvailable()) return;
        mobs.player().ifPresent(feet -> spots.scan(mobs.blocks(), mobs::blockCount, feet,
                settings.get(RANGE).intValue(), 12, settings.get(SEA_LUMIES_MIN).intValue(), clock.millis()));
        refresh();
    }

    private void touch(Vec3 pos, long now) {
        spots.touched(pos, now);
        refresh();
    }

    private void refresh() {
        for (var pick : spots.expire(clock.millis())) {
            picked.set(++pickups[0]);
            var fields = new HashMap<String, Object>();
            fields.put("kind", pick.kind().display());
            pick.amount().ifPresent(n -> fields.put("amount", (long) n));
            triggers.fire(Id.of("foraging.plant_picked"), fields);
        }
        var now = survey.sighted();
        if (now != sighted) {
            sighted = now;
            spots.far(now);
        }
        available.set(mobs.blocksAvailable());
        var enabled = EnumSet.noneOf(PlantKind.class);
        if (settings.get(LUSHLILAC)) enabled.add(PlantKind.LUSHLILAC);
        if (settings.get(SEA_LUMIES)) enabled.add(PlantKind.SEA_LUMIES);
        if (settings.get(VEILSHROOM)) enabled.add(PlantKind.RUBY_VEILSHROOM);
        spots.filter(enabled, settings.get(SEA_LUMIES_MIN).intValue());
        var feet = player.feet().or(mobs::player);
        var marks = feet.map(p -> spots.visible(p, settings.get(MEMORY_RANGE).intValue(), 48)).orElse(List.of());
        if (marks.isEmpty()) {
            counts.set(mobs.blockCountAvailable());
            shapes.set(List.of());
            nearby.set(0L);
            lush.set(0L);
            sea.set(0L);
            ruby.set(0L);
            distance.clear();
            card.clear();
            return;
        }
        counts.set(mobs.blockCountAvailable() && marks.stream()
                .noneMatch(s -> s.kind() == PlantKind.SEA_LUMIES && s.count().isEmpty()));
        var totals = new EnumMap<PlantKind, Long>(PlantKind.class);
        var nearest = new LinkedHashMap<PlantKind, Vec3>();
        var draw = new ArrayList<Shape>();
        long labels = settings.get(LABELS);
        int rank = 0;
        for (var spot : marks) {
            totals.merge(spot.kind(), 1L, Long::sum);
            nearest.putIfAbsent(spot.kind(), spot.center());
            draw(draw, spot, ++rank, labels);
        }
        shapes.set(draw);
        nearby.set((long) marks.size());
        lush.set(totals.getOrDefault(PlantKind.LUSHLILAC, 0L));
        sea.set(totals.getOrDefault(PlantKind.SEA_LUMIES, 0L));
        ruby.set(totals.getOrDefault(PlantKind.RUBY_VEILSHROOM, 0L));
        var here = feet.orElseThrow();
        distance.set(Math.round(here.distanceTo(marks.getFirst().center()) * 10) / 10.0);
        if (settings.get(CARD)) {
            var look = player.look();
            var rows = new ArrayList<PlantCard.Row>();
            nearest.forEach((kind, pos) -> rows.add(new PlantCard.Row(kind.display(),
                    totals.get(kind) + (totals.get(kind) == 1 ? " plant · " : " plants · ") + CritterCard.direction(here, pos, look))));
            card.set(new PlantCard(marks.size(), List.copyOf(rows), pickups[0]));
        } else card.clear();
        for (var spot : marks) {
            if (seen.add(spot.corner())) announce(spot);
        }
    }

    private void announce(PlantSpots.Spot spot) {
        var fields = new HashMap<String, Object>();
        fields.put("kind", spot.kind().display());
        fields.put("x", (long) spot.x());
        fields.put("y", (long) spot.y());
        fields.put("z", (long) spot.z());
        spot.count().ifPresent(n -> fields.put("count", (long) n));
        triggers.fire(Id.of("foraging.plant_seen"), fields);
    }

    private void draw(List<Shape> draw, PlantSpots.Spot spot, int rank, long labels) {
        int color = colors.computeIfAbsent(spot.kind(), kind -> switch (kind) {
            case LUSHLILAC -> color(LUSHLILAC_COLOR);
            case SEA_LUMIES -> color(SEA_LUMIES_COLOR);
            case RUBY_VEILSHROOM -> color(VEILSHROOM_COLOR);
        });
        int fill = 0x55000000 | (color & 0xFFFFFF);
        draw.add(new Shape.Outline(Box.block(spot.x(), spot.y(), spot.z()).grow(.002), fill, true, false));
        // The Lushlilac's outline says enough (Marc, playtest 2026-12-21).
        if (rank <= labels && spot.kind() != PlantKind.LUSHLILAC) {
            String suffix = spot.count().isPresent() ? " ×" + spot.count().getAsInt() : "";
            draw.add(new Shape.Label(spot.center().add(0, .8, 0), spot.kind().display() + suffix, color, false, true));
        }
        if (rank == 1 && settings.get(BEAM)) {
            // Shape.Beam is always drawn through walls. Use a depth-tested column instead.
            draw.add(new Shape.Outline(Box.around(spot.center(), .18, 64), fill, true, false));
        }
    }

    private int color(Setting<String> setting) {
        return ColorCode.of(settings.get(setting), setting);
    }
}
