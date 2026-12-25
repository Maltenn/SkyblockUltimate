package io.github.maltenn.skyblockultimate.domain.command;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RecipeCommandTest {
    private final Map<String, String> items = Map.of("ASPECT_OF_THE_END", "aspect of the end",
            "SYPHON_7", "drain vii", "ROD_OF_LEGENDS", "rod of legends");

    private String send(String command) {
        return RecipeCommand.repair(command, items::containsKey, name -> items.entrySet().stream()
                .filter(e -> e.getValue().equals(name.toLowerCase(Locale.ROOT))).map(Map.Entry::getKey).findFirst().orElse(null));
    }

    @Test
    void takesAnyCaseTheNameAndAPage() {
        for (String typed : new String[]{"aspect of the end", "aspect_of_the_end", "ASPECT_OF_THE_END", "Aspect of the End"}) {
            assertEquals("viewrecipe ASPECT_OF_THE_END", send("viewrecipe " + typed));
            assertEquals("viewrecipe ASPECT_OF_THE_END 2", send("viewrecipe " + typed + " 2"));
        }
        assertEquals("viewrecipe SYPHON_7", send("viewrecipe syphon 7"), "a number of the id is no page");
        assertEquals("viewrecipe SYPHON_7", send("ViewRecipe Drain VII"));
    }

    @Test
    void leavesTheRestAlone() {
        for (String command : new String[]{"viewrecipe", "viewrecipe nothing here", "viewrecipe nothing 2", "recipe aspect of the end", "warp hub"}) {
            assertEquals(command, send(command));
        }
    }
}
