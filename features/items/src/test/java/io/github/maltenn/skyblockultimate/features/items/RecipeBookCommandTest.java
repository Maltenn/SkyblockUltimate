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
            assertEquals("The filters are @craft, @forge, @npc, @kat, @drop and @now, like /sbu recipe @forge drill", RecipeBookCommand.run(text).error());
    }
}
