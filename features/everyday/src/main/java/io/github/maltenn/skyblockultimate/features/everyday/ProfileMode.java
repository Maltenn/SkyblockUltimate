package io.github.maltenn.skyblockultimate.features.everyday;

/** Hypixel sidebar colours from SkyHanni 9.8.0 ScoreboardPattern.kt. */
enum ProfileMode {
    IRONMAN("♲", 0xAAAAAA, "Ironman"),
    BINGO("Ⓑ", 0x5555FF, "Bingo"),
    STRANDED("☀", 0x55FF55, "Stranded");

    final String icon;
    final int rgb;
    final String label;

    ProfileMode(String icon, int rgb, String label) {
        this.icon = icon;
        this.rgb = rgb;
        this.label = label;
    }
}
