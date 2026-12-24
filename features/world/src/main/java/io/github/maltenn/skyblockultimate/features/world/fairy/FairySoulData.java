package io.github.maltenn.skyblockultimate.features.world.fairy;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;

record FairySoulData(String notice, String revision, int max, Map<String, List<Pos>> islands, int skipped) {
    static final FairySoulData EMPTY = new FairySoulData("", "", 0, Map.of(), 0);

    record Pos(int x, int y, int z) {
        Pos {
            if (x < -10000 || x > 10000 || z < -10000 || z > 10000 || y < -64 || y > 319)
                throw new IllegalArgumentException("Position outside island bounds");
        }
        String key() { return x + "," + y + "," + z; }
        Vec3 center() { return new Vec3(x + .5, y + .5, z + .5); }
        double squared(Vec3 feet) {
            double dx = x + .5 - feet.x(), dy = y + .5 - feet.y(), dz = z + .5 - feet.z();
            return dx * dx + dy * dy + dz * dz;
        }
        double squared(Pos other) {
            double dx = x - other.x, dy = y - other.y, dz = z - other.z;
            return dx * dx + dy * dy + dz * dz;
        }
    }

    private static class Bundle {
        static final CompletableFuture<FairySoulData> LOAD = CompletableFuture.supplyAsync(
                () -> load("/data/world/fairy_souls.json"));
    }

    static CompletableFuture<FairySoulData> bundled() { return Bundle.LOAD; }

    static FairySoulData load(String resource) {
        try (var input = FairySoulData.class.getResourceAsStream(resource)) {
            if (input == null) return EMPTY;
            var root = JsonParser.parseString(new String(input.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            String notice = root.get("notice").getAsString();
            String revision = root.get("revision").getAsString();
            int max = number(root.get("max"));
            if (notice.isBlank() || revision.isBlank() || max <= 0) return EMPTY;
            Map<String, List<Pos>> islands = new TreeMap<>();
            int skipped = 0;
            for (var entry : root.getAsJsonObject("islands").entrySet()) {
                String id = Islands.id(entry.getKey());
                if (!entry.getValue().isJsonArray() || id.equals("dungeon") || id.equals("kuudras_hollow")) {
                    skipped++;
                    continue;
                }
                var points = new LinkedHashSet<Pos>();
                for (var row : entry.getValue().getAsJsonArray()) {
                    try {
                        var xyz = row.getAsJsonArray();
                        if (xyz.size() != 3 || !points.add(new Pos(number(xyz.get(0)), number(xyz.get(1)),
                                number(xyz.get(2))))) skipped++;
                    } catch (IllegalStateException | IllegalArgumentException malformed) {
                        skipped++;
                    }
                }
                if (!points.isEmpty()) islands.put(id, List.copyOf(points));
            }
            return new FairySoulData(notice, revision, max, Map.copyOf(islands), skipped);
        } catch (IOException | RuntimeException invalid) {
            return EMPTY;
        }
    }

    private static int number(JsonElement part) {
        if (!part.isJsonPrimitive() || !part.getAsJsonPrimitive().isNumber())
            throw new IllegalArgumentException("Expected number");
        return Integer.parseInt(part.getAsString());
    }

    /** Places on the list, on every island together. */
    int size() { return islands.values().stream().mapToInt(List::size).sum(); }

    List<Pos> on(String id) { return islands.getOrDefault(id, List.of()); }
}
