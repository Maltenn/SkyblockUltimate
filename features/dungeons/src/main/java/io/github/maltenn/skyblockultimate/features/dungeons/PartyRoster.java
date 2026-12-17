package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class PartyRoster {
    static final TextPattern SIZE = TextPattern.of("tab.dungeon.party_size", "^Party \\((?<size>[1-5])\\)$",
            "Party (3)");
    static final TextPattern MEMBER = TextPattern.of("tab.dungeon.party_member",
            "^(?:\\[\\d+\\] )?(?:\\[[A-Za-z+]+\\] )?\\w{1,16}[^\\w:()]{1,16}"
                    + "\\((?<role>DEAD|EMPTY|(?:Archer|Berserk|Healer|Mage|Tank)(?: [IVXLCDM]+)?)\\)$",
            "[312] [MVP+] Player1 ♲ (Mage L)", "[VIP] Player2 (Tank XL)", "Player3 (DEAD)", "[88] Player4 (Archer)");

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
