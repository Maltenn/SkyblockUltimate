package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/** A loaded framed map, identified by its picture fingerprint and occupied block. */
@Experimental
public record MapFrame(int id, String picture, Vec3 block) {
    public MapFrame {
        Objects.requireNonNull(picture, "picture");
        Objects.requireNonNull(block, "block");
    }
}
