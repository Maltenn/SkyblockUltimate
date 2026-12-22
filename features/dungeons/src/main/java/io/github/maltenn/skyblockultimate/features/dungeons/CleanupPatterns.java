package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.DungeonTags;

/** The declarations are shared with the domain pattern catalogue through DungeonTags. */
final class CleanupPatterns {
    enum Kind { PROP, ORB, OTHER }

    private final TextMemo<Kind> tags = new TextMemo<>(CleanupPatterns::classify);

    void begin() {
        tags.begin(DungeonTags.SUPERBOOM.compiled(), DungeonTags.BLESSING.compiled(),
                DungeonTags.STONE.compiled(), DungeonTags.FLESH.compiled(), DungeonTags.ORB.compiled());
    }

    Kind read(String text) {
        return tags.get(text);
    }

    void clear() {
        tags.clear();
    }

    private static Kind classify(String text) {
        if (DungeonTags.ORB.compiled().matcher(text).matches()) return Kind.ORB;
        if (DungeonTags.SUPERBOOM.compiled().matcher(text).matches()
                || DungeonTags.BLESSING.compiled().matcher(text).matches()
                || DungeonTags.STONE.compiled().matcher(text).matches()
                || DungeonTags.FLESH.compiled().matcher(text).matches()) return Kind.PROP;
        return Kind.OTHER;
    }
}
