package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.NameTagText.*;
import io.github.maltenn.skyblockultimate.features.dungeons.LividColors.Signal;
import java.util.ArrayList;
import java.util.Optional;

final class LividTags {
    record Decision(Signal signal, LividPick.State state) {}

    private LividTags() {}

    static Optional<Edit> edit(Tag tag, Decision decision, boolean mark, boolean hideWrong) {
        if (decision == null || decision.signal == null || (!mark && !hideWrong)
                || !LividPatterns.TAG.compiled().matcher(tag.plain()).matches()) {
            return Optional.empty();
        }
        for (Span span : tag.spans()) {
            // The icons before the name have colours of their own.
            if (!span.text().contains("Livid")) continue;
            if (!decision.signal.accepted().contains(LividColors.fromRgb(span.rgb()))) {
                return hideWrong && decision.state == LividPick.State.FOUND
                        ? Optional.of(Edit.hide()) : Optional.empty();
            }
            if (!mark || tag.spans().size() >= 16 || tag.plain().length() > 62) return Optional.empty();
            var spans = new ArrayList<Span>();
            spans.add(new Span("✔ ", span.rgb(), false));
            spans.addAll(tag.spans());
            return Optional.of(Edit.text(spans));
        }
        return Optional.empty();
    }
}
