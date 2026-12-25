package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.nio.IntBuffer;
import java.util.*;

import static io.github.maltenn.skyblockultimate.features.dungeons.WaterBoardSolver.*;

final class WaterMarks {
    private final WorldShapes.Handle path, labels;
    private final VisibleBlocks visible;
    private final Settings settings;

    // Cells are immutable after read. Block events mutate wet and extended in place.
    private record Flow(IntBuffer cells, BitSet inverse, BitSet wet, int extended) {}
    private record Preview(Flow flow, int aimed,
                           boolean path, String accent, String muted) {}
    private record Order(WaterPlanner.Plan plan, int step, int elapsed, List<Integer> positions,
                         String accent, String muted) {}
    private Preview preview;
    private BitSet baseline, alternate;
    private Order order;
    private String hint = "";
    int simulations;

    String hint() { return hint; }

    WaterMarks(FeatureContext context) {
        var shapes = context.service(WorldShapes.class);
        path = context.own(shapes.add(List.of()));
        labels = context.own(shapes.add(List.of()));
        visible = context.service(VisibleBlocks.class);
        settings = context.service(Settings.class);
    }

    void clear() {
        preview = null;
        baseline = alternate = null;
        order = null;
        hint = "";
        path.set(List.of());
        labels.set(List.of());
    }

    private static Box box(Vec3 p) { return new Box(p, p.add(1, 1, 1)); }

    private int accent() { return ColorCode.of(settings.get(COLOR_NEXT), COLOR_NEXT); }
    private int muted() { return ColorCode.of(settings.get(COLOR_LATER), COLOR_LATER); }

    void order(WaterFrame frame, List<Integer> positions, WaterPlanner.Plan plan, int step, int elapsed) {
        var key = settings.get(MARKS) && plan != null
                ? new Order(plan, step, elapsed, List.copyOf(positions), settings.get(COLOR_NEXT), settings.get(COLOR_LATER))
                : null;
        if (Objects.equals(order, key)) return;
        order = key;
        var shapes = new ArrayList<Shape>();
        if (key != null) {
            // One label per position, even when a lever will be used twice.
            int seen = 0;
            for (int i = step; i < plan.moves().size(); i++) {
                var move = plan.moves().get(i);
                if ((seen & (1 << move.type())) != 0) continue;
                seen |= 1 << move.type();
                var p = frame.lever(positions.get(move.type()));
                int color = i == step ? accent() : muted();
                if (i <= step + 1) shapes.add(new Shape.Outline(box(p), color, false, false));
                var text = new StringBuilder().append(i + 1).append(' ').append(WaterFrame.NAMES.get(move.type()));
                for (int j = i; j < plan.moves().size(); j++) {
                    var use = plan.moves().get(j);
                    if (use.type() == move.type()) text.append(' ').append(when(use.tick() - elapsed));
                }
                shapes.add(new Shape.Label(p.add(.5, 1.1, .5), text.toString(), color, false, false));
            }
        }
        labels.set(shapes);
    }

    private int aim(WaterFrame frame, WaterBoard board, List<Integer> positions) {
        var target = visible.aimed(0, 24).orElse(null);
        if (target == null) return -1;
        int lever = frame.lever(target.position());
        if (lever >= 0) return positions.indexOf(lever);
        int index = frame.index(target.position());
        return index < 0 ? -1 : board.cells[index % WaterBoard.SIZE];
    }

    void preview(WaterFrame frame, WaterBoard board, List<Integer> positions) {
        int type = settings.get(PREVIEW) ? aim(frame, board, positions) : -1;
        if (type < 0) type = -1;
        var flow = new Flow(IntBuffer.wrap(board.cells), board.inverse, (BitSet) board.wet.clone(), board.extended);
        var key = new Preview(flow,
                type, settings.get(PATH), settings.get(COLOR_NEXT), settings.get(COLOR_LATER));
        if (key.equals(preview)) return;
        if (preview == null || !flow.equals(preview.flow())) baseline = alternate = null;
        else if (type != preview.aimed()) alternate = null;
        preview = key;
        hint = "";
        var shapes = new ArrayList<Shape>();
        if (key.path()) {
            if (baseline == null) baseline = trace(board, -1);
            lines(frame, baseline, muted(), shapes);
        }
        if (type >= 0) {
            if (alternate == null) alternate = trace(board, type);
            var cells = alternate;
            lines(frame, cells, accent(), shapes);
            int reached = cells.get(0, WaterBoard.WIDTH).cardinality();
            if (reached > 0) {
                hint = WaterFrame.NAMES.get(type) + " reaches " + reached + (reached == 1 ? " outlet" : " outlets");
            } else if (type == WaterFrame.SOURCE && board.wet.get(WaterBoard.ENTRY) && cells.isEmpty()) {
                hint = "Water drains";
            }
            for (int i = 0; i < WaterBoard.SIZE; i++) {
                if (board.cells[i] != type) continue;
                boolean extend = !board.front(i);
                shapes.add(new Shape.Outline(box(frame.cell(i, 0)), extend ? accent() : muted(), extend, false));
            }
        }
        path.set(shapes);
    }

    private static Vec3 face(WaterFrame frame, int index) {
        return frame.cell(index, 0).add(.5 - frame.dx() * .52, .5, .5 - frame.dz() * .52);
    }

    private BitSet trace(WaterBoard board, int type) {
        simulations++;
        var sim = new WaterSim(board, 0);
        if (type >= 0) sim.flip(type);
        if (!sim.source && type != WaterFrame.SOURCE) sim.startWater();
        while (!sim.settled() && sim.tick < 480) sim.pulse();
        return sim.wet();
    }

    private static void lines(WaterFrame frame, BitSet cells, int color, List<Shape> shapes) {
        for (int i = cells.nextSetBit(0); i >= 0; i = cells.nextSetBit(i + 1)) {
            Vec3 p = face(frame, i);
            if (i % 19 != 18 && cells.get(i + 1)) shapes.add(new Shape.Line(p, face(frame, i + 1), color, false));
            if (cells.get(i + 19)) shapes.add(new Shape.Line(p, face(frame, i + 19), color, false));
        }
    }
}
