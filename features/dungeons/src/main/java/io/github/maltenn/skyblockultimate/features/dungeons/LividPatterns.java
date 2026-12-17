package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Unverified until F5 and M5 captures confirm the decoration and dialogue. */
public final class LividPatterns {
    private static final String HP = "[0-9][0-9,.]*[kKMB]?";
    public static final TextPattern TAG = TextPattern.of("mob.dungeon.livid",
            "^\\s*[﴾﴿\\[(]?\\s*Livid(?:\\s+" + HP + "(?:/" + HP + ")?\\s*[❤♥])?\\s*[﴾﴿\\])]?\\s*$",
            "﴾ Livid 7M❤ ﴿", "Livid 450M/600M❤", "Livid");
    private static final String SPEAKER = "^\\[BOSS] (?<name>[A-Za-z]+) Livid: ";
    public static final TextPattern FOUND = TextPattern.of("chat.dungeon.livid_found",
            SPEAKER + "Impossible! How did you figure out which one I was\\b.*$",
            "[BOSS] Crimson Livid: Impossible! How did you figure out which one I was?!",
            "[BOSS] Azure Livid: Impossible! How did you figure out which one I was?");
    public static final TextPattern WRONG = TextPattern.of("chat.dungeon.livid_wrong",
            SPEAKER + "(?:Wrong one!|Keep looking!).*$",
            "[BOSS] Azure Livid: Wrong one!", "[BOSS] Crimson Livid: Keep looking!");
    public static final TextPattern INTRO = TextPattern.of("chat.dungeon.livid_intro",
            "^\\[BOSS] Livid: Oh my shadows!.*$",
            "[BOSS] Livid: Oh my shadows!", "[BOSS] Livid: Oh my shadows! Come forth!");
    public static final List<TextPattern> ALL = List.of(TAG, FOUND, WRONG, INTRO);

    private LividPatterns() {}
}
