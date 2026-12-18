package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.items.SuperpairsPatterns.*;

class SuperpairsPatternsTest {
    @Test void examples() {
        for (var pattern : ALL) for (String example : pattern.examples()) {
            assertTrue(pattern.compiled().matcher(example).matches());
        }
        for (String title : List.of("Superpairs ➜ Stakes", "Superpairs Rewards", "Chronomatron (Metaphysical)",
                "Experimentation Table")) assertFalse(TITLE.compiled().matcher(title).matches());
        for (String name : HIDDEN.examples()) {
            String plain = name.replace("!", "");
            assertTrue(CardKey.hidden(plain));
            assertTrue(CardKey.hidden(plain + "!"));
        }
        assertFalse(CardKey.hidden("Enchanted Book"));
        assertFalse(CardKey.hidden("Remaining Clicks: 3"));
        assertFalse(BOOK.compiled().matcher("Applicable on swords").matches());
    }

    @Test void groups() {
        assertEquals("Metaphysical", TITLE.compiled().matcher("Superpairs (Metaphysical)").replaceFirst("${tier}"));
        assertEquals("22", CLICKS.compiled().matcher("Remaining Clicks: 22").replaceFirst("${clicks}"));
        var book = BOOK.compiled().matcher("Blast Protection VI");
        assertTrue(book.matches());
        assertEquals("Blast Protection VI", book.group("enchant"));
        assertEquals("Guardian", PET.compiled().matcher("[Lvl 1] Guardian").replaceFirst("${pet}"));
    }
}
