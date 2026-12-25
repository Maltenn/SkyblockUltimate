package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;

final class SlayerCleanupState {
    private String island = "";
    private SlayerLevels fight;
    private Vec3 position;
    private long seen;

    void location(String id) {
        String next = Islands.id(id);
        if (!next.equals(island)) {
            island = next;
            fight = null;
            position = null;
        }
    }

    void sight(Mob mob, long now) {
        if (!mob.boss() || !mob.ownedByPlayer()) return;
        var line = SlayerLevels.fromBoss(mob.name());
        if (line != null && SlayerAreas.island(island).contains(line)) {
            fight = line;
            seen = now;
            position = mob.position();
        }
    }

    /** Where your boss was last seen, null without a fight. */
    Vec3 position() {
        return fight == null ? null : position;
    }

    record Scope(SlayerLevels line, boolean near) {}

    Scope scope(String when, SlayerLevels quest, long now, long linger, Vec3 player, long radius) {
        if (fight != null && now - seen > linger * 1000) fight = null;
        boolean local = quest != null && !SlayerAreas.ignored(island) && SlayerAreas.island(island).contains(quest);
        SlayerLevels line = switch (when) {
            case "island" -> local ? quest : null;
            case "quest" -> fight != null ? fight : local ? quest : null;
            default -> fight;
        };
        return new Scope(line, fight != null && line == fight && player != null && position.distanceTo(player) <= radius);
    }
}
