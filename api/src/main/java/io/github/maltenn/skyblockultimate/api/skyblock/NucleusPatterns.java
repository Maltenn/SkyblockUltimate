package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

@Experimental
public final class NucleusPatterns {
    private static final String GEM = "(?<gem>Jade|Amber|Amethyst|Sapphire|Topaz)";
    public static final TextPattern HEADER = TextPattern.anchored("chat.mining.crystal_found_header",
            "CRYSTAL FOUND", "\\s*✦ CRYSTAL FOUND \\((?<count>[1-5])/5\\)", "  ✦ CRYSTAL FOUND (1/5)");
    public static final TextPattern NAME = TextPattern.anchored("chat.mining.crystal_found_name",
            "Crystal", "\\s*" + GEM + " Crystal", "   Jade Crystal", "Amethyst Crystal",
            "   Amber Crystal", "   Sapphire Crystal", "   Topaz Crystal");
    public static final TextPattern PLACED = TextPattern.anchored("chat.mining.crystal_placed",
            "You placed", "\\s*✦ You placed the " + GEM + " Crystal!.*",
            "✦ You placed the Sapphire Crystal!",
            "✦ You placed the Sapphire Crystal! Keep exploring the Crystal Hollows to find the rest!");
    public static final TextPattern KEEPER = TextPattern.anchored("chat.mining.crystal_keeper",
            "Keeper of Lapis", "\\[NPC] Keeper of Lapis: You found all of the items! Behold\\.\\.\\. the Jade Crystal!",
            "[NPC] Keeper of Lapis: You found all of the items! Behold... the Jade Crystal!");
    public static final TextPattern BUNDLE = TextPattern.of("chat.mining.nucleus_bundle",
            "\\s*(?:You've earned a Crystal Loot Bundle!|CRYSTAL NUCLEUS LOOT BUNDLE.*)\\s*",
            "You've earned a Crystal Loot Bundle!", "  CRYSTAL NUCLEUS LOOT BUNDLE");
    public static final TextPattern NPC = TextPattern.anchored("chat.mining.structure_npc", "[NPC]",
            "\\[NPC] (?<npc>King Yolkar|Kalhuiki Door Guardian|Keeper of (?:Lapis|Diamond|Emerald|Gold)): .+",
            "[NPC] King Yolkar: ...", "[NPC] Kalhuiki Door Guardian: ...", "[NPC] Keeper of Gold: ...");
    public static final TextPattern SHARE = TextPattern.anchored("chat.mining.coords_share", "Party >",
            "Party > (?:\\[[^]]+] )?\\w+: (?iu)(?=.*\\b(?<place>Mines of Divan|Goblin Queen's Den|"
                    + "Jungle Temple|Lost Precursor City|Khazad-d[ûu]m)\\b).*?(?<![\\w.+-])"
                    + "(?:x:\\s*)?(?<x>\\d{3})(?:,\\s*|\\s+)(?:y:\\s*)?(?<y>\\d{2,3})"
                    + "(?:,\\s*|\\s+)(?:z:\\s*)?(?<z>\\d{3})(?![\\w.]).*",
            "Party > [MVP+] name: Khazad-dum 734 64 712", "Party > name: x: 734, y: 64, z: 712 Jungle Temple");
    public static final TextPattern STATUS = TextPattern.of("tab.mining.crystal_status",
            "(?i)[✔✖✓✗]?\\s*(?<status>Placed|Not Found|Missing|Found)", "✔ Placed", "✖ Not Found", "✔ Found");
    public static final List<TextPattern> ALL = List.of(HEADER, NAME, PLACED, KEEPER, BUNDLE, NPC, SHARE, STATUS);

    private NucleusPatterns() {}
}
