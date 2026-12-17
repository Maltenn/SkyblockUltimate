package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class PartyRoster {
    /** Source: SkyHanni TabWidget.kt; OBSERVED */
    static final TextPattern SIZE = TextPattern.of("tab.dungeon.party_size", "^Party \\((?<size>[1-5])\\)$",
            "Party (3)");
    /** Source: SkyHanni DungeonApi.kt; OBSERVED */
    static final TextPattern MEMBER = TextPattern.of("tab.dungeon.party_member",
            "^(?:\\[\\d+\\] )?(?:\\[[^\\]]+\\] )?\\w{1,16}\\s+[^:()]{0,32}"
                    + "\\((?<role>DEAD|EMPTY|(?:Archer|Berserk|Healer|Mage|Tank)(?: [IVXLCDM0]+)?)\\)$",
            "[312] [MVP+] Player1 ♲ (Mage L)", "[319] Empa_ α (Mage XXXIV)", "[393] [YOUTUBE] Remittal Σ♲ (Mage XL)",
            "[273] Ovi_1 Ӄ (Mage XXXVI)", "[273] Ovi_1 Ӄ (DEAD)", "[VIP] Player2 (Tank XL)", "Player3 (DEAD)", "[88] Player4 (Archer)");

    static int size(List<String> lines) {
        int count = 0;
        for (String line : lines) {
            var size = SIZE.compiled().matcher(line.strip());
            if (size.matches()) return Integer.parseInt(size.group("size"));
            var player = MEMBER.compiled().matcher(line.strip());
            if (player.matches() && !player.group("role").equals("EMPTY")) count++;
        }
        return Math.max(1, count);
    }
}
