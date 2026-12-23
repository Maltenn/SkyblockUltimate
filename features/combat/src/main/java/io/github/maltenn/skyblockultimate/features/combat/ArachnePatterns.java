package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ArachnePatterns {
    private static final String NAME = "Arachne(?:'s (?:Keeper|Brood))?";
    private static final String BOSS = "\\s*\\[BOSS] Arachne: ";

    /** Source: SkyHanni MobHighlight.kt and ArachneMinisNametagHider.kt; OBSERVED */
    static final TextPattern FAMILY = TextPattern.of("mob.combat.arachne_family",
            "(?<kind>" + NAME + ")", "Arachne", "Arachne's Keeper", "Arachne's Brood");

    /** Source: SkyHanni ArachneKillTimer.kt; OBSERVED */
    static final TextPattern START = TextPattern.anchored("chat.combat.arachne_start", "[BOSS] Arachne:",
            BOSS + "(?:(?<calling>A befitting welcome!)|(?<crystal>With your sacrifice\\.))\\s*",
            "[BOSS] Arachne: A befitting welcome!", "[BOSS] Arachne: With your sacrifice.");

    /** Source: SkyHanni ArachneChatMessageHider.kt (chat.arachne.spawn); OBSERVED */
    static final TextPattern AWAKENING = TextPattern.anchored("chat.combat.arachne_awakening", "[BOSS] Arachne:",
            BOSS + "(?:The Era of Spiders begins now\\.|Ahhhh\\.\\.\\.A Calling\\.\\.\\.)\\s*",
            "[BOSS] Arachne: The Era of Spiders begins now.", "[BOSS] Arachne: Ahhhh...A Calling...");

    /** Source: SkyHanni ArachneChatMessageHider.kt (chat.arachne.venom); OBSERVED */
    static final TextPattern VENOM = TextPattern.anchored("chat.combat.arachne_venom", "Venom Shot",
            "\\s*(?<source>" + NAME + ") used Venom Shot on you hitting you for (?<damage>[\\d.,]+)"
                    + " damage and infecting you with venom\\.\\s*",
            "Arachne's Keeper used Venom Shot on you hitting you for 87.7 damage and infecting you with venom.",
            "Arachne used Venom Shot on you hitting you for 58 damage and infecting you with venom.",
            "Arachne's Brood used Venom Shot on you hitting you for 19.8 damage and infecting you with venom.");

    /** Source: no reference, wiki snapshot docs/game/combat-slayers.md; UNVERIFIED */
    static final TextPattern BORED = TextPattern.anchored("chat.combat.arachne_bored", "feeble attempt",
            "\\s*(?:\\[BOSS] Arachne: )?Arachne is bored with your feeble attempt!\\s*",
            "Arachne is bored with your feeble attempt!");

    /** The line that closes her result. Source: SkyHanni ArachneChatMessageHider.kt; OBSERVED */
    static final TextPattern BAR = TextPattern.anchored("chat.combat.arachne_bar", "▬▬▬▬",
            "\\s*▬{20,80}\\s*", "▬".repeat(64));

    /** Source: no reference; UNVERIFIED */
    static final TextPattern FINAL_BLOW = TextPattern.anchored("chat.combat.arachne_final_blow", "final blow",
            "\\s*(?:\\[[^\\]]{1,16}] )*(?<player>\\w{1,22}) dealt the final blow[.!]\\s*",
            "            [MVP+] Alex dealt the final blow.");

    static final List<TextPattern> ALL = List.of(FAMILY, START, AWAKENING, VENOM, BORED, BAR, FINAL_BLOW);
}
