package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.NameTagText.Edit;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Span;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Tag;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class PadTag {
    record Style(boolean arrow, String empty) {}

    private PadTag() {}

    static Optional<Edit> rewrite(Tag tag, Style style) {
        String text = tag.plain();
        if (text.length() < 5 || (!text.contains("Warp To ") && !text.contains("No Destination"))) {
            return Optional.empty();
        }
        var linked = PadPatterns.TAG.compiled().matcher(text);
        if (linked.matches()) {
            String prefix = style.arrow() ? "→ " : "";
            if (linked.group("name").isBlank() || prefix.length() + linked.group("name").length() > 64) {
                return Optional.empty();
            }
            return slice(tag, linked.start("name"), prefix, false);
        }
        var empty = PadPatterns.TAG_EMPTY.compiled().matcher(text);
        if (!empty.matches()) return Optional.empty();
        return switch (style.empty()) {
            case "short" -> slice(tag, empty.start("text"), "Not set", true);
            case "hide" -> Optional.of(Edit.hide());
            default -> Optional.empty();
        };
    }

    private static Optional<Edit> slice(Tag tag, int skip, String prefix, boolean replace) {
        List<Span> result = new ArrayList<>();
        for (Span span : tag.spans()) {
            if (skip >= span.text().length()) {
                skip -= span.text().length();
                continue;
            }
            if (result.size() == 16) return Optional.empty();
            String text = replace ? prefix : prefix + span.text().substring(skip);
            result.add(new Span(text, span.rgb(), span.bold()));
            if (replace) break;
            prefix = "";
            skip = 0;
        }
        return result.isEmpty() ? Optional.empty() : Optional.of(Edit.text(result));
    }
}
