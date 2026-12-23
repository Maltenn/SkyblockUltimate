package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.BlockChanges;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlock;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@RegisterFeature(id = "mining.spread_map", islands = {"mining_3", "mineshaft"})
public final class SpreadMap implements Feature {
    private static final String ID = "mining.spread_map";
    public static final Setting<String> SHOW = Setting.choice(ID + ".show", "umber_tungsten",
            "umber_tungsten", "umber", "tungsten");
    public static final Setting<String> COUNT = Setting.choice(ID + ".count", "touching", "touching", "faces").more();
    public static final Setting<Long> RADIUS = Setting.wholeNumber(ID + ".radius", 6, 3, 8);
    public static final Setting<Long> MAX = Setting.wholeNumber(ID + ".max", 40, 5, 120);
    public static final Setting<Long> OPACITY = Setting.wholeNumber(ID + ".opacity", 30, 10, 80);
    public static final Setting<Boolean> SHOW_REST = Setting.toggle(ID + ".show_rest", false).more();
    public static final Setting<Boolean> PICK = Setting.toggle(ID + ".pick", true);
    public static final Setting<Long> LINGER_SECONDS = Setting.wholeNumber(ID + ".linger_seconds", 10, 2, 60);
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);

    public static final ValueKey<Long> TARGET = ValueKey.of("mining.spread_target", Long.class);
    public static final ValueKey<Long> BEST = ValueKey.of("mining.spread_best", Long.class);
    public static final ValueKey<Long> AVERAGE = ValueKey.of("mining.spread_average_hundredths", Long.class);
    public static final ValueKey<String> METAL = ValueKey.of("mining.spread_metal", String.class);
    static final ValueKey<SpreadMapCard> CARD = ValueKey.of(ID + "_card", SpreadMapCard.class);

    private static final Map<String, Set<String>> IDS = BlockTable.ROWS.stream()
            .filter(row -> row.category() == BlockTable.Category.GLACITE_METAL)
            .collect(Collectors.groupingBy(BlockTable.Row::name,
                    Collectors.mapping(BlockTable.Row::vanillaId, Collectors.toUnmodifiableSet())));
    private final Map<String, SpreadMapMeter> meters = new HashMap<>();
    private Settings settings;
    private Values values;
    private PlayerPosition player;
    private VisibleBlocks visible;
    private BlockChanges changes;
    private InstantSource clock;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> target, best, average;
    private ValuePublisher<String> metal;
    private ValuePublisher<SpreadMapCard> card;
    private Subscription watch;
    private String island, area, active;
    private boolean eligible, dirty;
    private long seen, tick, nextCheck, scanned = -10;
    private TargetBlock aim;
    private Vec3 feet, pick;
    private Look look;
    private List<VisibleBlock> blocks = List.of();
    private Long high;
    private SpreadMapCard previous;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        player = context.service(PlayerPosition.class);
        visible = context.service(VisibleBlocks.class);
        changes = context.service(BlockChanges.class);
        clock = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        target = context.own(values.publish(TARGET));
        best = context.own(values.publish(BEST));
        average = context.own(values.publish(AVERAGE));
        metal = context.own(values.publish(METAL));
        card = context.own(values.publish(CARD));
        context.own((Subscription) this::stop);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Spread map")
                .show(Show.WHEN_ACTIVE).activity(CARD).rows(2)
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 264))
                .content(r -> r.get(CARD).map(SpreadMapCard::render).orElse(Element.EMPTY))
                .preview(CARD, SpreadMapCard.PREVIEW).build()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> {
            stop();
            meters.clear();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> location()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> location()));
        context.own(values.observe(Hotm.TREE, ignored -> {
            location();
            draw();
        }));
        for (Setting<?> s : List.of(MAX, COUNT, OPACITY, SHOW_REST, PICK)) {
            context.own(settings.onChange(s, ignored -> draw()));
        }
        context.own(settings.onChange(HUD, enabled -> {
            if (enabled && previous != null) card.set(previous);
            else card.clear();
        }));
        context.own(settings.onChange(RADIUS, ignored -> {
            if (active != null) {
                dirty = true;
                blocks = List.of();
                draw();
                update();
            }
        }));
        context.own(settings.onChange(SHOW, ignored -> update()));
        context.own(settings.onChange(LINGER_SECONDS, ignored -> update()));
        context.on(BlockBroken.class, this::broken);
        context.on(BlockChanged.class, this::changed);
        context.scheduler().every(1, () -> {
            tick++;
            update();
        });
        location();
    }

    /** -1 while the Heart of the Mountain menu has not been read yet, 0 without the perk. */
    private int level() {
        return values.get(Hotm.TREE).map(tree -> Optional.ofNullable(tree.perks()
                .get(HotmCosts.key("Efficient Miner"))).map(HotmPerk::level).orElse(0)).orElse(-1);
    }

    private void location() {
        island = values.get(SkyblockValues.ISLAND).orElse("");
        area = values.get(SkyblockValues.AREA).orElse("");
        // Without the Efficient Miner perk nothing spreads, and the tint would only puzzle a new miner. Not read yet:
        // whoever gets here has most likely bought it, so do not wait silently for the menu.
        eligible = level() != 0 && (island.equals("mineshaft") || island.equals("mining_3")
                && MiningPatterns.GLACITE.compiled().matcher(area).matches());
        if (!eligible) stop();
    }

    private boolean allowed(String name) {
        String show = settings.get(SHOW);
        return show.equals("umber_tungsten") || show.equalsIgnoreCase(name);
    }

    private void meet(String id) {
        if (active != null && IDS.get(active).contains(id)) {
            seen = clock.millis();
            return;
        }
        var row = BlockTable.lookup(id, island, area).orElse(null);
        if (row == null || row.category() != BlockTable.Category.GLACITE_METAL) return;
        stop();
        if (!allowed(row.name())) return;
        active = row.name();
        meters.computeIfAbsent(active, ignored -> new SpreadMapMeter());
        if (changes.available()) watch = changes.watch(IDS.get(active));
        seen = clock.millis();
        dirty = true;
    }

    private void broken(BlockBroken event) {
        if (!eligible || !visible.available()) return;
        meet(event.block());
        if (active == null || !IDS.get(active).contains(event.block())) return;
        dirty = true;
        if (watch != null) meters.get(active).own(event.position(), event.atMillis());
    }

    private void changed(BlockChanged event) {
        if (active == null) return;
        var ids = IDS.get(active);
        if (!ids.contains(event.from()) && !ids.contains(event.to())) return;
        dirty = true;
        if (!ids.contains(event.to())) meters.get(active).changed(event.position(), event.atMillis());
    }

    private void update() {
        if (!eligible || !visible.available()) {
            stop();
            return;
        }
        if (active != null && !allowed(active)) stop();
        TargetBlock next = player.targetAvailable() ? player.target().orElse(null) : null;
        if (next != null && (active == null || !next.equals(aim))) meet(next.block());
        else if (next != null && IDS.get(active).contains(next.block())) seen = clock.millis();
        if (active == null) return;
        long now = clock.millis();
        if (now - seen >= settings.get(LINGER_SECONDS) * 1000) {
            stop();
            return;
        }
        boolean refresh = meters.get(active).expire(now) || !Objects.equals(aim, next);
        aim = next;
        if (dirty ? tick - scanned >= 4 : tick >= nextCheck) {
            nextCheck = tick + 10;
            Vec3 p = player.feet().orElse(null);
            Look l = player.look().orElse(new Look(0, 0));
            if (p == null) {
                stop();
                return;
            }
            if (dirty || moved(p, l)) {
                feet = p;
                look = l;
                blocks = visible.near(IDS.get(active), settings.get(RADIUS).intValue());
                if (!visible.available()) {
                    stop();
                    return;
                }
                dirty = false;
                scanned = tick;
                draw();
                return;
            }
        }
        if (refresh && feet != null) publish();
    }

    private boolean moved(Vec3 p, Look l) {
        return Math.floor(feet.x()) != Math.floor(p.x()) || Math.floor(feet.y()) != Math.floor(p.y())
                || Math.floor(feet.z()) != Math.floor(p.z())
                || Math.floor(look.yaw() / 5) != Math.floor(l.yaw() / 5)
                || Math.floor(look.pitch() / 5) != Math.floor(l.pitch() / 5);
    }

    private void draw() {
        if (feet == null) return;
        int level = level();
        var view = SpreadMapScore.rank(blocks, settings.get(COUNT).equals("faces"), level,
                feet.add(0, 1.62, 0), look, pick, settings.get(MAX).intValue());
        pick = view.pick();
        high = view.marks().isEmpty() ? null : (long) view.marks().getFirst().score();
        int alpha = (int) Math.round(settings.get(OPACITY) * 255.0 / 100) << 24;
        List<Shape> marks = new ArrayList<>();
        for (var mark : view.marks()) {
            if (mark.tier() == SpreadMapScore.Tier.REST && !settings.get(SHOW_REST)) continue;
            Vec3 p = mark.position();
            Box box = new Box(p, p.add(1, 1, 1)).grow(-.01);
            int color = rgb(switch (mark.tier()) {
                case BEST -> Tone.SUCCESS;
                case GOOD -> Tone.ACCENT;
                case REST -> Tone.NEUTRAL;
            });
            marks.add(new Shape.Outline(box, alpha | color, true, false));
            if (settings.get(PICK) && p.equals(pick)) {
                marks.add(new Shape.Outline(box, 0xff000000 | color, false, false));
            }
        }
        shapes.set(List.copyOf(marks));
        publish();
    }

    // World shapes take packed RGB, unlike HUD theme tokens.
    static int rgb(Tone tone) {
        return switch (tone) {
            case SUCCESS -> 0x49ecad;
            case ACCENT -> 0x739dff;
            default -> 0xb6c1d2;
        };
    }

    private void publish() {
        Long score = null;
        if (aim != null) {
            for (var b : blocks) {
                if (b.position().equals(aim.position()) && b.block().equals(aim.block())) {
                    score = (long) SpreadMapScore.score(b, settings.get(COUNT).equals("faces"));
                    break;
                }
            }
        }
        var meter = meters.get(active);
        Long mean = meter.size() >= 5 ? meter.hundredths() : null;
        if (previous == null) metal.set(active);
        if (!Objects.equals(previous == null ? null : previous.target(), score)) set(target, score);
        if (!Objects.equals(previous == null ? null : previous.best(), high)) set(best, high);
        if (!Objects.equals(previous == null ? null : previous.average(), mean)) set(average, mean);
        var next = new SpreadMapCard(active, score, high, mean);
        if (!next.equals(previous) && settings.get(HUD)) card.set(next);
        previous = next;
    }

    private static void set(ValuePublisher<Long> publisher, Long value) {
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    private void stop() {
        if (active == null) return;
        if (watch != null) watch.close();
        watch = null;
        meters.get(active).cancel();
        active = null;
        aim = null;
        feet = pick = null;
        blocks = List.of();
        high = null;
        previous = null;
        shapes.set(List.of());
        metal.clear();
        target.clear();
        best.clear();
        average.clear();
        card.clear();
    }
}
