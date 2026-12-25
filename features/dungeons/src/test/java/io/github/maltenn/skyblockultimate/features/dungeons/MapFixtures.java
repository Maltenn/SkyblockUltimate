package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class MapFixtures {
    final byte[] colors = new byte[16384];
    final List<MapMarker> markers = new ArrayList<>();
    final MapLayout layout;
    MapFixtures() { this(5, 16); }
    MapFixtures(int origin, int size) { this(new MapLayout(origin, origin, size)); }
    MapFixtures(MapLayout layout) { this.layout = layout; }
    MapFixtures fill(int x, int y, int width, int height, int color) {
        for (int j = 0; j < height; j++)
            Arrays.fill(colors, (y + j) * 128 + x, (y + j) * 128 + x + width, (byte) color);
        return this;
    }
    MapFixtures tile(int t, int color) {
        return fill(layout.left(t), layout.top(t), layout.size(), layout.size(), color);
    }
    MapFixtures mark(int tile, String type) {
        markers.add(new MapMarker(type, layout.left(tile) + 8, layout.top(tile) + 8, 0, Optional.empty()));
        return this;
    }
    MapFixtures check(int t, int color) {
        return fill(layout.left(t) + layout.size() / 2 - 2, layout.top(t) + layout.size() / 2 - 2, 5, 5, color);
    }
    MapPicture picture(long version) { return new MapPicture(23, version, colors, markers); }
    MapDecoder decode() { return MapDecoder.decode(picture(1), layout); }
}
