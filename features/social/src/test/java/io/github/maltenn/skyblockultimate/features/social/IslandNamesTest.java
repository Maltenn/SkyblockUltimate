package io.github.maltenn.skyblockultimate.features.social;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;

class IslandNamesTest {
    /** Names a copy of the data from before the game renamed the island still has. */
    private static final Map<String, String> FORMER = Map.of("gold_mine", "Gold Mine");

    @Test void dataset() throws IOException {
        Path file = Path.of(System.getProperty("user.dir"), "../../data/datasets/islands/v1/islands.json").normalize();
        assertTrue(Files.isRegularFile(file), "Missing island dataset " + file);
        for (var row : JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonArray("islands")) {
            var island = row.getAsJsonObject();
            String id = island.get("id").getAsString();
            String name = island.get("name").getAsString();
            if (!name.equals(FORMER.get(id))) assertEquals(name, IslandNames.name(id));
        }
        assertEquals("Golemforge", IslandNames.name("gold_mine"));
        assertEquals("Foo Bar", IslandNames.name("foo_bar"));
    }
}
