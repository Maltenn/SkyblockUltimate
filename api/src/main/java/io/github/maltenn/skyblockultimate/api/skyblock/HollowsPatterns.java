package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;


/** Named Crystal Hollows areas and local witnesses. */
@Experimental
public final class HollowsPatterns {
    private HollowsPatterns() {}

    public static final TextPattern AREA = TextPattern.of("area.mining.hollows_place",
            "(?<place>Jungle Temple|Mines of Divan|Goblin Queen's Den|Lost Precursor City|Khazad-dûm|Fairy Grotto|Dragon's Lair)",
            "Jungle Temple", "Mines of Divan", "Goblin Queen's Den", "Lost Precursor City", "Khazad-dûm",
            "Fairy Grotto", "Dragon's Lair");
    public static final TextPattern NPC = TextPattern.anchored("chat.mining.hollows_npc", "[NPC]",
            "\\[NPC] (?<npc>Golden Dragon|Odawa|Xalx): .+",
            "[NPC] Golden Dragon: ...", "[NPC] Odawa: ...", "[NPC] Xalx: ...");
    public static final TextPattern CORLEONE = TextPattern.of("mob.mining.corleone", "Boss Corleone", "Boss Corleone");
    public static final List<TextPattern> ALL = List.of(AREA, NPC, CORLEONE);
}
