package io.github.maltenn.skyblockultimate.features.dungeons;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** The rows of a table in {@code data/dungeons}, without its header lines. */
final class PuzzleData {
    private PuzzleData() {
    }

    static List<String[]> rows(String table) {
        try (var in = PuzzleData.class.getResourceAsStream("/data/dungeons/" + table + ".csv")) {
            if (in == null) return List.of();
            return new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines()
                    .filter(row -> !row.startsWith("#") && !row.isBlank()).map(row -> row.split(",", -1)).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
