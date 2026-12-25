package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Garden level icons, rewards and Stereo Harmony. Registered in the domain catalogue. */
@Experimental
public final class GardenIconPatterns {
    private GardenIconPatterns() {}

    private static final String LEVEL = "(?:[IVX]{1,6}|\\d{1,2})";
    private static final String XP = "(?:\\d{1,3}(?:,\\d{3}){1,3}|\\d{1,10})(?:\\.\\d{1,3})?[kKmM]?";
    public static final TextPattern MENU = TextPattern.of("garden.level.menu",
            "Desk|Garden Desk|Garden Levels|Farming Skill|SkyBlock Menu",
            "Desk", "Garden Desk", "Garden Levels", "Farming Skill", "SkyBlock Menu");
    public static final TextPattern ICON = TextPattern.of("garden.level.icon",
            "Earn Garden experience by", "Earn Garden experience by");
    public static final TextPattern NAME = TextPattern.of("garden.level.name",
            "Garden (?:Desk|Levels|Level " + LEVEL + ")", "Garden Level 17", "Garden Desk", "Garden Level XV", "Garden Levels");
    public static final TextPattern NEXT = TextPattern.of("garden.level.progress",
            "Progress to Level (?<next>" + LEVEL + "):.*", "Progress to Level 15: 78.9%", "Progress to Level XV: 78.9%");
    public static final TextPattern BAR = TextPattern.of("garden.level.bar",
            "(?:.* )?(?<current>" + XP + ")/(?<target>" + XP + ")", "                     7,891/10k", "0/70");
    public static final TextPattern MAX = TextPattern.of("garden.level.max", "Max level reached!", "Max level reached!");
    public static final TextPattern OVERFLOW = TextPattern.of("garden.level.overflow",
            " *(?<total>" + XP + ")", "                     325,396", "                     62,438");
    public static final TextPattern GAIN = TextPattern.anchored("garden.level.gain", "    +",
            "    \\+(?<xp>" + XP + ") Garden Experience", "    +15 Garden Experience", "    +1,200 Garden Experience",
            "    +1.2k Garden Experience");
    public static final TextPattern TAB = TextPattern.of("garden.level.tab",
            " *Garden Level: (?<level>" + LEVEL + ")", " Garden Level: XV", "Garden Level: 15");

    public static final TextPattern TOOLKIT = TextPattern.of("menu.garden.toolkit", "Farming Toolkit", "Farming Toolkit");
    public static final TextPattern STEREO = TextPattern.of("garden.stereo.menu", "Stereo Harmony", "Stereo Harmony");
    public static final TextPattern PLAYING = TextPattern.anchored("garden.stereo.playing", "Now Playing: ",
            "Now Playing: (?<disc>.+?)(?: \\([^()]+\\))?", "Now Playing: Wings of Harmony (Moth)", "Now Playing: None");
    public static final TextPattern ACTIVE = TextPattern.of("garden.stereo.active", "PLAYING", "PLAYING");
    public static final TextPattern STOP = TextPattern.of("garden.stereo.stop", "Click to stop playing!", "Click to stop playing!");
    public static final TextPattern PEST = TextPattern.of("garden.stereo.pest",
            "When playing, (?<pest>.+) Pests.*", "When playing, Moth Pests...");
}
