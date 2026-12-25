package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.garden.PlotBook.PlotInfo;
import io.github.maltenn.skyblockultimate.features.garden.PlotBook.Side;
import io.github.maltenn.skyblockultimate.features.garden.PlotBook.Standing;
import io.github.maltenn.skyblockultimate.features.garden.PlotBook.State;
import io.github.maltenn.skyblockultimate.features.garden.PlotGrid.Cell;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class PlotShapes {
    record View(String borders, long edgeBlocks, long height, String labels, boolean details,
                boolean neighbour, boolean throughWalls, int color, int edgeColor, int lockedColor, boolean buildLimit) {
        View(String borders, long edgeBlocks, long height, String labels, boolean details, boolean neighbour,
                boolean throughWalls, int color, int edgeColor, int lockedColor) {
            this(borders, edgeBlocks, height, labels, details, neighbour, throughWalls, color, edgeColor, lockedColor,
                    false);
        }
    }

    /** Source: SkyHanni GardenPlotApi.renderPlot, 11 blocks above the lowest Garden block. Not measured by us. */
    static final int BUILD_LIMIT = 11;
    static final int LIMIT_COLOR = 0xFFFF5555;

    private static final List<Cell> CELLS = PlotGrid.cells();
    private static final Side[] SIDES = Side.values();
    private static final double HALF_WIDTH = 0.025;

    private PlotShapes() {}

    private static int step(Side side, Box box, double x, double z, long range) {
        double distance = side.distance(box, x, z);
        if (distance > range) return 0;
        // At maximum range the two opposite walls can tie. Prefer north and west as in Side.nearest.
        if (distance == PlotGrid.SIZE / 2 && (side == Side.SOUTH || side == Side.EAST)) return 0;
        return Math.min(4, 1 + (int) ((range - distance) * 4 / range));
    }

    private static long anchor(Side side, double x, double z) {
        return Math.round((side == Side.NORTH || side == Side.SOUTH ? x : z) / 4) * 4;
    }

    // Four base-five digits for wall intensities, preceded by the label's side and snapped coordinate.
    // Cell, book and view changes invalidate this key separately.
    static long wallKey(Standing here, Box bounds, View view, double x, double z) {
        if (view.borders.equals("off") || here.side().distance(bounds, x, z) > view.edgeBlocks) return 0;
        long key = view.neighbour && here.across().isPresent()
                ? anchor(here.side(), x, z) * 4 + here.side().ordinal() : 0;
        for (Side side : SIDES) key = key * 5 + step(side, bounds, x, z, view.edgeBlocks);
        return key;
    }

    /** The build limit is told from the plot's own lines by its colour alone. */
    static List<Shape.Label> words(Optional<Standing> standing, View view, double floor) {
        if (standing.isEmpty() || !view.buildLimit || !(view.borders.equals("current") || view.borders.equals("all"))) return List.of();
        return List.of(new Shape.Label(PlotGrid.bounds(standing.get().cell(), floor + BUILD_LIMIT, 0).center(), "Build limit",
                LIMIT_COLOR, false, false));
    }

    static List<Shape> draw(PlotBook book, Optional<Standing> standing, View view, double floor, double x, double z) {
        Cell current = standing.map(Standing::cell).orElse(null);
        List<Shape> shapes = new ArrayList<>();
        if (!view.labels.equals("off") || view.borders.equals("current") || view.borders.equals("all")) {
            for (Cell cell : CELLS) {
                boolean here = cell.equals(current);
                boolean outline = view.borders.equals("all") || here && view.borders.equals("current");
                boolean label = switch (view.labels) {
                    case "all" -> true;
                    case "current" -> here;
                    case "nearby" -> current != null && Math.abs(cell.col() - current.col()) <= 1
                            && Math.abs(cell.row() - current.row()) <= 1;
                    default -> false;
                };
                if (!outline && !label) continue;
                var info = book.info(cell);
                boolean through = !here && view.throughWalls;
                int color = info.state() == State.LOCKED ? view.lockedColor : view.color;
                if (outline) shapes.add(new Shape.Outline(PlotGrid.bounds(cell, floor, view.height),
                        view.borders.equals("current") ? view.color : color, false, through));
                if (label) shapes.add(new Shape.Label(PlotGrid.bounds(cell, floor + 4, 0).center(),
                        title(info, view.details), color, through, !here));
            }
        }
        if (view.buildLimit && current != null && (view.borders.equals("current") || view.borders.equals("all"))) {
            shapes.add(new Shape.Outline(PlotGrid.bounds(current, floor + BUILD_LIMIT, 0), LIMIT_COLOR, false, false));
        }
        if (standing.isPresent() && !view.borders.equals("off")) {
            Standing here = standing.get();
            Box box = PlotGrid.bounds(current, floor, view.height);
            for (Side side : SIDES) {
                int level = step(side, box, x, z, view.edgeBlocks);
                if (level == 0) continue;
                Box wall = wall(box, side);
                int alpha = (view.edgeColor >>> 24) * level / 4;
                shapes.add(new Shape.Outline(wall, (alpha << 24) | (view.edgeColor & 0xffffff), true, false));
                shapes.add(new Shape.Outline(wall, view.edgeColor, false, false));
                if (view.neighbour && side == here.side() && here.across().isPresent()) {
                    Cell other = side.neighbour(current);
                    String text = PlotGrid.number(other).map(n -> {
                        PlotInfo next = book.info(other);
                        return next.number() + " · " + next.name();
                    }).orElse("Barn");
                    double along = anchor(side, x, z);
                    Vec3 point = side == Side.NORTH || side == Side.SOUTH
                            ? new Vec3(along, floor + 3, wall.center().z())
                            : new Vec3(wall.center().x(), floor + 3, along);
                    shapes.add(new Shape.Label(point, text, view.edgeColor, false, false));
                }
            }
        }
        return List.copyOf(shapes);
    }

    private static Box wall(Box box, Side side) {
        var low = box.min();
        var high = box.max();
        if (side == Side.NORTH || side == Side.SOUTH) {
            double z = side == Side.NORTH ? low.z() : high.z();
            return new Box(new Vec3(low.x(), low.y(), z - HALF_WIDTH), new Vec3(high.x(), high.y(), z + HALF_WIDTH));
        }
        double x = side == Side.WEST ? low.x() : high.x();
        return new Box(new Vec3(x - HALF_WIDTH, low.y(), low.z()), new Vec3(x + HALF_WIDTH, high.y(), high.z()));
    }

    private static String title(PlotInfo info, boolean details) {
        String text = "Plot " + info.number();
        if (!details) return text;
        if (!info.name().equals(info.number())) text += " · " + info.name();
        if (info.preset().isPresent()) text += " · " + info.preset().get();
        return text + switch (info.state()) {
            case LOCKED -> " · locked";
            case GREENHOUSE -> " · greenhouse";
            default -> "";
        };
    }
}
