package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * The label of the icon in each menu slot. The server sends the whole page again when one icon changes, so a label stays
 * while its icon is equal, until one of the patterns it was read with is corrected. Client thread only.
 */
final class IconLabels {
    private record Known(MenuItem icon, Optional<SlotDecoration> label) {}

    private final List<TextPattern> patterns;
    private final Function<MenuItem, Optional<SlotDecoration>> reader;
    private final Pattern[] basis;
    /** One per slot, so never more than a menu has. */
    private final Map<Integer, Known> known = new HashMap<>();

    /**
     * @param patterns every pattern the reader asks for
     * @param reader its answer may depend only on the icon and the patterns
     */
    IconLabels(List<TextPattern> patterns, Function<MenuItem, Optional<SlotDecoration>> reader) {
        this.patterns = patterns;
        this.reader = reader;
        basis = new Pattern[patterns.size()];
    }

    Optional<SlotDecoration> get(MenuItem icon) {
        for (int i = 0; i < basis.length; i++) {
            Pattern now = patterns.get(i).compiled();
            if (basis[i] == now) continue;
            basis[i] = now;
            known.clear();
        }
        Known last = known.get(icon.slot());
        if (last != null && last.icon.equals(icon)) return last.label;
        var label = reader.apply(icon);
        known.put(icon.slot(), new Known(icon, label));
        return label;
    }
}
