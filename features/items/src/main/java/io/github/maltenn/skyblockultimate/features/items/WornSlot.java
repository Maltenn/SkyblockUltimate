package io.github.maltenn.skyblockultimate.features.items;

import java.util.Optional;

record WornSlot(State state, Optional<String> skyblockId, String name, String typeWord, long seenMillis) {
    enum State { UNKNOWN, EMPTY, WORN }

    static final WornSlot UNKNOWN = new WornSlot(State.UNKNOWN, Optional.empty(), "", "", 0);
    static final WornSlot EMPTY = new WornSlot(State.EMPTY, Optional.empty(), "", "", 0);

    static WornSlot worn(String id, String name, String word) {
        String shortName = name.codePointCount(0, name.length()) <= 40 ? name
                : name.substring(0, name.offsetByCodePoints(0, 39)) + "…";
        return new WornSlot(State.WORN, Optional.of(id), shortName, word, 0);
    }

    WornSlot at(long millis) {
        return new WornSlot(state, skyblockId, name, typeWord, millis);
    }

    String value() {
        return state == State.EMPTY ? "Empty" : name;
    }
}
