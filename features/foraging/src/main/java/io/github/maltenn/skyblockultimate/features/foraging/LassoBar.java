package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.NameTagText;
import java.util.Optional;

/** The first colour's width. A single run is full on arrival and empty on a subsequent read. */
record LassoBar(int entityId, int left, int width) {
    static Optional<LassoBar> read(NameTagText.Tag tag) {
        String plain = tag.plain();
        int width = plain.length();
        if (width < 8 || width > 64 || !plain.isBlank()) return Optional.empty();
        for (int i = 0; i < width; i++) {
            if (plain.charAt(i) != ' ') return Optional.empty();
        }
        int runs = 0;
        int color = 0;
        int first = 0;
        for (int i = 0; i < tag.spans().size(); i++) {
            var span = tag.spans().get(i);
            if (span.text().isEmpty()) continue;
            if (runs == 0 || color != span.rgb()) {
                if (++runs > 2) return Optional.empty();
                color = span.rgb();
            }
            if (runs == 1) first += span.text().length();
        }
        return Optional.of(new LassoBar(tag.entityId(), first, width));
    }

    double fraction() {
        return (double) left / width;
    }
}
