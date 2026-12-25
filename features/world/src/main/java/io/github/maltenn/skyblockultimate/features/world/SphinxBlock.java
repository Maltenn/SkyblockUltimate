package io.github.maltenn.skyblockultimate.features.world;

import java.util.ArrayList;
import java.util.List;

/** The chat lines of one question, as they came, so that they can go once it is answered. */
final class SphinxBlock {
    /** The Sphinx waits longer than a round is followed. An answer later than this belongs to nothing known. */
    private static final long ANSWER = 90_000;
    /** The block comes at once. */
    private static final long ARRIVES = 3000;
    private static final int LINES = 16;

    private final List<String> lines = new ArrayList<>();
    private String blank;
    private boolean question, complete;
    private long since;

    void clear() {
        lines.clear();
        blank = null;
        question = complete = false;
    }

    void read(String line, boolean header, boolean option, long now) {
        if (header) {
            String before = blank;
            clear();
            if (before != null) lines.add(before);
            lines.add(line);
            since = now;
        } else if (!lines.isEmpty() && !complete && now - since <= ARRIVES && lines.size() < LINES) {
            if (line.isBlank() || option) lines.add(line);
            else if (!question) {
                question = true;
                lines.add(line);
            } else if (SphinxPatterns.FOOTER.compiled().matcher(line).matches()) {
                complete = true;
                lines.add(line);
            }
        }
        blank = line.isBlank() ? line : null;
    }

    /** The whole block when this answer belongs to it, else nothing. Starts over either way. */
    List<String> answered(long now) {
        var block = complete && now - since <= ANSWER ? List.copyOf(lines) : List.<String>of();
        clear();
        return block;
    }
}
