package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;

/** Immutable 128-square map snapshot. Versions are local to the source. */
@Experimental
public record MapPicture(int mapId, long version, byte[] colors, List<MapMarker> markers) {
    public MapPicture {
        if (colors.length != 128 * 128) throw new IllegalArgumentException("Expected 128 square map");
        colors = colors.clone();
        markers = List.copyOf(markers);
    }

    public int color(int x, int y) {
        return Byte.toUnsignedInt(colors[java.util.Objects.checkIndex(x, 128) + 128 * java.util.Objects.checkIndex(y, 128)]);
    }

    /** Whether only the markers can be different, so that nothing drawn has to be read again. */
    public boolean sameColors(MapPicture other) {
        return mapId == other.mapId && java.util.Arrays.equals(colors, other.colors);
    }

    @Override public byte[] colors() { return colors.clone(); }
    @Override public boolean equals(Object other) {
        return other instanceof MapPicture p && mapId == p.mapId && version == p.version;
    }
    @Override public int hashCode() { return 31 * mapId + Long.hashCode(version); }
}
