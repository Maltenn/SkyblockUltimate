package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class EffigyPatterns {
    /** Source: SkyHanni RiftBloodEffigies.kt; OBSERVED */
    static final TextPattern TIME = TextPattern.of("world.rift.effigy_time",
            "(?i)" + EffigyTime.FORMAT, "14m59s", "1s");
    /** Source: SkyHanni RiftBloodEffigies.kt; OBSERVED */
    static final TextPattern RESPAWN = TextPattern.of("world.rift.effigy_respawn",
            "(?i)Respawn(?:s in)?(?:\\s+(?<time>" + EffigyTime.FORMAT + "))?\\s*\\(or click!\\)",
            "Respawn 14m59s (or click!)", "Respawn 3s (or click!)", "Respawn 1s (or click!)");
    /** Source: SkyHanni RiftBloodEffigies.kt; OBSERVED */
    static final TextPattern STANDING = TextPattern.of("world.rift.effigy_standing",
            "(?i)Break (?:it|the effigy)!", "Break it!", "BREAK IT!");
    /** Source: SkyHanni RiftBloodEffigies.kt; OBSERVED */
    static final TextPattern SIDEBAR = TextPattern.of("sidebar.rift.effigies",
            "(?i)Effigies:\\s*(?<glyphs>[^\\p{L}\\p{N}\\s]+)",
            "Effigies: ⧯⧯⧯⧯⧯⧯", "Effigies: ❤❤❤❤❤❤");

    /** Source: SkyHanni RiftApi.kt (inStillgoreChateau, scoreboard area); OBSERVED */
    static final TextPattern AREA = TextPattern.of("sidebar.rift.stillgore",
            "(?i)\\s*(?:Stillgore Ch[âa]teau|Oubliette)\\s*", "Stillgore Château", "Oubliette", "Stillgore Chateau");

    private EffigyPatterns() {}

    static int glyphs(String line) {
        var match = SIDEBAR.compiled().matcher(line);
        return match.matches() ? (int) match.group("glyphs").codePoints().count() : 0;
    }
}
