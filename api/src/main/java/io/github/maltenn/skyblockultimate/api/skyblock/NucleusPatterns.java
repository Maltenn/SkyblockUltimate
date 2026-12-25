package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

@Experimental
public final class NucleusPatterns {
    /** Source: SkyHanni CrystalNucleusChatFilter.kt (filter.crystalnucleus.precursor.submitted); OBSERVED */
    public static final TextPattern PROFESSOR = TextPattern.anchored("chat.mining.professor_part", "Professor Robot",
            "\\[NPC] Professor Robot: (?:Thanks for bringing me the (?<part>.+?)! Bring me (?<left>\\d|one) more components?(?<task> to fix the giant!)?.*"
                    + "|(?<all>You've brought me all of the components)(?<ending>!|[.]{3} I think[?] To be honest, I kind of lost count[.]{3})?.*"
                    + "|(?<wait>Wait a minute\\. This will work just fine\\.).*)",
            "[NPC] Professor Robot: Thanks for bringing me the Synthetic Heart! Bring me 5 more components to fix the giant!",
            "[NPC] Professor Robot: Thanks for bringing me the Robotron Reflector! Bring me 5 more components to fix the giant!",
            "[NPC] Professor Robot: Thanks for bringing me the Superlite Motor! Bring me 4 more components to fix the giant!",
            "[NPC] Professor Robot: Thanks for bringing me the Synthetic Heart! Bring me 3 more components to fix the giant!",
            "[NPC] Professor Robot: Thanks for bringing me the FTX 3070! Bring me 2 more components to fix the giant!",
            "[NPC] Professor Robot: Thanks for bringing me the Electron Transmitter! Bring me one more component to fix the giant!",
            "[NPC] Professor Robot: You've brought me all of the components!",
            "[NPC] Professor Robot: You've brought me all of the components... I think? To be honest, I kind of lost count...",
            "[NPC] Professor Robot: Wait a minute. This will work just fine.");

    /** Source: SkyHanni CrystalNucleusChatFilter.kt; OBSERVED */
    public static final TextPattern VAULT = TextPattern.anchored("chat.mining.nucleus_vault", "Nucleus Vault",
            "\\s*Pick it up near the Nucleus Vault!\\s*", "Pick it up near the Nucleus Vault!");
    /** Source: SkyHanni CrystalNucleusChatFilter.kt; OBSERVED */
    public static final TextPattern EXPLORE = TextPattern.anchored("chat.mining.crystal_explore", "Keep exploring",
            "\\s*Keep exploring the Crystal Hollows to find the rest!\\s*",
            "  Keep exploring the Crystal Hollows to find the rest!");

