package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

final class JerryPatterns {
    // Synthetic, unverified until a Jerry term is recorded.
    static final TextPattern FOUND = TextPattern.anchored("chat.jerry.found", "☺",
            "^☺ .*?\\b(?<colour>Green|Blue|Purple|Golden) Jerry\\b.*",
            "☺ There is a Green Jerry!", "☺ You found a Golden Jerry!",
            "☺ Some Jerry was hiding, but now it's a Blue Jerry!", "☺ A Purple Jerry appeared!");
    static final List<TextPattern> ALL = List.of(FOUND);

    private JerryPatterns() {}

    static Optional<String> colour(TextMatch match) {
        return Optional.ofNullable(match.group("colour")).map(c -> c.toLowerCase(Locale.ROOT))
                .filter(JerryClock.COLOURS::contains);
    }
}
