package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class PartyRosterTest {
    private int size(String... lines) {
        return PartyRoster.size(List.of(lines));
    }

    @Test
    void headerOrMembers() {
        assertEquals(5, size("Player3 (DEAD)", "Party (5)"));
        assertEquals(4, size("[312] [MVP+] Player1 ♲ (Mage L)", "[VIP] Player2 (Tank XL)",
                "Player3 (DEAD)", "[88] Player4 (Archer)", "Player5 (EMPTY)"));
        assertEquals(1, size("Party (6)", "Nobody (EMPTY)"));
    }

    @Test
    void unrelatedLines() {
        for (String line : List.of("Water Board: [✔]", "Puzzles: (3)", "Party (2)", "The Catacombs (F7)",
                "Cleared: 2% (10)", "[M] Player1 1,234❤", "junk", "MoreThanSixteenCharacters (Mage)")) {
            assertFalse(PartyRoster.MEMBER.compiled().matcher(line).matches(), line);
        }
    }
}
