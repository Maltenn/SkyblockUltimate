package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Shared catalogue entries for the Mirrorverse Dance Room. */
@Experimental
public final class DancePatterns {
    private static final String ACTION = "(?:don'?t\\s+)?(?:move|stand|sneak|jump|punch)";
    private static final String JOIN = "(?:\\s*[+,&]\\s*|\\s+and\\s+)";

    /** Source: Skyblocker Area.java, SkyHanni RiftApi.kt; OBSERVED */
    public static final TextPattern AREA = TextPattern.of("sidebar.rift.mirrorverse",
            "(?i)^mirrorverse$", "Mirrorverse");

    /** The instruction titles; SkyHanni keeps them in repo data we do not have. Source: no reference; UNVERIFIED */
    public static final TextPattern STEP = TextPattern.of("title.rift.dance_step",
            "(?i)^\\s*(?<action>" + ACTION + ")(?:" + JOIN + "(?<tail>" + ACTION
                    + "(?:" + JOIN + ACTION + ")*+))?\\s*!?\\s*$",
            "Move!", "Stand!", "Sneak!", "Jump!", "Don't jump!", "Punch!", "Sneak + Jump!", "Move and Punch!");

    /** Title wording named in SkyHanni DanceRoomHelperConfig.kt (it hides these titles). Source: SkyHanni DanceRoomHelperConfig.kt; OBSERVED */
    public static final TextPattern START = TextPattern.of("title.rift.dance_start",
            "(?i)^it'?s happening!?$", "It's happening!");

    /** Source: SkyHanni DanceRoomHelperConfig.kt (title wording); OBSERVED */
    public static final TextPattern CHEER = TextPattern.of("title.rift.dance_cheer",
            "(?i)^keep it up!?$", "Keep it up!");

    public static final List<TextPattern> ALL = List.of(AREA, STEP, START, CHEER);

    private DancePatterns() {}
}
