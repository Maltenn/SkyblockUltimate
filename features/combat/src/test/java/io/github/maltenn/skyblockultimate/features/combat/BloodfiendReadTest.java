package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class BloodfiendReadTest {
    private final Vec3 feet = new Vec3(0, 64, 0);

    private Mob mob(String name, String owner) {
        return new Mob(1, name, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(), false,
                Optional.of(owner), owner.equals("Me"), List.of("Spawned by: " + owner), feet, Optional.empty());
    }

    @Test
    void ownershipAndTags() {
        var boss = mob("Bloodfiend", "Me");
        assertEquals(boss, BloodfiendRead.own(List.of(mob("Bloodfiend", "Other"), mob("Zombie", "Me"),
                boss, mob("Riftstalker Bloodfiend", "Me"))).orElseThrow());
        assertFalse(boss.boss());
        assertEquals(List.of("Spawned by: Me", "TWINCLAWS 1.2s"), BloodfiendRead.tags(boss, List.of(
                new NameTag(2, "TWINCLAWS 1.2s", feet.add(0, 2, 0)), new NameTag(3, "MANIA", feet.add(3, 2, 0)),
                new NameTag(4, "Spawned by: Me", feet))));
    }

    @Test
    void thresholds() {
        assertEquals(3, BloodfiendRead.tier("Riftstalker Bloodfiend III"));
        assertEquals(0, BloodfiendRead.tier(""));
        assertEquals(600, BloodfiendRead.steakThreshold(3000));
        assertEquals(125, BloodfiendRead.steakThreshold(625));
    }

    private OptionalDouble ride(int age) {
        return BloodfiendRead.maniaLeft(Optional.of(new Ride(2, "minecraft:armor_stand", age)), 26);
    }

    @Test
    void timing() {
        assertTrue(ride(40).isEmpty());
        assertEquals(23.9, ride(41).orElseThrow());
        assertEquals(0, ride(600).orElseThrow());
    }

    @Test
    void floor() {
        var p = feet.add(0, -1, 0);
        assertTrue(BloodfiendRead.onGreen(List.of(new BlockSeen(BloodfiendRead.GREEN, p,
                BlockSeen.Holder.PLACED, OptionalInt.empty())), feet));
        assertFalse(BloodfiendRead.onGreen(List.of(new BlockSeen("minecraft:red_terracotta", p,
                BlockSeen.Holder.PLACED, OptionalInt.empty()), new BlockSeen(BloodfiendRead.GREEN, p,
                BlockSeen.Holder.WORN, OptionalInt.of(1))), feet));
    }
}
