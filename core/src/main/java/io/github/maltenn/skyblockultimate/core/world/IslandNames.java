package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.core.data.IslandInfo;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Translate between the current island dataset and Hypixel location modes. */
public final class IslandNames {
    private final Map<String, String> ids = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Map<String, String> modes = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    public IslandNames(List<IslandInfo> islands) {
        for (var island : islands) {
            String id = island.id().value();
            ids.put(id, id);
            for (String mode : island.modes()) {
                ids.putIfAbsent(mode, id);
                modes.putIfAbsent(id, mode);
            }
        }
    }

    public static IslandNames none() {
        return new IslandNames(List.of());
    }

    public Optional<String> ours(String foreign) {
        return Optional.ofNullable(ids.get(foreign));
    }

    public String foreign(String id) {
        return modes.getOrDefault(id, id);
    }
}
