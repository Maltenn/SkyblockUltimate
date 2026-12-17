package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Unverified until a Stillgore capture. Sidebar colours are unavailable. */
final class EffigyPatterns {
    static final TextPattern RESPAWN = TextPattern.of("world.rift.effigy_respawn",
            "(?i)Respawn(?:s in)?(?:\\s+(?<time>" + EffigyTime.FORMAT + "))?\\s*\\(or click!\\)",
            "Respawn 14m59s (or click!)", "Respawn 3s (or click!)");
    static final TextPattern STANDING = TextPattern.of("world.rift.effigy_standing",
            "(?i)Break (?:it|the effigy)!", "Break it!", "BREAK IT!");
    static final TextPattern SIDEBAR = TextPattern.of("sidebar.rift.effigies",
            "(?i)Effigies:\\s*(?<glyphs>[^\\p{L}\\p{N}\\s]+)",
            "Effigies: ⧯⧯⧯⧯⧯⧯", "Effigies: ❤❤❤❤❤❤");

    private EffigyPatterns() {}

    static int glyphs(String line) {
        var match = SIDEBAR.compiled().matcher(line);
        return match.matches() ? (int) match.group("glyphs").codePoints().count() : 0;
    }
}
