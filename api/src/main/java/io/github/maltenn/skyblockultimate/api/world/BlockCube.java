package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;

/** Only blocks with a clear line from the eyes to an open face, nearest first.
 * Nothing about any other block leaves the platform, even a count. */
@Experimental
public record BlockCube(Vec3 corner, List<TargetBlock> visible) {
    public BlockCube {
        visible = List.copyOf(visible);
    }
}
