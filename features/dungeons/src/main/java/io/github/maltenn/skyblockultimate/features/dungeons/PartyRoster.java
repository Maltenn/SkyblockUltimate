package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class PartyRoster {
    /** Source: SkyHanni TabWidget.kt; OBSERVED */
    static final TextPattern SIZE = TextPattern.of("tab.dungeon.party_size", "^Party \\((?<size>[1-5])\\)$",
            "Party (3)");
    /** Source: SkyHanni DungeonApi.kt; OBSERVED */
    static final TextPattern MEMBER = TextPattern.of("tab.dungeon.party_member",
            "^(?:\\[\\d+\\] )?(?:\\[[^\\]]+\\] )?(?<player>\\w{1,16})\\s+[^:()]{0,32}"
                    + "\\((?<role>DEAD|EMPTY|(?:Archer|Berserk|Healer|Mage|Tank)(?: [IVXLCDM0]+)?)\\)$",
            "[312] [MVP+] Player1 ♲ (Mage L)", "[319] Empa_ α (Mage XXXIV)", "[393] [YOUTUBE] Remittal Σ♲ (Mage XL)",
            "[273] Ovi_1 Ӄ (Mage XXXVI)", "[273] Ovi_1 Ӄ (DEAD)", "[VIP] Player2 (Tank XL)", "Player3 (DEAD)", "[88] Player4 (Archer)");

    /** Only when the tab list says so, not while it is unread. */
    static boolean alone(List<String> lines) {
        for (String line : lines) {
            var size = SIZE.compiled().matcher(line.strip());
            if (size.matches()) return size.group("size").equals("1");
        }
        return false;
    }

    static int size(List<String> lines) {
        int count = 0;
        if (lines.isEmpty()) return 1;
        var size = SIZE.compiled().matcher("");
        java.util.regex.Matcher player = null;
        for (String line : lines) {
            String text = line.strip();
            if (size.reset(text).matches()) return Integer.parseInt(size.group("size"));
            if (player == null) player = MEMBER.compiled().matcher("");
            if (player.reset(text).matches() && !player.group("role").equals("EMPTY")) count++;
        }
        return Math.max(1, count);
    }
}
