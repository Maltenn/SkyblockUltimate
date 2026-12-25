package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Visible reach for BUILDERS_WAND (Skysoft items.json and Skyblocker BuildersWandPreview.java).
 * The same-state, air-only model and 241 block limit come from Skyblocker
 * BuildersWandPreview.java (LGPL-3.0-or-later) and await a live check.
 * BUILDERS_RULER (NotEnoughUpdates-REPO items/BUILDERS_RULER.json) works on a line in one Garden plot,
 * modelled on the same Skyblocker file. BLOCK_ZAPPER takes up to 164 connected blocks of one type and refuses some
 * (Minecraft Wiki "Block Zapper", revision 898911, in docs/game/guides/private-island.md). What the player cannot see is never marked, only said to be possible.
 */
@RegisterFeature(id = "items.wand_preview", islands = {"dynamic", "private_island", "garden"})
public final class WandPreview implements Feature {
    static final int MAX_BLOCKS = 241;
    static final int MAX_ZAP = 164;
    static final int REREAD_TICKS = 4;
    /** Garden plots are this wide, with the Barn's centred on 0 (Skyblocker BuildersWandPreview.java). */
    static final int PLOT = 96;
    private static final Set<String> UNZAPPED = Set.of("wheat", "carrots", "potatoes", "nether_wart", "sugar_cane", "cactus", "cocoa",
            "pumpkin", "carved_pumpkin", "pumpkin_stem", "attached_pumpkin_stem", "melon", "melon_stem", "attached_melon_stem",
            "red_mushroom", "brown_mushroom");
    private static final String ID = "items.wand_preview";
    public static final Setting<Boolean> BOXES = Setting.toggle(ID + ".boxes", true);
    public static final Setting<Boolean> TEXTURE = Setting.toggle(ID + ".texture", true);
    public static final Setting<Boolean> COUNT = Setting.toggle(ID + ".count", true);
    public static final Setting<Boolean> RULER = Setting.toggle(ID + ".ruler", true);
    public static final Setting<Boolean> ZAPPER = Setting.toggle(ID + ".zapper", true);
    public static final Setting<Long> OPACITY = Setting.wholeNumber(ID + ".opacity", 35, 10, 80);
    public static final Setting<Long> TEXTURE_OPACITY = Setting.wholeNumber(ID + ".texture_opacity", 60, 10, 100).onlyIf(TEXTURE);
    public static final ValueKey<Long> BLOCKS = ValueKey.of(ID + "_blocks", Long.class);
    public static final ValueKey<String> BLOCK = ValueKey.of(ID + "_block", String.class);
    public static final ValueKey<Boolean> PARTIAL = ValueKey.of(ID + "_partial", Boolean.class);
    /** True while cover hides part of it, so the count is the least there is. */
    public static final ValueKey<Boolean> COVERED = ValueKey.of(ID + "_covered", Boolean.class);
    public static final Id USED = Id.of("items.wand_used");

