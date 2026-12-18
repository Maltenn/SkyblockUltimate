package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class CoordSharePatterns {
    private CoordSharePatterns() {}

    /** Source: SBO ChatMessageQueue.kt (duplicatePattern); OBSERVED */
    public static final TextPattern REFUSED = TextPattern.anchored("chat.world.share_refused", "same message twice",
            "You cannot say the same message twice!", "You cannot say the same message twice!");

    public static final List<TextPattern> ALL = List.of(REFUSED);
}
