package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;

record MirrorPoint(int x, int y, int z) {
    MirrorPoint {
        new SoulCatalog.Pos(x, y, z); // Share the world import bounds.
    }

    static MirrorPoint under(Vec3 feet) {
        return new MirrorPoint((int) Math.floor(feet.x()), (int) Math.floor(feet.y() - .05),
                (int) Math.floor(feet.z()));
    }

    Vec3 center() { return new Vec3(x + .5, y + .5, z + .5); }
    String encode() { return x + "," + y + "," + z; }

    static MirrorPoint parse(String text) {
        var p = SoulCatalog.Pos.parse(text);
        return new MirrorPoint(p.x(), p.y(), p.z());
    }
}
