package io.github.maltenn.skyblockultimate.features.everyday;

/**
 * Tells a changed Blazetekk radio state from a repeated one. A warp starts a new one: who is
 * nearby is different there, so its first line is only the baseline.
 */
final class RadioSignal {
    private enum State { WEAK, STRONG, LOST }

    private State last;

    /** Whether this line says that a known state changed to weak or lost. */
    boolean dropped(String line) {
        if (!line.contains(FilterPatterns.RADIO.anchor().orElse(""))) return false;
        var match = FilterPatterns.RADIO.compiled().matcher(line);
        if (!match.matches()) return false;
        State next = match.group("lost") != null ? State.LOST
                : match.group("weak") != null ? State.WEAK : State.STRONG;
        boolean dropped = last != null && next != last && next != State.STRONG;
        last = next;
        return dropped;
    }
}
