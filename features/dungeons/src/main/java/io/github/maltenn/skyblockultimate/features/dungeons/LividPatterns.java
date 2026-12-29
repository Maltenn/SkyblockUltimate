package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class LividPatterns {
    private static final String HP = "[0-9][0-9,.]*[kKmMbBtT]?";
    /** Source: SkyHanni DungeonLividFinder.kt; OBSERVED */
    public static final TextPattern TAG = TextPattern.of("mob.dungeon.livid",
            "^(?:\\w+ Livid|\\s*[﴾﴿\\[(]?\\s*(?:\uE07B\uE073 )?Livid(?:\\s+" + HP + "(?:/" + HP + ")?\\s*[❤♥\uE010])?\\s*[﴾﴿\\])]?\\s*)$",
            "﴾ \uE07B\uE073 Livid 7M❤ ﴿", "﴾ Livid 7M❤ ﴿", "﴾  Livid 7M❤ ﴿", "Doctor Livid", "Livid 450M/600M❤", "Livid 7M\uE010", "Livid");
    /** Source: SkyHanni DungeonLividFinder.kt (lividNamePattern), Skyblocker LividColor.java, Odin LividSolver.kt; OBSERVED */
    public static final TextPattern BODY = TextPattern.anchored("mob.dungeon.livid_body", " Livid",
            "^(?<name>[A-Za-z]+) Livid$", "Doctor Livid", "Hockey Livid", "Vendetta Livid");
    private static final String SPEAKER = "^\\[BOSS] (?<name>[A-Za-z]+) Livid: ";
    /** Source: SkyHanni damageindicator/MobFinder.kt (correctLividPattern); OBSERVED */
    public static final TextPattern FOUND = TextPattern.anchored("chat.dungeon.livid_found", "[BOSS] ",
            SPEAKER + "Impossible! How did you figure out which one I was\\b.*$",
            "[BOSS] Crimson Livid: Impossible! How did you figure out which one I was?!",
            "[BOSS] Azure Livid: Impossible! How did you figure out which one I was?");
    /** Source: Marc's F5 run of 2026-12-29, where the wrong ones are called "... Enderman"; OBSERVED */
    public static final TextPattern WRONG = TextPattern.of("chat.dungeon.livid_wrong",
            "^\\[BOSS] (?<name>[A-Za-z]+) (?:Livid|Enderman): (?:Wrong one!|Keep looking!|I am but a shadow\\.|I am Livid, but I'm not Livid\\.).*$",
            "[BOSS] Arcade Enderman: Wrong one!", "[BOSS] Vendetta Enderman: I am but a shadow.",
            "[BOSS] Scream Enderman: I am Livid, but I'm not Livid.",
            "[BOSS] Azure Livid: Wrong one!", "[BOSS] Crimson Livid: Keep looking!");
    /** Source: SkyHanni damageindicator/MobFinder.kt ("This Orb you see"); OBSERVED. "Oh my shadows!": no reference */
    public static final TextPattern INTRO = TextPattern.of("chat.dungeon.livid_intro",
            "^\\[BOSS] Livid: (?:Oh my shadows!|(?<orb>This Orb you see, is Thorn, or what is left of him\\.)).*$",
            "[BOSS] Livid: This Orb you see, is Thorn, or what is left of him.",
            "[BOSS] Livid: Oh my shadows!", "[BOSS] Livid: Oh my shadows! Come forth!");
    public static final List<TextPattern> ALL = List.of(TAG, BODY, FOUND, WRONG, INTRO);

    private LividPatterns() {}
}
