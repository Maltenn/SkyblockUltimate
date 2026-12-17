package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Unverified progress and cutter lines on visible foraging trees. */
@Experimental
public final class TreePatterns {
    private TreePatterns() {}

    public static final TextPattern PROGRESS = TextPattern.anchored("foraging.tree.progress", "TREE",
            "(?<type>FIG|MANGROVE|HELIX|[A-Z]+) TREE (?<percent>\\d{1,3})%",
            "FIG TREE 88%", "MANGROVE TREE 5%", "HELIX TREE 100%");
    public static final TextPattern CUTTERS = TextPattern.of("foraging.tree.cutters",
            "(?:(?<count>\\d+) players?|(?<name>[A-Za-z0-9_]{1,16}))", "Alex", "3 players", "1 player");
}
