package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Shared declarations let the domain catalogue and feature read the same overrides. */
final class PickobulusPatterns {
    private PickobulusPatterns() {}

    static final TextPattern NONE = io.github.maltenn.skyblockultimate.api.skyblock.PickobulusPatterns.NONE;
    static final TextPattern HEADER = io.github.maltenn.skyblockultimate.api.skyblock.PickobulusPatterns.HEADER;

    static boolean matches(String line) {
        // A match has to hold the name, however the expression is worded.
        if (!line.contains("Pickobulus")) return false;
        var match = HEADER.compiled().matcher(line);
        return match.matches() && "Pickobulus".equals(match.group("name"));
    }
}