    private static final String GEM = "(?<gem>Jade|Amber|Amethyst|Sapphire|Topaz)";
    /** Source: SkyHanni CrystalNucleusChatFilter.kt; OBSERVED */
    public static final TextPattern HEADER = TextPattern.anchored("chat.mining.crystal_found_header",
            "CRYSTAL FOUND", "\\s*✦ CRYSTAL FOUND \\((?<count>[1-5])/5\\)\\s*", "  ✦ CRYSTAL FOUND (1/5)",
            " ".repeat(23) + "✦ CRYSTAL FOUND (1/5)");
    /** Source: SkyHanni CrystalNucleusChatFilter.kt (centred, may carry trailing padding); OBSERVED */
    public static final TextPattern NAME = TextPattern.anchored("chat.mining.crystal_found_name",
            "Crystal", "\\s*" + GEM + " Crystal\\s*", "   Jade Crystal", "Amethyst Crystal",
            "   Amber Crystal", "   Sapphire Crystal", "   Topaz Crystal",
            " ".repeat(30) + "Amethyst Crystal", " ".repeat(32) + "Amber Crystal", "   Jade Crystal   ");
    /** Source: SkyHanni CrystalNucleusChatFilter.kt; OBSERVED */
    public static final TextPattern PLACED = TextPattern.anchored("chat.mining.crystal_placed",
            "You placed", "\\s*✦ You placed the " + GEM + " Crystal!.*",
            "✦ You placed the Sapphire Crystal!",
            "✦ You placed the Sapphire Crystal! Keep exploring the Crystal Hollows to find the rest!");
    /** Source: SkyHanni CrystalNucleusChatFilter.kt; OBSERVED */
    public static final TextPattern KEEPER = TextPattern.anchored("chat.mining.crystal_keeper",
            "Keeper of Lapis", "\\[NPC] Keeper of Lapis: You found all of the items! Behold\\.\\.\\. the Jade Crystal!",
            "[NPC] Keeper of Lapis: You found all of the items! Behold... the Jade Crystal!");
    /**
     * Source: SkyHanni CrystalNucleusApi.kt (the "LOOT BUNDLE" banner); OBSERVED. The "You've earned"
     * alternative has no reference.
     */
    public static final TextPattern BUNDLE = TextPattern.of("chat.mining.nucleus_bundle",
            "\\s*(?:You've earned a Crystal Loot Bundle!|CRYSTAL NUCLEUS LOOT BUNDLE.*)\\s*",
            "You've earned a Crystal Loot Bundle!", "  CRYSTAL NUCLEUS LOOT BUNDLE");
    /** Source: SkyHanni CrystalNucleusChatFilter.kt, Skyblocker MiningLocationLabel.java; OBSERVED */
    public static final TextPattern NPC = TextPattern.anchored("chat.mining.structure_npc", "[NPC]",
            "\\[NPC] (?<npc>King Yolkar|Kalhuiki Door Guardian|Keeper of (?:Lapis|Diamond|Emerald|Gold)): .+",
            "[NPC] King Yolkar: ...", "[NPC] Kalhuiki Door Guardian: ...", "[NPC] Keeper of Gold: ...",
            "[NPC] King Yolkar: *rumble* *rumble*",
            "[NPC] King Yolkar: Bring me back a Goblin Egg of any type and we can teach her a lesson!",
            "[NPC] King Yolkar: This egg will help me stomach my pain.",
            "[NPC] Keeper of Gold: Excellent! You have returned the Scavenged Golden Hammer to its rightful place!",
            "[NPC] Keeper of Emerald: Excellent! You have returned the Scavenged Emerald Hammer to its rightful place!",
            "[NPC] Keeper of Diamond: Excellent! You have returned the Scavenged Diamond Axe to its rightful place!",
            "[NPC] Keeper of Lapis: You found all of the items! Behold... the Jade Crystal!");
    /** OBSERVED coordinate forms from Skyblocker CrystalsLocationManagerTest and SkyHanni PlayerChatManager party prefix. */
    public static final TextPattern SHARE = TextPattern.anchored("chat.mining.coords_share", "Party >",
            "Party > (?:\\[[^]]+] )?(?<sender>\\w+)(?: [^\\w\\s:])?: (?iu)(?=.*?\\b(?<place>Lost Precursor City|Goblin Queen'?s Den|"
                    + "Mines of Divan|Precursor City|Dragon'?s Lair|Goblin Queen|Jungle Temple|Queen'?s Den|"
                    + "Fairy Grotto|Key Guardian|King Yolkar|Goblin King|Khazad-d[ûu]m|Precursor|Corleone|"
                    + "Temple|Khazad|Grotto|Yolkar|Divan|Odawa|City|Lair|Xalx)\\b).*?(?<![\\w.+-])"
                    + "(?:x:?\\s*)?(?<x>\\d{3})(?:,\\s*|\\s+)(?:y:?\\s*)?(?<y>\\d{2,3})"
                    + "(?:,\\s*|\\s+)(?:z:?\\s*)?(?<z>\\d{3})(?![\\w.]).*",
            "Party > [MVP+] Alice: Jungle Temple x512 y70 z512", "Party > Bob: grotto 512,70,512",
            "Party > Bob: Fairy Grotto 512, 70, 512",
            "Party > [VIP] Carol: [Skyblocker] Dragon's Lair: 300, 120, 700",
            "Party > [MVP++] Erin ✦: Fairy Grotto 512 70 512",
            "Party > Dan: x: 512, y: 70, z: 512 | Odawa",
            "Party > [MVP+] name: Khazad-dum 734 64 712", "Party > name: x: 734, y: 64, z: 712 Jungle Temple");
    /**
     * Source: Skyblocker WishingCompassSolver.java ("✖ Not Found") and SkyblockAPI CrystalType.kt ("✖ Not Placed": held,
     * not placed yet); OBSERVED. Found and Placed have no reference.
     */
    public static final TextPattern STATUS = TextPattern.of("tab.mining.crystal_status",
            "(?i)[✔✖✓✗]?\\s*(?<status>Not Placed|Placed|Not Found|Missing|Found)", "✔ Placed", "✖ Not Found", "✔ Found",
            "✖ Not Placed");
    public static final List<TextPattern> ALL = List.of(HEADER, NAME, PLACED, KEEPER, BUNDLE, NPC, SHARE, STATUS, EXPLORE, VAULT, PROFESSOR);

    private NucleusPatterns() {}
}
