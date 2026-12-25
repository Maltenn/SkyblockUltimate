package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class QueuePatterns {
    /** Source: SkyOcean QueueEstimate.kt, which reads the subtitle; OBSERVED. Only the expression is supplied there.
     * The examples and support for comma grouping are ours. */
    static final TextPattern QUEUE = TextPattern.anchored("title.everyday.queue", "in the queue",
            "You are #(?<position>[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,7}) in the queue!",
            "You are #12 in the queue!", "You are #1 in the queue!", "You are #1,204 in the queue!");

    static long position(String text) {
        var match = QUEUE.compiled().matcher(text.strip());
        if (!match.matches()) return 0;
        try {
            return Long.parseLong(match.group("position").replace(",", ""));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private QueuePatterns() {}
}
