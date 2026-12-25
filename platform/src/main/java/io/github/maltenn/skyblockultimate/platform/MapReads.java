package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.MapMarker;
import io.github.maltenn.skyblockultimate.api.world.MapPicture;
import java.util.List;
import java.util.zip.CRC32;

final class MapReads {
    static final int SLOT = 8;
    private final CRC32 crc = new CRC32();
    private long checksum;
    private long version;
    private MapPicture last;

    /** OBSERVED Skyblocker DungeonMapUtils and Odin MapScan. */
    static double pixel(byte coordinate) { return 64 + coordinate / 2.0; }
    static int rotation(int raw) { return Math.clamp(raw, 0, 15); }
    static boolean readable(int slot, boolean filled, boolean hasId) {
        return slot == SLOT && filled && hasId;
    }

    /**
     * The map to read. With a bow in hand the server puts the arrows in slot nine, and the map is still yours: its
     * last id stays, as in Skyblocker's DungeonMap. An empty slot means that there is none.
     */
    static <T> T held(T now, T last, boolean empty) {
        return now != null ? now : empty ? null : last;
    }

    MapPicture update(int id, byte[] colors, List<MapMarker> markers) {
        crc.reset();
        crc.update(colors);
        if (last == null || last.mapId() != id || checksum != crc.getValue() || !last.markers().equals(markers)) {
            checksum = crc.getValue();
            last = new MapPicture(id, ++version, colors, markers);
        }
        return last;
    }
}
