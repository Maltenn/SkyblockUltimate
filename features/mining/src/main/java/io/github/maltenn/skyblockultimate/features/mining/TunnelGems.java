package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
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
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@RegisterFeature(id = "mining.tunnel_gems", islands = {MiningTab.DWARVEN_MINES})
public final class TunnelGems implements Feature {
    private static final String ID = "mining.tunnel_gems";
    public static final Setting<Boolean> MARKERS = Setting.toggle(ID + ".markers", true);
    public static final Setting<Boolean> LABELS = Setting.toggle(ID + ".labels", true);
    public static final Setting<Boolean> THROUGH_WALLS = Setting.toggle(ID + ".through_walls", false);
    public static final Setting<String> SHOW = Setting.choice(ID + ".show", "commission", "all", "commission");
    public static final Setting<Long> MAX = Setting.wholeNumber(ID + ".max", 6, 1, 20);
    public static final Setting<Long> RANGE = Setting.wholeNumber(ID + ".range", 96, 16, 256);
    public static final Setting<Long> RECENT_SECONDS = Setting.wholeNumber(ID + ".recent_seconds", 60, 0, 600);
    public static final Setting<Boolean> LEARN = Setting.toggle(ID + ".learn", true).more();
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<String> LEARNED = Setting.text(ID + ".learned", "");

    public static final ValueKey<Long> KNOWN = ValueKey.of(ID + "_known", Long.class);
    public static final ValueKey<String> NEXT = ValueKey.of(ID + "_next", String.class);
    public static final ValueKey<Long> DISTANCE = ValueKey.of(ID + "_next_distance", Long.class);
    public static final ValueKey<String> WANTED = ValueKey.of(ID + "_wanted", String.class);
    public static final ValueKey<String> MISSING = ValueKey.of(ID + "_missing", String.class);
    static final ValueKey<VeinCard> CARD = ValueKey.of(ID + "_card", VeinCard.class);

