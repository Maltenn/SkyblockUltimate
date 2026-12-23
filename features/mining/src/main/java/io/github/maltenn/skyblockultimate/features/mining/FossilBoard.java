package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.List;
import java.util.Optional;

/**
 * The excavator during a dig: tiles that showed fossil, tiles that were empty, charges left and the progress line.
 *
 * @param percent the progress shown, or -1
 * @param step the last digit of that number, 0.1 for {@code 6.2}: it may be rounded or cut off there
 */
record FossilBoard(long found, long empty, int charges, double percent, double step) {
    private static final long FULL = (1L << FossilShapes.TILES) - 1;

    static Optional<FossilBoard> read(Menu menu) {
        if (menu.slots() != FossilShapes.TILES
                || !new LineMatcher(FossilPatterns.MENU).matches(menu.title().strip())) return Optional.empty();
        var start = new LineMatcher(FossilPatterns.START);
        var remaining = new LineMatcher(FossilPatterns.CHARGES);
        var percentage = new LineMatcher(FossilPatterns.PROGRESS);
        long found = 0, closed = 0;
        int charges = -1;
        double percent = -1, step = 0;
        List<String> last = null;
        for (var item : menu.items()) {
            if (item.slot() < 0 || item.slot() >= FossilShapes.TILES) continue;
            if (item.itemId().equals("minecraft:white_stained_glass_pane")) found |= 1L << item.slot();
            else if (item.itemId().equals("minecraft:brown_stained_glass_pane")) closed |= 1L << item.slot();
            else if (start.matches(item.name())) return Optional.empty();
            // Every tile repeats the same two lines.
            if (item.lore().equals(last)) continue;
            last = item.lore();
            for (String raw : item.lore()) {
                String line = raw.strip();
                var left = remaining.match(line);
                if (left != null) {
                    int n = Integer.parseInt(left.group("charges"));
                    charges = charges < 0 ? n : Math.min(charges, n);
                }
                var progress = percentage.match(line);
                if (progress != null) {
                    String shown = progress.group("percent");
                    double value = Double.parseDouble(shown);
                    if (value > percent) {
                        percent = value;
                        int point = shown.indexOf('.');
                        step = point < 0 ? 1 : Math.pow(10, point + 1 - shown.length());
                    }
                }
            }
        }
        if (charges < 0 || (found | closed) == 0) return Optional.empty();
        return Optional.of(new FossilBoard(found, FULL & ~found & ~closed, charges, percent, step));
    }

    /** Nothing left to decide: the fossil is out, or the charges are gone. */
    boolean over() { return charges == 0 || percent >= 100 || (found | empty) == FULL; }

    /** Progress is found tiles over all tiles of the fossil. */
    boolean progressFits(int tiles) {
        return found == 0 || percent <= 0
                || Math.abs(percent - 100.0 * Long.bitCount(found) / tiles) <= step + 1e-6;
    }
}
