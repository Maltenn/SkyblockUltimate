package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;

/** Which chest of the own island is on the screen: only {@link IslandChests} saw the click on the block. */
final class OpenChest {
    private static final AcrossWarps<OpenChest> GAMES = new AcrossWarps<>(OpenChest::new);
    private Vec3 corner;

    private OpenChest() {}

    static OpenChest of(Values values) { return GAMES.of(values); }

    /** The lower corner, as the chest is remembered by. */
    Optional<Vec3> corner() { return Optional.ofNullable(corner); }

    void show(Vec3 corner) { this.corner = corner; }

    void close() { corner = null; }
}
