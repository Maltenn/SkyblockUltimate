package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.HollowsGrid.SIDE;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import java.util.Arrays;

/** The Hollows map with the player's heading at the top. Wide enough that no corner is cut off. */
final class TurnedGrid {
    static final int WIDTH = 46;

    private TurnedGrid() {}

    static Element.Flow render(HollowsMapModel model) {
        int[] source = cells(model);
        int player = place(model.player(), model.turn());
        return MapGrid.render(WIDTH, WIDTH, size(model), i -> source[i] < 0 ? MapGrid.CLEAR
                : i == player ? model.color(model.player()) : model.ground(source[i]));
    }

    /** One step smaller than the still map, so the card stays about as large. */
    static int size(HollowsMapModel model) { return Math.max(2, model.size() - 1); }

    /** The map cell each drawn cell shows, or -1 beside the map. */
    static int[] cells(HollowsMapModel model) {
        double h = Math.toRadians(model.turn() * 360.0 / HollowsMapModel.STEPS);
        double sin = Math.sin(h), cos = Math.cos(h);
        int[] source = new int[WIDTH * WIDTH];
        Arrays.fill(source, -1);
        for (int i = 0; i < source.length; i++) {
            double x = i % WIDTH + .5 - WIDTH / 2.0, y = i / WIDTH + .5 - WIDTH / 2.0;
            int col = (int) Math.floor(cos * x - sin * y + SIDE / 2.0);
            int row = (int) Math.floor(sin * x + cos * y + SIDE / 2.0);
            if (col >= 0 && col < SIDE && row >= 0 && row < SIDE) source[i] = row * SIDE + col;
        }
        // Turning can skip a single cell. Those that matter are always there.
        for (var pin : model.pins()) source[place(pin.start(), model.turn())] = pin.start();
        if (model.compass() >= 0) source[place(model.compass(), model.turn())] = model.compass();
        source[place(model.player(), model.turn())] = model.player();
        return source;
    }

    /** Where a map cell is drawn. */
    static int place(int cell, int turn) {
        double h = Math.toRadians(turn * 360.0 / HollowsMapModel.STEPS);
        double x = cell % SIDE + .5 - SIDE / 2.0, y = cell / SIDE + .5 - SIDE / 2.0;
        int col = (int) Math.floor(Math.cos(h) * x + Math.sin(h) * y + WIDTH / 2.0);
        int row = (int) Math.floor(-Math.sin(h) * x + Math.cos(h) * y + WIDTH / 2.0);
        return Math.clamp(row, 0, WIDTH - 1) * WIDTH + Math.clamp(col, 0, WIDTH - 1);
    }
}
