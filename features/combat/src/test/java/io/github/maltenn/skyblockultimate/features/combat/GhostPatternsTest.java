package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.GhostPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.regex.Matcher;
import org.junit.jupiter.api.Test;

class GhostPatternsTest {
    private static Matcher match(TextPattern pattern, String text) {
        Matcher matcher = pattern.compiled().matcher(text);
        assertTrue(matcher.matches(), text);
        return matcher;
    }

    @Test
    void examplesAndGroups() {
        ALL.forEach(pattern -> pattern.examples().forEach(text -> match(pattern, text)));
        assertEquals("210", match(DROP, "RARE DROP! Sorrow (+210% \uE01A Magic Find)").group("mf"));
        assertEquals("183", match(DROP, "RARE DROP! Plasma (+183\uE01A Magic Find)").group("mf"));
        assertEquals("1,187", match(COMBO,
                "Your Kill Combo has expired! You reached a 1,187 Kill Combo!").group("combo"));
        assertEquals("29,614", match(BESTIARY, "Ghost 21: 29,614/40,000").group("kills"));
    }

    /** Volta, Boots, icon-free and Roman variants built from SkyHanni's shape, pending recording. */
    @Test
    void variants() {
        assertEquals("183", match(DROP, "RARE DROP! Sorrow (+183 Magic Find)").group("mf"));
        assertNull(match(DROP, "RARE DROP! Volta").group("mf"));
        assertEquals("Ghostly Boots", match(DROP, "RARE DROP! Ghostly Boots (+208% ✯ Magic Find)").group("item"));
        match(DROP, "\uE01A RARE DROP! Volta");
        match(BESTIARY, "Ghost 15: 12,449/12,500");
        for (String line : List.of("Ghost 25: MAX", "Ghost XXV: MAX")) {
            Matcher m = match(BESTIARY, line);
            assertEquals("MAX", m.group("max"));
            assertNull(m.group("kills"));
        }
    }

    @Test
    void unrelatedLines() {
        for (String line : List.of("RARE DROP! Enchanted Book (+208% ✯ Magic Find)", "RARE DROP! Sorrowful Thing",
                "[MVP+] Someone: RARE DROP! Sorrow (+210% \uE01A Magic Find)", "VERY RARE DROP! Sorrow",
                "CRAZY RARE DROP! Plasma", "Your Kill Combo has expired! You reached a Kill Combo!", "+50 Kill Combo",
                "The ghost's death materialized 999 coins from the mists!", "Ghost: 29,614/40,000",
                "Ghostly Bat 3: 10/50", "Zombie 21: 29,614/40,000", "The Mist Gate", "Mist")) {
            assertTrue(ALL.stream().noneMatch(p -> p.compiled().matcher(line).matches()), line);
        }
    }
}
