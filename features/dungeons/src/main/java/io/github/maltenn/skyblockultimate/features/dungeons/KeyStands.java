package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Kind;
import java.util.ArrayList;
import java.util.List;

final class KeyStands {
    record KeyStand(Kind kind, Vec3 position) {}

    private KeyStands() {}

    static List<KeyStand> find(List<NameTag> tags) {
        var found = new ArrayList<KeyStand>();
        for (NameTag tag : tags) {
            switch (tag.text().strip()) {
                case "Wither Key" -> found.add(new KeyStand(Kind.WITHER, tag.position()));
                case "Blood Key" -> found.add(new KeyStand(Kind.BLOOD, tag.position()));
                default -> { }
            }
        }
        return List.copyOf(found);
    }
}
