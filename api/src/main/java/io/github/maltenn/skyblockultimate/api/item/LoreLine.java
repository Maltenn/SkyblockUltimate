package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.stream.Collectors;

/** Styled replacement text or an untouched server line by lore index. */
@Experimental
public record LoreLine(List<LoreSpan> spans, int original) {
    public LoreLine {
        spans = List.copyOf(spans);
        if (original < -1 || spans.isEmpty() != (original >= 0)) {
            throw new IllegalArgumentException("Expected spans or an original lore index");
        }
    }

    public static LoreLine of(LoreSpan... spans) {
        return new LoreLine(List.of(spans), -1);
    }

    public static LoreLine original(int loreIndex) {
        return new LoreLine(List.of(), loreIndex);
    }

    public String plain() {
        return spans.stream().map(LoreSpan::text).collect(Collectors.joining());
    }
}
