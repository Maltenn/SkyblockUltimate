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
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@RegisterFeature(id = "mining.area_walls", islands = {MiningTab.CRYSTAL_HOLLOWS})
public final class AreaWalls implements Feature {
    private static final String ID = "mining.area_walls";
    public static final Setting<Boolean> LINES = Setting.toggle(ID + ".lines", true);
    public static final Setting<Boolean> FILL = Setting.toggle(ID + ".fill", false);
    public static final Setting<Boolean> LABELS = Setting.toggle(ID + ".labels", true);
    public static final Setting<Boolean> FLOOR = Setting.toggle(ID + ".floor", true).more();
    public static final Setting<Boolean> NUCLEUS = Setting.toggle(ID + ".nucleus", true);
    /** Which zone lies behind which corner, while standing in the Nucleus. */
    public static final Setting<Boolean> NAMES = Setting.toggle(ID + ".names", false);
    public static final Setting<Long> RANGE = Setting.wholeNumber(ID + ".range", 8, 4, 48);
    public static final Setting<Boolean> LEARN = Setting.toggle(ID + ".learn", true).more();
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<String> LEARNED = Setting.text(ID + ".learned", "");

    public static final ValueKey<String> ZONE = ValueKey.of("mining.hollows_zone", String.class);
    public static final ValueKey<String> NEXT = ValueKey.of("mining.hollows_next", String.class);
    public static final ValueKey<Long> DISTANCE = ValueKey.of("mining.hollows_next_distance", Long.class);
    public static final ValueKey<String> SIDE = ValueKey.of("mining.hollows_next_side", String.class);
    public static final ValueKey<String> WANTED = ValueKey.of("mining.hollows_wanted", String.class);
    static final ValueKey<ZoneCard> CARD = ValueKey.of(ID + "_card", ZoneCard.class);

