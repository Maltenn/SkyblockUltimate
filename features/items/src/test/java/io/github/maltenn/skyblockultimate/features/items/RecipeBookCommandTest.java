package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import org.junit.jupiter.api.Test;

class RecipeBookCommandTest {
    @Test void parsesMultiWordAndEmptyBrowse() {
        assertEquals(new RecipeBookCommand("Golden Plate", true, RecipeKind.FORGE, ""),
                RecipeBookCommand.run("  @Forge   uses:Golden Plate "));
        assertEquals(new RecipeBookCommand("", false, null, ""), RecipeBookCommand.run(""));
    }

    @Test void rejectsUnknownAndConflictingFilters() {
        for (String text : new String[]{"@craft @kat", "@bazaar"})
            assertEquals("The filters are @craft, @forge, @npc, @kat, @drop, @now and @profit, like /sbu recipe @forge drill", RecipeBookCommand.run(text).error());
    }

    @Test void profitGoesAloneOrWithTheForge() {
        var plain = RecipeBookCommand.run("@profit enchanted");
        assertTrue(plain.profit() && plain.listed() && plain.kind() == RecipeKind.CRAFTING, plain.toString());
        assertEquals("enchanted", plain.query());
        assertEquals(RecipeKind.FORGE, RecipeBookCommand.run("@forge @profit").kind());
        assertEquals(RecipeKind.FORGE, RecipeBookCommand.run("@profit @forge plate").kind());
        for (String text : new String[]{"@profit @now", "@profit @npc", "@profit uses:gem", "@drop @profit"})
            assertFalse(RecipeBookCommand.run(text).error().isEmpty(), text);
    }
}
