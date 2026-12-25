package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.DungeonMaps;
import io.github.maltenn.skyblockultimate.api.world.MapMarker;
import io.github.maltenn.skyblockultimate.api.world.MapPicture;
import java.util.ArrayList;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.maps.MapId;

final class ClientDungeonMaps implements DungeonMaps {
    private final MapReads reads = new MapReads();
    private int watches;
    private int delay;
    private boolean disabled;
    private MapPicture picture;
    private MapId held;
    private ClientLevel level;

    @Override public boolean available() { return !disabled; }
    @Override public Optional<MapPicture> latest() { return Optional.ofNullable(picture); }
    @Override public Subscription watch() {
        watches++;
        return new Subscription() {
            private boolean open = true;
            @Override public void close() {
                if (open && --watches == 0) {
                    picture = null;
                    held = null;
                    level = null;
                    delay = 0;
                }
                open = false;
            }
        };
    }

    void tick(Minecraft client) {
        if (disabled || watches == 0) return;
        try {
            if (client.player == null || client.level == null) {
                picture = null;
                held = null;
                level = null;
                return;
            }
            if (delay-- > 0) return;
            delay = 4;
            var stack = client.player.getInventory().getItem(MapReads.SLOT);
            var seen = stack.get(DataComponents.MAP_ID);
            if (!MapReads.readable(MapReads.SLOT, stack.is(Items.FILLED_MAP), seen != null)) seen = null;
            if (level != client.level) held = null;
            level = client.level;
            var id = held = MapReads.held(seen, held, stack.isEmpty());
            var data = id == null ? null : client.level.getMapData(id);
            if (data == null) {
                picture = null;
                return;
            }
            var marks = new ArrayList<MapMarker>();
            for (var mark : data.getDecorations()) {
                var type = mark.type().unwrapKey().orElseThrow().identifier().getPath();
                marks.add(new MapMarker(type, MapReads.pixel(mark.x()), MapReads.pixel(mark.y()),
                        MapReads.rotation(mark.rot()), mark.name().map(name -> name.getString())));
            }
            picture = reads.update(id.id(), data.colors, marks);
        } catch (LinkageError | RuntimeException failure) {
            disabled = true;
            picture = null;
            org.slf4j.LoggerFactory.getLogger(ClientDungeonMaps.class).warn("Dungeon map unavailable", failure);
        }
    }
}
