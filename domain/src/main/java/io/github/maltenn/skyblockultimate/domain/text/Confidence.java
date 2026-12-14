package io.github.maltenn.skyblockultimate.domain.text;

/**
 * How sure we are that a built-in pattern matches what the live game sends. Unverified patterns
 * work and are used, but are listed in the debug report and in docs/game-state.md until a
 * recording from the live server (made with {@code /sbu record}) confirms them; then the test that
 * replays that recording moves them to {@link #VERIFIED}.
 */
public enum Confidence {
    /** Matched against a recording of the live game in a replay test. */
    VERIFIED,
    /**
     * Wording seen in the reference mods' own pattern examples, which those mods test against the
     * live game, but not yet in a recording of ours.
     */
    OBSERVED,
    /** Wording from the wiki or from memory of the game only. */
    UNVERIFIED
}
