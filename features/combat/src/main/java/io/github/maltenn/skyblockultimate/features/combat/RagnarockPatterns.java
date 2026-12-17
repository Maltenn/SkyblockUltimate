package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class RagnarockPatterns {
    private RagnarockPatterns() {}

    // Synthetic examples until a live interruption is recorded.
    static final TextPattern CANCELLED = TextPattern.of("chat.combat.ragnarock_cancelled",
            "(?i)(?=.*\\bragnaroc?k\\b).*\\bcancel(?:s|led|ed|ling|ing|lation)?\\b.*",
            "You were hit! Your Ragnarock cast was cancelled.",
            "Cast canceled after a hit! Ragnarok failed.");
}
