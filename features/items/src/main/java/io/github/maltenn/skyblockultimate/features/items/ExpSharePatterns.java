package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ExpSharePatterns {
    private ExpSharePatterns() {}

    private static TextPattern literal(String key, String text) {
        return TextPattern.of("menu.exp_share." + key, java.util.regex.Pattern.quote(text), text);
    }

    /** Source: SkyHanni PetStorageExpShare.kt, Skysoft PetStorageExpSharing.kt (slots 30 to 32); OBSERVED */
    static final TextPattern EMPTY = literal("empty", "No pet in slot");
    /** Source: SkyHanni MayorData.kt; OBSERVED */
    static final TextPattern PERK = literal("perk", "Sharing is Caring");
    // OBSERVED: SkyHanni MayorData.kt (Pet XP Buff) and ElectionReadings (Frenzied Growth, its name since patch 0.28).
    static final TextPattern BUFF = TextPattern.of("menu.exp_share.buff", "Pet XP Buff|Frenzied Growth",
            "Pet XP Buff", "Frenzied Growth");
    /**
     * A favourite carries a star in front. Source: the names in our Pets menu recordings; VERIFIED there.
     * No recording or reference shows a favourite inside the Exp Sharing menu.
     */
    static final TextPattern PET = TextPattern.of("menu.exp_share.pet",
            "(?:⭐ ?)?\\[Lvl (?<level>[1-9]\\d{0,2}(?:,\\d{3}){0,2})] (?:\\[\\d+✦] )?"
                    + "(?<name>[\\p{L}0-9.'’ &-]{1,64}?)(?: ✦)?",
            "[Lvl 100] Giraffe", "[Lvl 200] [122✦] Golden Dragon", "[Lvl 100] Chicken ✦", "[Lvl 67] T-Rex",
            "⭐ [Lvl 100] Mosquito");
    // The lines below: our Pets menu recordings, including the Exp Sharing button in slot 7; VERIFIED.
    static final TextPattern SKILL = TextPattern.of("menu.exp_share.skill",
            "(?<skill>[A-Za-z]+) (?:Pet|Mount)(?:, .+ Skin)?", "Foraging Pet", "Combat Pet, Anubis Skin", "Mining Mount");
    static final TextPattern HELD = TextPattern.of("menu.exp_share.held",
            "Held Item: (?<item>.+)", "Held Item: Exp Share");
    static final TextPattern SHARE = literal("item", "Exp Share");
    static final TextPattern EQUIPPED = literal("equipped", "While equipped in an Exp Share slot");
    static final TextPattern BONUS = literal("bonus", "this pet gains +15% Exp Share rate.");
    static final TextPattern AUTO = literal("auto", "This pet automatically has Exp share!");
    static final TextPattern ONLY = literal("only", "This pet only gains XP on the");
    static final TextPattern ISLE = literal("isle", "Crimson Isle!");
    static final TextPattern BUTTON = literal("button", "Exp Sharing");
    static final TextPattern GAIN = literal("gain", "Let your pets gain Pet Exp without");
    static final TextPattern DEPLOYED = literal("deployed", "them being actively deployed!");
    static final List<TextPattern> RECORDED = List.of(PET, SKILL, HELD, SHARE, EQUIPPED, BONUS, AUTO, ONLY,
            ISLE, BUTTON, GAIN, DEPLOYED);
}
