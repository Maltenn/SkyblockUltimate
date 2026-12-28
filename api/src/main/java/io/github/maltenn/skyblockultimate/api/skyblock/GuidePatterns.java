package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Game text that says a step of a guide for new players is done. */
@Experimental
public final class GuidePatterns {
    private static final String SKILL =
            "(?<skill>Farming|Mining|Combat|Fishing|Foraging|Enchanting|Alchemy|Carpentry|Taming|Hunting)";

    /** Source: SkyHanni CrystalNucleusChatFilter.kt, as {@code chat.channel.npc}; OBSERVED */
    public static final TextPattern NPC = TextPattern.anchored("chat.world.guide_npc", "[NPC] ",
            "\\[NPC] (?<npc>[A-Za-z0-9'. -]{1,32}?): .+", "[NPC] Mort: Good luck.", "[NPC] Bazaar Agent: Hello!");
    /**
     * What Ike says before he takes the player on: his question, and where he sends who has not talked to Michael.
     * Source: no reference (the wiki's page on Ike); UNVERIFIED
     */
    public static final TextPattern IKE_NOT_YET = TextPattern.anchored("chat.world.guide_ike_not_yet", "[NPC] Ike: ",
            "\\[NPC] Ike: (?:You heard what Michael said about Mob Types\\?|Then go talk to him, bro\\.)",
            "[NPC] Ike: Then go talk to him, bro.", "[NPC] Ike: You heard what Michael said about Mob Types?");
    /** Source: SkyHanni SkillApi.kt skill.tab.*, as {@code tab.profile.skill}; OBSERVED */
    public static final TextPattern TAB_SKILL = TextPattern.of("tab.world.guide_skill",
            " *" + SKILL + " +(?<level>[0-9]{1,3}) *: *.+",
            " Farming 35: 12.4%", " Farming 60: MAX", " Mining 14: 22,922/75k");
    /** Source: SkyHanni SkillApi.kt, Your Skills, as {@code menu.profile.skill}; OBSERVED */
    public static final TextPattern MENU_SKILL = TextPattern.of("menu.world.guide_skill",
            SKILL + " (?<level>[IVXL]{1,8}|[0-9]{1,3})", "Mining LIV", "Farming 60", "Taming XXIV");

    /** Source: SkyHanni SlayerApi.kt, as {@code chat.combat.slayer_started}; OBSERVED, and in our own recordings */
    public static final TextPattern SLAYER_STARTED = TextPattern.anchored("chat.world.guide_slayer_started",
            "SLAYER QUEST STARTED!", "\\s*SLAYER QUEST STARTED!\\s*", "  SLAYER QUEST STARTED!");
    /** Source: Skyblocker SlayerManager.java, as {@code chat.combat.slayer_boss_slain}; OBSERVED, and in our own recordings */
    public static final TextPattern SLAYER_DONE = TextPattern.anchored("chat.world.guide_slayer_done", "SLAYER ",
            "\\s*(?:NICE! SLAYER BOSS SLAIN!|SLAYER QUEST COMPLETE!)\\s*", "  SLAYER QUEST COMPLETE!", "  NICE! SLAYER BOSS SLAIN!");
    /** Source: SkyHanni KuudraApi.kt, as {@code chat.combat.kuudra_down}; OBSERVED */
    public static final TextPattern KUUDRA_DOWN = TextPattern.anchored("chat.world.guide_kuudra_down", "KUUDRA DOWN!",
            "\\s*KUUDRA DOWN!\\s*", "KUUDRA DOWN!", "    KUUDRA DOWN!  ");

    public static final List<TextPattern> ALL = List.of(NPC, IKE_NOT_YET, TAB_SKILL, MENU_SKILL, SLAYER_STARTED, SLAYER_DONE, KUUDRA_DOWN);

    private GuidePatterns() {}

    /** Whether this line of an NPC ({@link #NPC}) says that the talk has not happened yet, so it counts for nothing. */
    public static boolean notYet(SkyblockState state, TextMatch said) {
        return state.compiled(IKE_NOT_YET).matcher(said.text()).matches();
    }

    /** {@code XIV} or {@code 14}. */
    public static int level(String token) {
        if (Character.isDigit(token.charAt(0))) return Integer.parseInt(token);
        int sum = 0, last = 0;
        for (int i = token.length() - 1; i >= 0; i--) {
            int n = switch (token.charAt(i)) { case 'L' -> 50; case 'X' -> 10; case 'V' -> 5; default -> 1; };
            sum += n < last ? -n : n;
            last = n;
        }
        return sum;
    }
}
