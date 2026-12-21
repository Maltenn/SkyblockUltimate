package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class BloodPatterns {
    private static final String BOSS = "[BOSS] The Watcher: ";
    private static final String PREFIX = "^\\[BOSS] The Watcher: ";
    private static final String HANDLE = "Let['’]s see how you can handle this\\.";
    private static final String LOSS = "You have failed to prove yourself, and have paid with your lives.";

    /**
     * Source: SkyHanni BloodTimer.kt for "Let's see how you can handle this." only; OBSERVED. The other
     * summon lines: no reference; UNVERIFIED.
     */
    public static final TextPattern SUMMON = TextPattern.anchored("chat.dungeon.blood_summon", BOSS,
            PREFIX + "(?<line>You['’]ll do\\.|This guy looks like a fighter\\.|" + HANDLE
                    + "|Go, fight!|Hmmm\\.\\.\\. This one!|Go and live again!)$",
            BOSS + "Let's see how you can handle this.", BOSS + "You'll do.", BOSS + "Go, fight!");
    /** Source: SkyHanni BloodTimer.kt; OBSERVED */
    public static final TextPattern MOVE = TextPattern.anchored("chat.dungeon.blood_move", BOSS,
            PREFIX + HANDLE + "$", BOSS + "Let's see how you can handle this.",
            BOSS + "Let’s see how you can handle this.");
    /** Source: no reference; UNVERIFIED */
    public static final TextPattern FAILED = TextPattern.anchored("chat.dungeon.blood_failed", BOSS,
            PREFIX + "You have failed to prove yourself, and have paid with your lives\\.(?: .+)?$",
            BOSS + LOSS, BOSS + LOSS + " You will make an excellent addition to my collection.");
    /** Source: SkyHanni IslandExceptions.kt; OBSERVED */
    public static final TextPattern WATCHER = TextPattern.of("mob.dungeon.watcher",
            "^(?:(?:The )?Watcher|﴾ ♃ The Watcher ﴿|Watchful Eye)$",
            "The Watcher", "Watcher", "﴾ ♃ The Watcher ﴿", "Watchful Eye");
    public static final List<TextPattern> ALL = List.of(SUMMON, MOVE, FAILED, WATCHER);

    private BloodPatterns() {}
}
