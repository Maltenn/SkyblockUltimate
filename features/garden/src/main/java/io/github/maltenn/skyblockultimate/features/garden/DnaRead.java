package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.Optional;

final class DnaRead {
    private DnaRead() {}

    static Optional<DnaBoard> read(Menu menu) {
        if (!menu.title().endsWith(" DNA") || !DnaPatterns.TITLE.compiled().matcher(menu.title()).matches()
                || menu.slots() < 54) return Optional.empty();
        var key = new StringBuilder(36);
        for (int column = 0; column < 9; column++) {
            int seen = 0;
            for (int row = 0; row < 4; row++) {
                var item = menu.item(DnaBoard.slot(column, row)).orElse(null);
                if (item == null || !DnaPatterns.STRAND.compiled().matcher(item.name()).matches()) return Optional.empty();
                int color = DnaBoard.COLORS.indexOf(item.nameColor());
                if (color < 0 || (seen & (1 << color)) != 0) return Optional.empty();
                seen |= 1 << color;
                key.append(item.nameColor());
            }
        }
        return Optional.of(new DnaBoard(key.toString()));
    }
}
