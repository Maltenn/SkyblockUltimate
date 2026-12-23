package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

@RegisterFeature(id = "combat.atoms", islands = {"crimson_isle"})
public final class Atoms implements Feature {
    private static final String PREFIX = "combat.atoms.";
    public static final Setting<Boolean> TOOL_ONLY = Setting.toggle(PREFIX + "tool_only", true);
    public static final Setting<Boolean> EXE = Setting.toggle(PREFIX + "exe", true);
    public static final Setting<Boolean> WAI = Setting.toggle(PREFIX + "wai", true);
    public static final Setting<Boolean> ZEE = Setting.toggle(PREFIX + "zee", true);
    public static final Setting<Boolean> LABELS = Setting.toggle(PREFIX + "labels", true);
    public static final Setting<Boolean> GIVES = Setting.toggle(PREFIX + "labels_gives", true).more();
    public static final Setting<Boolean> PAIR = Setting.toggle(PREFIX + "pair", true).more();
    public static final Setting<String> COLOR_EXE = Setting.text(PREFIX + "color_exe", AtomKind.EXE.color);
    public static final Setting<String> COLOR_WAI = Setting.text(PREFIX + "color_wai", AtomKind.WAI.color);
    public static final Setting<String> COLOR_ZEE = Setting.text(PREFIX + "color_zee", AtomKind.ZEE.color);
    static final ValueKey<String> NEAREST = ValueKey.of("combat.atom_nearest", String.class);
    static final ValueKey<Double> DISTANCE = ValueKey.of("combat.atom_distance", Double.class);

    private Settings settings;
    private Values values;
    private Mobs mobs;
    private Scheduler scheduler;
    private InstantSource clock;
    private Subscription need;
    private Subscription grace;
    private WorldShapes.Handle shapes;
    private ValuePublisher<String> nearest;
    private ValuePublisher<Double> distance;
    private List<Shape> drawn = List.of();
    private AtomScan.Pair pair;
    private String held = "";

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        scheduler = context.scheduler();
        clock = context.service(InstantSource.class);
        nearest = context.own(values.publish(NEAREST));
        distance = context.own(values.publish(DISTANCE));
        // Untagged so marker appearance settings cannot override depth testing.
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own(this::stop);
        for (var setting : List.of(EXE, WAI, ZEE, LABELS, GIVES, PAIR, COLOR_EXE, COLOR_WAI, COLOR_ZEE)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> update()));
        }
        context.own(settings.onChange(TOOL_ONLY, ignored -> arm()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> arm()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> arm()));
        context.on(MobsUpdated.class, ignored -> update());
        arm();
    }

    private static boolean tool(String id) {
        return id.equals("ATOMINIZER") || id.equals("CHARMINIZER") || id.endsWith("_LASSO");
    }

    private void arm() {
        if (!"crimson_isle".equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))) {
            stop();
            return;
        }
        boolean wasTool = tool(held);
        held = values.get(SkyblockValues.HELD_ITEM).map(item -> item.id()).orElse("");
        if (!settings.get(TOOL_ONLY) || tool(held)) {
            cancelGrace();
            if (need == null) need = mobs.need();
        } else if (wasTool) {
            long until = clock.millis() + 5000;
            grace = scheduler.every(1, () -> {
                if (clock.millis() >= until) stop();
            });
        } else if (grace == null) {
            stop();
            return;
        }
        update();
    }

    private void cancelGrace() {
        if (grace != null) grace.close();
        grace = null;
    }

    private void stop() {
        cancelGrace();
        held = "";
        if (need != null) need.close();
        need = null;
        show(List.of());
    }

    private void update() {
        if (need == null) return;
        if (mobs.heads().isEmpty() || mobs.player().isEmpty()) {
            if (!drawn.isEmpty()) show(List.of());
            return;
        }
        var kinds = EnumSet.noneOf(AtomKind.class);
        if (settings.get(EXE)) kinds.add(AtomKind.EXE);
        if (settings.get(WAI)) kinds.add(AtomKind.WAI);
        if (settings.get(ZEE)) kinds.add(AtomKind.ZEE);
        show(AtomScan.scan(mobs.heads(), mobs::headBox, mobs.player().orElseThrow(), kinds));
    }

    private void show(List<AtomScan.Atom> atoms) {
        if (!atoms.isEmpty() && atoms.getFirst().distance() <= 6) {
            nearest.set(atoms.getFirst().kind().name);
            distance.set(Math.round(atoms.getFirst().distance() * 10) / 10.0);
        } else {
            nearest.clear();
            distance.clear();
        }
        pair = held.equals("CHARMINIZER") && settings.get(PAIR) ? AtomScan.pair(atoms, pair) : null;
        List<Shape> next = atoms.isEmpty() ? List.of() : draw(atoms);
        if (!next.equals(drawn)) {
            drawn = next;
            shapes.set(next);
        }
    }

    private List<Shape> draw(List<AtomScan.Atom> atoms) {
        var result = new ArrayList<Shape>();
        boolean gives = held.equals("ATOMINIZER") && settings.get(GIVES);
        for (var atom : atoms) {
            var kind = atom.kind();
            int color = color(kind);
            var top = atom.boxes().getFirst();
            for (var box : atom.boxes()) {
                result.add(new Shape.Outline(box.grow(.02), color, false, false));
                if (box.max().y() > top.max().y()) top = box;
            }
            if (settings.get(LABELS)) {
                var center = top.center();
                var above = new Vec3(center.x(), top.max().y() + .35, center.z());
                result.add(new Shape.Label(above, gives ? kind.name + " · " + kind.gives : kind.name,
                        color, false, false));
            }
        }
        if (pair != null) {
            var from = pair.first().center();
            var to = pair.second().center();
            var merged = pair.first().kind().next();
            int color = color(merged);
            result.add(new Shape.Line(from, to, color, false));
            var middle = new Vec3((from.x() + to.x()) / 2, (from.y() + to.y()) / 2, (from.z() + to.z()) / 2);
            result.add(new Shape.Label(middle, merged.name, color, false, false));
        }
        return result;
    }

    private int color(AtomKind kind) {
        String hex = settings.get(switch (kind) {
            case EXE -> COLOR_EXE;
            case WAI -> COLOR_WAI;
            case ZEE -> COLOR_ZEE;
        }).strip();
        if (hex.startsWith("#")) hex = hex.substring(1);
        try {
            if (hex.length() == 6 || hex.length() == 8) return 0xff000000 | Integer.parseUnsignedInt(hex, 16);
        } catch (NumberFormatException ignored) {
            // Keep the default while editing.
        }
        return Integer.parseUnsignedInt(kind.color, 16);
    }
}
