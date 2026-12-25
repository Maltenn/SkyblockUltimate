package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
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
 * Fast Travel names only: the commands in our recordings of the Fast Travel and Hub Warps menus, our game notes and the
 * other spellings in SkyHanni-REPO constants/Warps.json (MIT, notice in data/world/warps.LICENSE.txt).
 */
final class WarpList {
    record Warp(String id, List<String> aliases, String island, String name, boolean epic) {}

    static final WarpList BUNDLED = new WarpList();
    private final Map<String, Warp> names = new HashMap<>();
    private final List<Warp> rows;

    private WarpList() {
        var stream = Objects.requireNonNull(WarpList.class.getResourceAsStream("/data/world/warps.csv"));
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            rows = reader.lines().skip(1).map(line -> {
                String[] fields = line.split(",");
                return new Warp(fields[0], fields[1].isEmpty() ? List.of() : List.of(fields[1].split(" ")),
                        fields[2], fields[3], Boolean.parseBoolean(fields[4]));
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
}
