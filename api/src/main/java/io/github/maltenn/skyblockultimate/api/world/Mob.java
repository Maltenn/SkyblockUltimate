package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

/**
 * One SkyBlock mob: a visible entity together with the name tags Hypixel floats above it, such as
 * {@code [Lv90] Zombie 2,000/2,000❤} or {@code [Lv393] Voidgloom Seraph II 12M/12M❤} with
 * {@code Player's SLAYER BOSS} under it.
 *
 * @param id the entity id of the mob, stable while it exists; the name tag's id when no body is seen
 * @param name the name without level, icons and health, such as {@code Voidgloom Seraph}
 * @param level the {@code [Lv..]} level, if shown
 * @param health current health, if shown ({@code 15M} reads as 15,000,000)
 * @param maxHealth maximum health, if shown
 * @param boss true for a slayer boss (anybody's), Arachne, or a name in {@code ﴾ ﴿} or with {@code ☠}; false for a
 *        slayer miniboss
 * @param spawnedBy the player named by a {@code SLAYER BOSS} or {@code Spawned by:} tag, if any
 * @param ownedByPlayer true when that player is you
 * @param lines every name-tag line of this mob, top first, as shown
 * @param position the mob's feet
 * @param box the space its body takes up, if its body is seen
 */
@Experimental
public record Mob(int id, String name, OptionalInt level, OptionalLong health, OptionalLong maxHealth, boolean boss,
        Optional<String> spawnedBy, boolean ownedByPlayer, List<String> lines, Vec3 position, Optional<Box> box) {
    public Mob {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(health, "health");
        Objects.requireNonNull(maxHealth, "maxHealth");
        Objects.requireNonNull(spawnedBy, "spawnedBy");
        lines = List.copyOf(lines);
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(box, "box");
    }
}
