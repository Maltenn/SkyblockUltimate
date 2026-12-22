package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

/** Row zero is the bottom of the board. Bits 0..5 select switches, bits 0..4 gates. */
final class WaterBoard {
    static final int WIDTH = 19, SIZE = WIDTH * 24, ENTRY = 20 * WIDTH + 9;
    static final int OPEN = -1, WALL = -2, WATER = -3;
    final int[] cells = new int[SIZE];
    final int[] outlets = new int[5]; // indexed by gate
    final BitSet wet = new BitSet(SIZE);
    int extended, types, closed;
    boolean exact;

    WaterBoard() { Arrays.fill(cells, WALL); }

    static String id(BlockArea area, Vec3 p) {
        return area.at((int) p.x(), (int) p.y(), (int) p.z()).orElseThrow();
    }

    static Optional<WaterBoard> read(WaterFrame frame, BlockArea board, BlockArea gates, WaterOutlets mapping) {
        var result = new WaterBoard();
        int[] wool = {-1, -1, -1, -1, -1};
        int[] holes = new int[5];
        int count = 0;
        for (int i = 0; i < SIZE; i++) {
            String front = id(board, frame.cell(i, 0));
            String back = id(board, frame.cell(i, 1));
            int type = WaterFrame.IDS.indexOf(front);
            boolean water = type == WaterFrame.SOURCE;
            boolean open = water || front.equals("minecraft:air");
            if (water) result.wet.set(i);
            if (open) type = WaterFrame.IDS.indexOf(back);
            if (type >= 0 && type < WaterFrame.SOURCE) {
                result.cells[i] = type;
                result.types |= 1 << type;
                if (!open) result.extended |= 1 << type;
            } else if (open) result.cells[i] = water ? WATER : OPEN;
            if (i < WIDTH && result.cells[i] != WALL) {
                if (count == 5) return Optional.empty();
                holes[count++] = i;
            }
        }
        if (count != 5 || result.cells[ENTRY] == WALL) return Optional.empty();
        for (int g = 0; g < 5; g++) {
            if (!id(gates, frame.at(15, 57, 19 - g)).equals("minecraft:air")) result.closed |= 1 << g;
            for (int i = holes[g]; i < SIZE; i += WIDTH) {
                for (int plane = 0; plane < 2; plane++) {
                    String block = id(board, frame.cell(i, plane));
                    if (block.endsWith("_wool")) {
                        for (int k = 0; k < 5; k++) if (block.equals(WaterOutlets.wool(k))) wool[g] = k;
                    }
                }
            }
        }
        var order = mapping.resolve(wool);
        result.exact = order.exact();
        for (int i = 0; i < 5; i++) result.outlets[order.gates()[i]] = holes[i];
        return Optional.of(result);
    }
}
