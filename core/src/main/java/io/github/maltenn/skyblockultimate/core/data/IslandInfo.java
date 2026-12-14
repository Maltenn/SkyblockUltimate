package io.github.maltenn.skyblockultimate.core.data;

import io.github.maltenn.skyblockultimate.api.Id;
import java.util.List;
import java.util.Optional;

/**
 * One SkyBlock island from the data repository.
 *
 * @param modes mode strings from the Hypixel Mod API location packet that mean this island
 * @param areas area names as the sidebar shows them
 * @param warp argument of {@code /warp} that leads here
 * @param confirmed whether the data was checked against a live-game recording
 */
public record IslandInfo(Id id, String name, List<String> modes, List<String> areas, Optional<String> warp,
        boolean confirmed) {
    public IslandInfo {
        modes = List.copyOf(modes);
        areas = List.copyOf(areas);
    }
}
