package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Progress and cutter lines on visible foraging trees. */
@Experimental
public final class TreePatterns {
    private TreePatterns() {}

    /** Source: SkyHanni TreeProgressDisplay.kt; OBSERVED */
    public static final TextPattern PROGRESS = TextPattern.anchored("foraging.tree.progress", "TREE",
            "(?<type>[A-Za-z0-9_]+) TREE (?<percent>\\d{1,3})%",
            "FIG TREE 88%", "MANGROVE TREE 5%", "HELIX TREE 100%");
    /** Source: Skyblocker TreeBreakProgressHud.java; OBSERVED */
    public static final TextPattern CUTTERS = TextPattern.of("foraging.tree.cutters",
            "(?:(?:.*?\\b)?(?<count>\\d+) players?\\b.*|(?:\\[[^]]+\\] )*(?<name>[A-Za-z0-9_]{1,16}))",
            "Alex", "3 players", "1 player", "[MVP+] Alex", "Cutting: 2 players");
    /** Over a tree that costs a fine to cut. Source: Foraging Planner TreeWarnings.java; OBSERVED */
    public static final TextPattern PROTECTED = TextPattern.of("mob.foraging.tree_protected", "(?i).*tree protection order.*",
            "Tree Protection Order");
}
