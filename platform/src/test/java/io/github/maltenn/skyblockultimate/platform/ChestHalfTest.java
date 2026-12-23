package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.junit.jupiter.api.Test;

class ChestHalfTest {
    @Test
    void allFacingsAndBothSides() {
        var origin = new BlockPos(-4, 60, 3);
        for (var facing : Direction.Plane.HORIZONTAL) {
            Direction side = switch (facing) {
                case NORTH -> Direction.EAST;
                case EAST -> Direction.SOUTH;
                case SOUTH -> Direction.WEST;
                case WEST -> Direction.NORTH;
                default -> throw new AssertionError();
            };
            var other = origin.relative(side);
            assertEquals(Optional.empty(), WorldSignals.otherHalf(origin, facing, ChestType.SINGLE));
            assertEquals(Optional.of(new Vec3(other.getX(), 60, other.getZ())),
                    WorldSignals.otherHalf(origin, facing, ChestType.LEFT));
            assertEquals(Optional.of(new Vec3(-4, 60, 3)), WorldSignals.otherHalf(other, facing, ChestType.RIGHT));
        }
    }
}
