package io.github.maltenn.skyblockultimate.features.social;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class IslandNamesTest {
    @Test void dataset() throws IOException {
        Path file = Path.of(System.getProperty("user.dir"), "../../data/datasets/islands/v1/islands.json").normalize();
        assertTrue(Files.isRegularFile(file), "Missing island dataset " + file);
        for (var row : JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonArray("islands")) {
            var island = row.getAsJsonObject();
            assertEquals(island.get("name").getAsString(), IslandNames.name(island.get("id").getAsString()));
        }
        assertEquals("Foo Bar", IslandNames.name("foo_bar"));
    }
}
