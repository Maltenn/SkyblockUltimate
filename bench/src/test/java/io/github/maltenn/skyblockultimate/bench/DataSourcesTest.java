package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Tables in the jar are not taken from a wiki under a non-commercial licence: docs/research/data-sources.md. */
class DataSourcesTest {
    private static final Pattern WIKI = Pattern.compile("minecraft\\.wiki|Minecraft Wiki|\\bMCW\\b");
    /** Tables with single facts from there, each named in its own file and in the doc, and the game's own task names. */
    private static final Set<String> SINGLE_FACTS =
            Set.of("area_places.csv", "chapters.tsv", "damage_attributes.tsv", "damage_weapons.tsv",
                    "fossil_muncher.csv", "inferno_minion.tsv", "reforge_jobs.tsv");

    @Test
    void tablesNameNoNonCommercialWiki() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("settings.gradle"))) root = root.getParent();
        Set<String> named = new TreeSet<>();
        int read = 0;
        for (String top : new String[] {"features", "core", "domain"}) {
            try (var files = Files.walk(root.resolve(top))) {
                for (Path file : (Iterable<Path>) files.filter(DataSourcesTest::table)::iterator) {
                    read++;
                    if (WIKI.matcher(Files.readString(file)).find()) named.add(file.getFileName().toString());
                }
            }
        }
        assertTrue(read > 50, "tables found: " + read);
        assertEquals(new TreeSet<>(SINGLE_FACTS), named, "see docs/research/data-sources.md");
    }

    private static boolean table(Path file) {
        String path = file.toString().replace('\\', '/');
        return path.contains("/src/main/resources/") && path.matches(".*\\.(csv|tsv|json)");
    }
}
