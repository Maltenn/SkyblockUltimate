package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Symbols;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PicturesTest {
    @Test
    void everyRowIsAPicture() {
        int[] rows = {0};
        Pictures.ids().forEach(id -> rows[0]++);
        assertTrue(rows[0] > 1000);
        for (String id : Pictures.ids()) {
            assertTrue(Pictures.of(id).isPresent(), id);
            assertTrue(Pictures.of(id).orElseThrow().item().startsWith("minecraft:"), id);
        }
    }

    @Test
    void whatHypixelsListLeavesOutHasItsRealFace() {
        for (String id : List.of("PET:BEE", "BEE;4", "PET:ENDER_DRAGON:SOME_SKIN", "ESSENCE_WITHER", "SKYBLOCK_PEST",
                "KUUDRA_TIER_KEY", "MENU_QUIVER", "SKYBLOCK_FOSSIL_DUST")) {
            assertTrue(Pictures.of(id).isPresent(), id);
        }
        assertEquals(Optional.empty(), Pictures.of("NOTHING_LIKE_IT"));
    }

    /** One currency beside another never stands as a bare word: Marc's scoreboard in the Garden, 2026-12-29. */
    @Test
    void theScoreboardsCurrenciesHaveTheirSymbols() {
        for (String word : List.of("Purse", "Piggy", "Bits", "Brass", "Sowdust", "Motes", "North Stars", "Pelts",
                "GOLD medals", "SILVER medals", "BRONZE medals", "\u273f Sowdust")) {
            assertTrue(Symbols.of(word).isPresent(), word);
        }
        assertEquals(Optional.empty(), Symbols.of("Cleanup"));
        assertEquals(Optional.empty(), Symbols.of("12:40"));
        Symbols.all().forEach((word, icon) -> {
            String last = icon.substring(icon.lastIndexOf('|') + 1).replace(Element.ItemIcon.GLINT, "");
            assertTrue(last.startsWith("minecraft:") || last.equals(Ui.COIN) || last.equals(Ui.SOWDUST)
                    || Pictures.has(last) || last.equals("SOULFLOW"), word + " " + icon);
        });
    }
}