    private final VeinBook book = new VeinBook();
    private final Set<Gem.Type> wanted = new LinkedHashSet<>();
    private final Map<Vec3, Mining> mining = new HashMap<>();
    private final Set<Vec3> arrived = new HashSet<>();
    private Settings settings;
    private InstantSource clock;
    private PlayerPosition player;
    private Values values;
    private Triggers triggers;
    private Waypoints waypoints;
    private WorldShapes.Handle shapes, path;
    private WalkedPaths.Trail trail;
    private WalkedPaths.Route way = WalkedPaths.Route.NONE;
    private boolean wayWalls;
    private List<Shape> drawn = List.of();
    private ValuePublisher<Long> known, distance;
    private ValuePublisher<String> next, commissions, missing;
    private ValuePublisher<VeinCard> card;
    private VeinCard previous;
    private String area;
    private TargetBlock last;
    private String saved;
    private long nextSave;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        triggers = context.service(Triggers.class);
        waypoints = context.service(Waypoints.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        path = context.own(context.service(WorldShapes.class).add(List.of()));
        trail = context.service(WalkedPaths.class).trail();
        values = context.service(Values.class);
        known = context.own(values.publish(KNOWN));
        distance = context.own(values.publish(DISTANCE));
        next = context.own(values.publish(NEXT));
        commissions = context.own(values.publish(WANTED));
        missing = context.own(values.publish(MISSING));
        card = context.own(values.publish(CARD));
        saved = settings.get(LEARNED);
        book.load(saved);
        context.own((Subscription) this::save);
        context.own(settings.onChange(LEARNED, text -> {
            if (text.equals(saved)) return;
            saved = text;
            book.load(text);
            resetVisit();
        }));
        for (Setting<?> option : List.of(MARKERS, LABELS, THROUGH_WALLS, SHOW, MAX, RANGE, RECENT_SECONDS, HUD, LEARN)) {
            context.own(settings.onChange(option, ignored -> refresh()));
        }
        context.own(values.observe(SkyblockValues.SERVER, ignored -> resetVisit()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> location()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> location()));
        context.own(waypoints.onChange(this::refresh));
        MiningTab.watch(context, "Commissions", widget -> {
            var asked = new LinkedHashSet<Gem.Type>();
            for (var job : CommissionTargets.open(widget.map(TabWidget::lines).orElse(List.of()))) {
                String name = CommissionPlaces.gem(job.commission()).orElse("");
                for (Gem.Type gem : Gem.Type.values()) if (gem.label().equals(name)) asked.add(gem);
            }
            // Progress alone changes nothing here, and the veins are looked at twice a second anyway.
            if (List.copyOf(asked).equals(List.copyOf(wanted))) return;
            wanted.clear();
            wanted.addAll(asked);
            refresh();
        });
        context.on(BlockBroken.class, event -> {
            if (area != null) player.feet().ifPresent(p -> observe(event.block(), event.position(), p, true));
        });
        context.scheduler().every(4, this::sample);
        context.scheduler().every(10, () -> {
            if (area != null) refresh();
            if (book.changed() && clock.millis() >= nextSave) save();
        });
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Gem veins")
                .show(Show.WHEN_ACTIVE).activity(NEXT, KNOWN).rows(2)
                .happening(r -> !r.get(WANTED).orElse("").isEmpty())
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 214))
                .content(r -> r.get(CARD).map(VeinCard::render).orElse(Element.EMPTY))
                .preview(CARD, VeinCard.PREVIEW).build()));
        location();
    }

    private void location() {
        String name = values.get(SkyblockValues.AREA).orElse("");
        area = MiningTab.DWARVEN_MINES.equals(values.get(SkyblockValues.ISLAND).orElse(""))
                && MiningPatterns.GLACITE.compiled().matcher(name).matches() ? name : null;
        last = null;
        refresh();
    }

    private void resetVisit() {
        mining.clear();
        arrived.clear();
        last = null;
        refresh();
    }

    private void save() {
        if (!book.changed()) return;
        saved = book.save();
        nextSave = clock.millis() + 10_000;
        settings.set(LEARNED, saved);
    }

    private void sample() {
        if (area == null || !settings.get(LEARN) || !player.targetAvailable()) return;
        Vec3 feet = player.feet().orElse(null);
        if (feet == null) return;
        TargetBlock target = player.target().orElse(null);
        if (Objects.equals(last, target)) return;
        last = target;
        if (target != null) observe(target.block(), target.position(), feet, false);
    }

    private void observe(String id, Vec3 block, Vec3 feet, boolean broken) {
        Gem.Type gem = BlockTable.lookup(id, MiningTab.DWARVEN_MINES, area).flatMap(BlockTable.Row::gem).orElse(null);
        if (gem == null) return;
        if (!settings.get(LEARN)) {
            for (GemVein v : book.known()) {
                if (v.gem() == gem && block.x() >= v.minX() && block.x() <= v.maxX()
                        && block.y() >= v.minY() && block.y() <= v.maxY()
                        && block.z() >= v.minZ() && block.z() <= v.maxZ()) {
                    recordBreak(v.anchor());
                    break;
                }
            }
            return;
        }
        var result = book.see(gem, block, feet.add(0, 1.62, 0), broken);
        if (result == null) return;
        Vec3 anchor = result.vein().anchor();
        for (Vec3 old : result.merged()) {
            if (old.equals(anchor)) continue;
            if (arrived.remove(old)) arrived.add(anchor);
            Mining prior = mining.remove(old);
            if (prior != null) mining.merge(anchor, prior, Mining::combine);
        }
        if (broken) recordBreak(anchor);
        if (result.learned()) {
            triggers.fire(Id.of("mining.tunnel_gem_learned"), Map.of("gem", gem.label(),
                    "x", Math.round(anchor.x()), "y", Math.round(anchor.y()), "z", Math.round(anchor.z()),
                    "known", (long) book.known().size()));
        }
    }

    private static final class Mining {
        int breaks;
        long lastBreak;
        boolean left;

        Mining combine(Mining other) {
            breaks += other.breaks;
            if (other.lastBreak > lastBreak) {
                lastBreak = other.lastBreak;
                left = other.left;
            }
            return this;
        }
    }

    private void recordBreak(Vec3 anchor) {
        Mining state = mining.computeIfAbsent(anchor, ignored -> new Mining());
        if (state.left) state.breaks = 0;
        state.breaks++;
        state.lastBreak = clock.millis();
        state.left = false;
    }

    private Map<Vec3, Long> ages(Vec3 feet) {
        Map<Vec3, Long> ages = new HashMap<>();
        long now = clock.millis();
        mining.forEach((anchor, state) -> {
            if (anchor.distanceTo(feet) > 8) state.left = true;
            long age = (now - state.lastBreak) / 1000;
            if (state.left && state.breaks >= 5 && age < settings.get(RECENT_SECONDS)) ages.put(anchor, age);
        });
        return ages;
    }

    private void refresh() {
        Vec3 feet = area == null ? null : player.feet().orElse(null);
        if (feet == null) {
            known.clear();
            commissions.clear();
            missing.clear();
            updateNext(null, null);
            publish(null);
            display(List.of());
            lead(null, null);
            return;
        }
        var ages = ages(feet);
        var ranked = VeinPicks.pick(book.known(), feet, wanted, ages.keySet(), Double.MAX_VALUE, VeinBook.LIMIT);
        var gaps = wanted.stream().filter(g -> ranked.stream().noneMatch(v -> v.gem() == g)).toList();
        known.set((long) ranked.size());
        commissions.set(names(wanted));
        missing.set(names(gaps));
        boolean onlyWanted = settings.get(SHOW).equals("commission");
        long range = settings.get(RANGE);
        var picks = ranked.stream().filter(v -> !onlyWanted || wanted.contains(v.gem()))
                .filter(v -> v.distance(feet) <= range).limit(settings.get(MAX)).toList();
        updateNext(picks.isEmpty() ? null : picks.getFirst(), feet);
        draw(picks);
        lead(picks.isEmpty() ? null : picks.getFirst(), feet);
        publish(settings.get(HUD) && (!ranked.isEmpty() || !wanted.isEmpty())
                ? VeinCard.make(ranked, wanted, gaps, ages, feet, player.look()) : null);
    }

    private static String names(Collection<Gem.Type> gems) {
        return gems.stream().map(Gem.Type::label).collect(Collectors.joining(", "));
    }

    private void updateNext(GemVein first, Vec3 feet) {
        if (feet != null) arrived.removeIf(p -> p.distanceTo(feet) > 12);
        if (first == null) {
            next.clear();
            distance.clear();
            return;
        }
        next.set(first.gem().label());
        distance.set(Math.round(first.distance(feet)));
        if (first.distance(feet) <= 6 && arrived.add(first.anchor())) {
            triggers.fire(Id.of("mining.tunnel_gem_arrived"), Map.of("gem", first.gem().label(),
                    "wanted", wanted.contains(first.gem())));
        }
    }

    private void publish(VeinCard current) {
        if (Objects.equals(previous, current)) return;
        previous = current;
        if (current == null) card.clear();
        else card.set(current);
    }

    private void draw(List<GemVein> picks) {
        if (!settings.get(MARKERS)) {
            display(List.of());
            return;
        }
        List<Shape> marks = new ArrayList<>();
        boolean walls = settings.get(THROUGH_WALLS);
        var points = waypoints.on(MiningTab.DWARVEN_MINES);
        for (GemVein v : picks) {
            if (points.stream().anyMatch(w -> v.distance(w.center()) <= 8)) continue;
            int color = rgb(v.gem()) | (wanted.contains(v.gem()) ? 0xff000000 : 0x88000000);
            marks.add(new Shape.Outline(v.box().grow(.05), color, false, walls));
            if (settings.get(LABELS)) {
                marks.add(new Shape.Label(v.anchor().add(0, .6, 0), v.gem().label(), color, walls, true));
            }
        }
        display(marks);
    }

    /** The walked way to the first vein a commission asks for, unless the commission route already leads somewhere. */
    private void lead(GemVein first, Vec3 feet) {
        boolean wants = first != null && wanted.contains(first.gem()) && settings.get(MARKERS) && first.distance(feet) > 6
                && !values.get(CommissionRoute.LEADS).orElse(false)
                && waypoints.on(MiningTab.DWARVEN_MINES).stream().noneMatch(w -> first.distance(w.center()) <= 8);
        var next = wants ? trail.to(feet, first.anchor()) : WalkedPaths.Route.NONE;
        boolean walls = settings.get(THROUGH_WALLS);
        if (next == way && walls == wayWalls) return;
        way = next;
        wayWalls = walls;
        path.set(next.isEmpty() ? List.of() : next.lines(rgb(first.gem()) | 0xff000000, walls));
    }

    private void display(List<Shape> marks) {
        if (drawn.equals(marks)) return;
        drawn = List.copyOf(marks);
        shapes.set(drawn);
    }

    static int rgb(Gem.Type gem) {
        return switch (gem) {
            case ONYX -> 0xd5c7ed;
            case PERIDOT -> 0x99f26a;
            case AQUAMARINE -> 0x52dbff;
            case CITRINE -> 0xffbd61;
            case JADE -> 0x49ecad;
            case RUBY -> 0xff6079;
            case SAPPHIRE -> 0x739dff;
            case AMBER -> 0xff9047;
            case TOPAZ -> 0xffea51;
            case AMETHYST -> 0xca82ff;
            case JASPER -> 0xff84da;
            case OPAL -> 0xf1fdff;
        };
    }
}