    private final ZoneMap map = new ZoneMap();
    private final ZoneTrail trail = new ZoneTrail();
    private final Set<String> wanted = new LinkedHashSet<>();
    private Settings settings;
    private InstantSource clock;
    private PlayerPosition player;
    private Values values;
    private Triggers triggers;
    private WorldShapes.Handle shapes;
    private ValuePublisher<String> zone, next, side, commissions;
    private ValuePublisher<Long> distance;
    private ValuePublisher<ZoneCard> card;
    private Vec3 feet;
    private HollowsZone confirmed, entered, previous;
    private boolean near;
    private long nextSave, revision;
    private String saved;
    private ZoneLines.Key key;
    private ZoneNames.Key namesKey;
    private List<Shape> drawn = List.of(), lines = List.of(), names = List.of();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        triggers = context.service(Triggers.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        values = context.service(Values.class);
        zone = context.own(values.publish(ZONE));
        next = context.own(values.publish(NEXT));
        distance = context.own(values.publish(DISTANCE));
        side = context.own(values.publish(SIDE));
        commissions = context.own(values.publish(WANTED));
        card = context.own(values.publish(CARD));
        saved = settings.get(LEARNED);
        map.load(saved);
        context.own((Subscription) () -> {
            save();
            clear();
            wanted.clear();
        });
        context.own(settings.onChange(LEARNED, text -> {
            if (text.equals(saved)) return;
            saved = text;
            map.load(text);
            trail.clear();
            confirmed = null;
            refresh();
        }));
        for (Setting<?> option : List.of(LINES, FILL, LABELS, FLOOR, NUCLEUS, NAMES, RANGE, HUD, LEARN)) {
            context.own(settings.onChange(option, ignored -> {
                if (option == LEARN) trail.clear();
                revision++;
                refresh();
            }));
        }
        context.own(values.observe(SkyblockValues.SERVER, ignored -> clear()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> clear()));
        MiningTab.watch(context, "Commissions", widget -> {
            var next = new LinkedHashSet<String>();
            for (var job : CommissionTargets.open(widget.map(TabWidget::lines).orElse(List.of()))) {
                CommissionPlaces.placeFor(job, MiningTab.CRYSTAL_HOLLOWS).ifPresent(next::add);
            }
            // Progress alone changes nothing here, and the player's position is read four ticks later anyway.
            if (List.copyOf(next).equals(List.copyOf(wanted))) return;
            wanted.clear();
            wanted.addAll(next);
            refresh();
        });
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("hud." + ID)
                .show(Show.WHEN_ACTIVE).activity(NEXT, ZONE).rows(1)
                .placement(Placement.below(Id.of("mining.tunnel_gems"), 4))
                .content(r -> r.get(CARD).map(c -> c.render(r.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(CARD, ZoneCard.PREVIEW).build()));
        context.scheduler().every(4, this::sample);
    }

    private void save() {
        if (!map.changed()) return;
        saved = map.save();
        nextSave = clock.millis() + 10_000;
        settings.set(LEARNED, saved);
    }

    private void sample() {
        feet = player.feet().orElse(null);
        if (!ZoneMap.inside(feet)) {
            clear();
            return;
        }
        long now = clock.millis();
        var area = HollowsZone.of(values.get(SkyblockValues.AREA).orElse(""));
        var sample = trail.visit(now, feet, area, values.get(SkyblockValues.SERVER).orElse(""));
        confirmed = null;
        if (sample != null) {
            if (settings.get(LEARN)) map.learn(area, sample.feet(), sample.time());
            // A confirmed name belongs to the earlier position. Never carry it across a seam.
            if (map.zoneAt(sample.feet()) == map.zoneAt(feet)) confirmed = area;
        }
        if (now >= nextSave) save();
        refresh();
    }

    private void clear() {
        trail.clear();
        feet = null;
        confirmed = entered = previous = null;
        near = false;
        zone.clear();
        commissions.clear();
        clearNext();
        card.clear();
        draw(null, null);
    }

    private void clearNext() {
        next.clear();
        side.clear();
        distance.clear();
    }

    private void refresh() {
        if (feet == null) return;
        var here = confirmed == null ? map.zoneAt(feet) : confirmed;
        zone.set(here.label);
        commissions.set(String.join(", ", wanted));
        var all = map.borders(feet, here);
        if (here != entered && (all.isEmpty() || all.getFirst().distance() >= 1)) {
            triggers.fire(Id.of("mining.hollows_zone_entered"),
                    Map.of("zone", here.label, "from", entered == null ? "" : entered.label));
            entered = here;
        }
        if (previous != here) near = false;
        previous = here;
        long range = settings.get(RANGE);
        boolean hidden = here == HollowsZone.NUCLEUS && !settings.get(NUCLEUS);
        var borders = all.stream().filter(b -> !hidden && (!b.horizontal() || settings.get(FLOOR))).toList();
        boolean visible = false;
        if (borders.isEmpty()) {
            clearNext();
            near = false;
        } else {
            var first = borders.getFirst();
            long blocks = (long) first.distance();
            next.set(first.zone().label);
            side.set(first.side());
            distance.set(blocks);
            long limit = first.horizontal() ? Math.min(12, range) : range;
            visible = first.distance() <= limit;
            if (first.distance() > limit + 2) near = false;
            if (!near && visible) {
                near = true;
                triggers.fire(Id.of("mining.hollows_border_near"),
                        Map.of("zone", first.zone().label, "side", first.side(), "blocks", blocks));
            }
        }
        if (settings.get(HUD) && !hidden) {
            card.set(ZoneCard.make(here, borders, feet, player.look(), wanted, map.sides(), visible));
        } else card.clear();
        draw(settings.get(LINES) ? ZoneLines.key(feet, here, map.version(), revision, borders, range) : null,
                here == HollowsZone.NUCLEUS && settings.get(NAMES) ? ZoneNames.key(feet, map.version()) : null);
    }

    private void draw(ZoneLines.Key nextKey, ZoneNames.Key nextNames) {
        if (Objects.equals(key, nextKey) && Objects.equals(namesKey, nextNames)) return;
        if (!Objects.equals(key, nextKey)) {
            key = nextKey;
            lines = key == null ? List.of() : ZoneLines.draw(key, settings.get(LABELS), settings.get(FILL));
        }
        if (!Objects.equals(namesKey, nextNames)) {
            namesKey = nextNames;
            names = namesKey == null ? List.of() : ZoneNames.draw(namesKey, map);
        }
        var marks = new ArrayList<Shape>(lines);
        marks.addAll(names);
        if (drawn.equals(marks)) return;
        drawn = List.copyOf(marks);
        shapes.set(drawn);
    }
}
