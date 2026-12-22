package io.github.maltenn.skyblockultimate.domain.world;

import io.github.maltenn.skyblockultimate.api.world.BlockArea;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import java.util.ArrayList;
import java.util.LinkedHashMap;

/** Existing entity envelope. Dimensions in width, height, id. Vanilla ids cannot contain commas.
 * Texture holds one printable palette index per cell, including on repeated scans. */
public final class AreaFact {

    private AreaFact() {}

    public static SeenEntity encode(BlockArea area) {
        var palette = new LinkedHashMap<String, Character>();
        var indices = new StringBuilder(area.ids().size());
        for (String id : area.ids()) {
            indices.append(palette.computeIfAbsent(id, key -> (char) ('A' + palette.size())).charValue());
        }
        var p = area.min();
        return new SeenEntity(area.sizeZ(), SeenEntity.BLOCK_AREA, String.join(",", palette.keySet()), p.x(), p.y(), p.z(),
                area.sizeX(), area.sizeY(), indices.toString(), null);
    }

    static BlockArea decode(SeenEntity row) {
        String[] palette = row.name().split(",");
        var ids = new ArrayList<String>(row.texture().length());
        for (int i = 0; i < row.texture().length(); i++) ids.add(palette[row.texture().charAt(i) - 'A']);
        return new BlockArea(new Vec3(row.x(), row.y(), row.z()), (int) row.width(), (int) row.height(), row.id(), ids);
    }
}
