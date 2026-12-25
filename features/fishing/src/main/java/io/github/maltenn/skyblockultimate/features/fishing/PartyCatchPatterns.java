package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** What the other player's own mod writes to the party after a rare catch. */
final class PartyCatchPatterns {
    private PartyCatchPatterns() {}

    // An icon can stand behind the name, and a rank without a space before it.
    private static final String SENDER = "Party > (?:\\[[^\\]]{1,20}] ?)?(?<player>\\w{1,16})(?: [^\\w\\s:]{1,3})?: ";
    private static final String CREATURE = "(?<creature>[A-Za-z][A-Za-z' -]{1,40}?)";

    /** Source: Feesh RareCatchAlert.kt and RareCatchMessage.kt; OBSERVED. The plural is its own bare "s". */
    static final TextPattern FEESH = TextPattern.anchored("chat.fishing.party_catch_feesh", "--> ",
            SENDER + "--> (?:DOUBLE HOOK! (?<double>Two)|An?) " + CREATURE
                    + " (?:(?:has|have) spawned|(?<cocoon>was cocooned)) (?:[^<>]{0,80} ?)?<--",
            "Party > [MVP++] Finch: --> A YETI has spawned <--",
            "Party > [MVP++] Finch: --> A YETI was cocooned <--",
            "Party > [MVP++] River_7: --> A THE LOCH EMPEROR has spawned <--",
            "Party > Finch: --> A VANQUISHER has spawned <--",
            "Party > Finch: --> DOUBLE HOOK! Two YETIs have spawned <--");
    /** Source: SkyHanni SeaCreatureFeatures.kt, Feesh RareCatchAlert.kt SH_PCHAT_PATTERN; OBSERVED */
    static final TextPattern SKYHANNI = TextPattern.anchored("chat.fishing.party_catch_skyhanni", "I caught a",
            SENDER + "(?<double>DOUBLE HOOK: )?I caught an? " + CREATURE + "!",
            "Party > [MVP+] Finch: I caught a Yeti!", "Party > River_7: DOUBLE HOOK: I caught a Yeti!",
            "Party > Finch: I caught a The Sea Emperor!");
    /** Source: SkyHanni SeaCreatureCocoonWarning.kt, Feesh RareCatchAlert.kt SH_COCOON_PCHAT_PATTERN; OBSERVED */
    static final TextPattern SKYHANNI_COCOON = TextPattern.anchored("chat.fishing.party_cocoon_skyhanni",
            " has been cocooned!", SENDER + "My " + CREATURE + " has been cocooned!",
            "Party > [MVP+] Finch: My Yeti has been cocooned!");
    /** Source: Feesh RareCatchAlert.kt RFU_PCHAT_PATTERN and RFU_COCOON_PCHAT_PATTERN; OBSERVED */
    static final TextPattern RFU = TextPattern.anchored("chat.fishing.party_catch_rfu", "WOAH! A",
            SENDER + "WOAH! An? " + CREATURE
                    + " (?:just surfaced!(?<double> \\(Double Hook\\))?.{0,80}|(?<cocoon>was cocooned)!)",
            "Party > [VIP] Finch: WOAH! A Water Hydra just surfaced! Catch #707 after 22h 37m 49s!",
            "Party > Finch: WOAH! A Water Hydra just surfaced! (Double Hook) Catch #334 after 18m 30s!",
            "Party > Finch: WOAH! A Water Hydra was cocooned!");
    /** Source: our own share line, {@link FishShare#CATCH_TEMPLATE} as it ships. */
    static final TextPattern OURS = TextPattern.anchored("chat.fishing.party_catch_ours", ") at ",
            SENDER + "(?<double>Double Hook )?(?:\\d{1,2}x )?" + CREATURE + " \\([a-z ]{3,12}\\) at [^|]{1,60}\\| "
                    + "x: (?<x>-?\\d{1,5}), y: (?<y>-?\\d{1,3}), z: (?<z>-?\\d{1,5})",
            "Party > [MVP+] Finch: Thunder (legendary) at Blazing Volcano | x: -512, y: 91, z: -640",
            "Party > Finch: Double Hook 2x Yeti (legendary) at Jerry's Workshop | x: 12, y: 76, z: 40");
    static final List<TextPattern> ALL = List.of(FEESH, SKYHANNI, SKYHANNI_COCOON, RFU, OURS);
}
