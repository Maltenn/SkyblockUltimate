package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.core.overlap.Overlaps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Every feature of ours that the list of doubled ones names exists, with a name for the page. */
class OverlapNamesTest {
    @Test
    void everyFeatureHasAName() throws IOException {
        Set<String> named = new HashSet<>();
        try (var files = Files.walk(Path.of(".."))) {
            for (Path file : files.filter(f -> f.endsWith("lang/en_us.json") && f.toString().contains("src")).toList()) {
                named.addAll(JsonParser.parseString(Files.readString(file)).getAsJsonObject().keySet());
            }
        }
        assertEquals(List.of(), Overlaps.table().stream().map(Overlaps.Row::feature).distinct()
                .filter(id -> !named.contains("skyblockultimate.feature." + id)).toList());
    }
}
