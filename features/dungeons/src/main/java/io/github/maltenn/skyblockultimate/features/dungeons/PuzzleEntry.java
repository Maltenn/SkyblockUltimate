package io.github.maltenn.skyblockultimate.features.dungeons;

record PuzzleEntry(String name, String key, State state, String who, long firstSeen, long changedAt) {
    enum State {
        OPEN, FAILED, SOLVED, UNKNOWN;

        boolean finished() {
            return this == FAILED || this == SOLVED;
        }
    }
}
