package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Optional;
import java.util.OptionalLong;

/** Unnamed stand wearing or holding a player head. Item matches the skin hash. Age counts ticks since client appearance. */
@Experimental
public record HeadStand(int id, Optional<String> item, String texture, Vec3 position, OptionalLong ageTicks) {}
