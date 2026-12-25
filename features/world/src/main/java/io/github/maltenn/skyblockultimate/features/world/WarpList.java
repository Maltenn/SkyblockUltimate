package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.features.world.LandingBook.Landing;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Fast Travel names, and where they land as far as somebody wrote it down. Names: our recordings of the Fast Travel and Hub
 * Warps menus, docs/game/guides/islands-and-travel-scrolls.md and the other spellings in SkyHanni-REPO constants/Warps.json
 * (MIT, notice in data/world/warps.LICENSE.txt). The sources of the landings are in the file.
 */
final class WarpList {
    /**
     * @param scroll why a player may well not have the warp: {@code epic} needs MVP+, {@code bingo} only exists there,
     *     {@code drop} is a 1 in 4,000 drop. Empty for the scrolls most players get on their way
     * @param landing null where nobody wrote it down
     */
    record Warp(String id, List<String> aliases, String island, String name, String scroll, Landing landing) {
        boolean common() { return scroll.isEmpty(); }
    }

    static final WarpList BUNDLED = new WarpList();
    private final Map<String, Warp> names = new HashMap<>();
    private final List<Warp> rows;

    private WarpList() {
        var stream = Objects.requireNonNull(WarpList.class.getResourceAsStream("/data/world/warps.csv"));
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            rows = reader.lines().filter(line -> !line.startsWith("#")).skip(1).map(line -> {
                String[] fields = line.split(",", -1);
                return new Warp(fields[0], fields[1].isEmpty() ? List.of() : List.of(fields[1].split(" ")),
                        fields[2], fields[3], fields[4], fields[5].isEmpty() ? null : new Landing(
                        fields[0], fields[2], Integer.parseInt(fields[5]), Integer.parseInt(fields[6]),
                        Integer.parseInt(fields[7]), 0));
            }).toList();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read warps.csv", e);
        }
        for (Warp warp : rows) {
            names.put(warp.id(), warp);
            for (String alias : warp.aliases()) names.put(alias, warp);
        }
    }

    List<Warp> all() {
        return rows;
    }

    Optional<Warp> resolve(String typed) {
        return Optional.ofNullable(names.get(typed.strip().toLowerCase(Locale.ROOT)));
    }

    List<Warp> on(String island) {
        return rows.stream().filter(row -> row.island().equals(Islands.id(island))).toList();
    }

    /** The warps to take for a place there. The Critter Safari has none of its own: one lands at its entrance in the canyon. */
    List<Warp> towards(String island) {
        return "safari".equals(Islands.id(island)) ? resolve("safari").stream().toList() : on(island);
    }
}
