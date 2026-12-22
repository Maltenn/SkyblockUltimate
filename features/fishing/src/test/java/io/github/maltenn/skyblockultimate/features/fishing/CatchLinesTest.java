package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import org.junit.jupiter.api.Test;

class CatchLinesTest {
    private final CatchLines lines = new CatchLines(TextPattern::compiled);

    @Test
    void allCatalogueWordingsResolveWithAndWithoutInlineHook() {
        for (var species : SeaCreatureCatalog.all()) {
            for (String line : species.messages()) {
                assertEquals(new CatchLines.Hit(species, false), lines.creature(line).orElseThrow(), line);
                assertEquals(new CatchLines.Hit(species, true),
                        lines.creature("Double Hook! " + line).orElseThrow(), line);
                assertFalse(lines.cancels(line), line);
            }
        }
    }

    @Test
    void ignoresUnrelatedLinesAndSeparatesHookVariants() {
        for (String line : List.of("GOOD CATCH! You caught a Raw Fish!",
                "TROPHY FISH! You caught Lavahorse SILVER!", "Party > [MVP+] Someone: Gross! A Sea Leech!",
                "x".repeat(300))) {
            assertTrue(lines.creature(line).isEmpty());
        }
        assertFalse(SeaCreatureSpecies.DOUBLE_HOOK_ALT.compiled().matcher("It's a Double Hook!").matches());
        for (String line : List.of("Woah! A Double Hook!", "Whoa! A Double Hook!")) {
            assertTrue(lines.doubleHook(line));
            assertFalse(SeaCreatureSpecies.DOUBLE_HOOK.compiled().matcher(line).matches());
        }
    }

    @Test
    void rarityAndCountHaveDistinctStyles() {
        var hydra = lines.creature("The Water Hydra has come to test your strength.").orElseThrow();
        var spans = CatchLines.spans(hydra.species(), true);
        assertEquals(List.of(new ChatFilter.Span("Caught ", 0xAAAAAA, false),
                new ChatFilter.Span("2× ", 0xFFFF55, true),
                new ChatFilter.Span("Water Hydra", 0xFF55FF, true)), spans);
        assertEquals("Caught 2× Water Hydra", ChatFilter.Decision.styled(spans, "").replacement().orElseThrow());
        var squid = lines.creature("A Squid appeared.").orElseThrow();
        assertEquals(new ChatFilter.Span("Squid", 0xFFFFFF, false), CatchLines.spans(squid.species(), false).getLast());
    }
}
