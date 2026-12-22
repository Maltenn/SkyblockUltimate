package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Optional;

/** Registry path, map pixels and clockwise sixteenths of a turn. */
@Experimental
public record MapMarker(String type, double x, double y, int rotation, Optional<String> name) {}