    private Values values;
    private Settings settings;
    private VisibleBlocks world;
    private PlayerPosition player;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> blocks;
    private ValuePublisher<String> block;
    private ValuePublisher<Boolean> partial;
    private ValuePublisher<Boolean> covered;
    private boolean held, ruler, zapper, collect;
    private Vec3 target;
    private int remaining;
    private FacePlane plane;
    private List<Shape> drawn = List.of();

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        world = context.service(VisibleBlocks.class);
        player = context.service(PlayerPosition.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.meaning(0xFF5555, Tone.DANGER);
        blocks = context.own(values.publish(BLOCKS));
        block = context.own(values.publish(BLOCK));
        partial = context.own(values.publish(PARTIAL));
        covered = context.own(values.publish(COVERED));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> clear()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            clear();
            checkHand();
        }));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> checkHand()));
        for (Setting<?> setting : List.of(BOXES, TEXTURE, COUNT, OPACITY, TEXTURE_OPACITY)) {
            context.own(settings.onChange(setting, ignored -> draw()));
        }
        context.own(settings.onChange(RULER, ignored -> checkHand()));
        context.own(settings.onChange(ZAPPER, ignored -> checkHand()));
        var triggers = context.service(Triggers.class);
        context.on(BlockUsed.class, use -> {
            if (!held) return;
            remaining = 0;
            if (!world.available()) clear();
            if (!drawn.isEmpty() && plane.target().equals(use.position())) {
                triggers.fire(USED, Map.of("blocks", plane.partial() ? -1L : (long) plane.cells().size(),
                        "block", plane.block()));
            }
        });
        checkHand();
        context.scheduler().every(1, this::tick);
    }

    private void checkHand() {
        var item = values.get(SkyblockValues.HELD_ITEM).orElse(null);
        boolean was = ruler, zapped = zapper;
        ruler = item != null && "BUILDERS_RULER".equals(item.id()) && settings.get(RULER)
                && "garden".equals(values.get(SkyblockValues.ISLAND).orElse(""));
        zapper = item != null && "BLOCK_ZAPPER".equals(item.id()) && settings.get(ZAPPER);
        held = ruler || zapper || item != null && "BUILDERS_WAND".equals(item.id());
        if (!held || was != ruler || zapped != zapper) clear();
    }

    private void tick() {
        if (!held) return;
        var hit = world.available() ? player.target().orElse(null) : null;
        if (hit == null) {
            clear();
            return;
        }
        if (hit.position().equals(target) && --remaining > 0) return;
        target = hit.position();
        remaining = REREAD_TICKS;
        boolean collecting = false;
        FacePlane next;
        if (ruler) {
            var line = world.line(PLOT).orElse(null);
            collecting = line != null && line.collect();
            next = line == null ? null : inPlot(line);
        } else if (zapper) {
            collecting = true;
            next = !zaps(hit.block()) ? null : hit.block().endsWith("terracotta") ? world.cluster(1).map(WandPreview::alone).orElse(null)
                    : world.cluster(MAX_ZAP).orElse(null);
        } else {
            next = world.facePlane(MAX_BLOCKS).orElse(null);
        }
        if (!world.available()) {
            clear();
        } else if (!Objects.equals(next, plane) || collecting != collect) {
            collect = collecting;
            plane = next;
            draw();
        }
    }

    /** Not chests, crops or prismarine. Placed by a player or not, minions included, is nothing the client can know. */
    static boolean zaps(String block) {
        String name = block.substring(block.indexOf(':') + 1);
        return !name.endsWith("chest") && !name.contains("prismarine") && !UNZAPPED.contains(name);
    }

    /** Terracotta goes one block at a time, so more of it around says nothing. */
    private static FacePlane alone(FacePlane found) {
        return new FacePlane(found.block(), found.target(), found.side(), found.cells(), false, false, found.shape());
    }

    /** The ruler stops at the plot's border. What lies beyond it is then no longer a question. */
    static FacePlane inPlot(BlockLine line) {
        Vec3 first = line.cells().getFirst();
        var cells = line.cells().stream().takeWhile(p -> plot(p.x()) == plot(first.x()) && plot(p.z()) == plot(first.z()))
                .toList();
        Vec3 last = cells.getLast();
        Vec3 step = cells.size() < 2 ? new Vec3(0, 0, 0) : new Vec3(last.x() - cells.get(cells.size() - 2).x(), 0,
                last.z() - cells.get(cells.size() - 2).z());
        boolean ends = cells.size() < line.cells().size() || plot(last.x() + step.x()) != plot(last.x())
                || plot(last.z() + step.z()) != plot(last.z());
        // What the ruler places is up to the player's blocks, so only collecting knows a shape.
        return new FacePlane(line.block(), line.target(), line.side(), cells, false, line.covered() && !ends,
                line.collect() ? line.shape() : List.of());
    }

    private static int plot(double at) {
        return Math.floorDiv((int) at + PLOT / 2, PLOT);
    }

    private void clear() {
        target = null;
        if (plane == null) return;
        plane = null;
        draw();
    }

    private void draw() {
        var marks = plane == null ? List.<Shape>of() : WandPreviewView.draw(plane, collect,
                settings.get(BOXES), settings.get(TEXTURE) ? settings.get(TEXTURE_OPACITY) : 0, settings.get(COUNT) && !zapper, settings.get(OPACITY));
        if (zapper && plane != null && settings.get(COUNT)) marks = WandPreviewView.zapCount(marks, plane);
        boolean shown = !marks.isEmpty();
        if (!marks.equals(drawn)) {
            drawn = marks;
            shapes.set(marks, collect && shown ? List.of(WandPreviewView.takes(plane)) : List.of());
        }
        publish(BLOCKS, blocks, shown && !plane.partial() ? (long) plane.cells().size() : null);
        publish(BLOCK, block, shown ? plane.block() : null);
        publish(COVERED, covered, shown && plane.covered() ? Boolean.TRUE : null);
        publish(PARTIAL, partial, shown && plane.partial() ? Boolean.TRUE : null);
    }

    private <T> void publish(ValueKey<T> key, ValuePublisher<T> publisher, T value) {
        if (Objects.equals(values.get(key).orElse(null), value)) return;
        if (value == null) publisher.clear();
        else publisher.set(value);
    }
}
