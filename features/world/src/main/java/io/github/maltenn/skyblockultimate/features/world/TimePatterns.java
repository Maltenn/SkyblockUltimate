package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class TimePatterns {
    private TimePatterns() {}

    /** Source: SkyHanni CocoonAPI.kt, SBO DianaMobDetect.kt; OBSERVED */
    public static final TextPattern CAUGHT = TextPattern.anchored("chat.diana.cocoon_caught", "You cocooned",
            "CAUGHT! You cocooned (?:a |an )?(?<name>[A-Za-z0-9'-]+(?: [A-Za-z0-9'-]+)*)!",
            "CAUGHT! You cocooned a Crypt Ghoul!", "CAUGHT! You cocooned a Enderman!",
            "CAUGHT! You cocooned an Enderman!");
    public static final List<TextPattern> ALL = List.of(CAUGHT);
}
