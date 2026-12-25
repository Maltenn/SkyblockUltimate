package io.github.maltenn.skyblockultimate.platform.world;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Ids such as {@code minecraft:chest}, put together once. Mobs, particles and blocks are asked for theirs all the time,
 * and the game's lists of kinds cannot change any more once a world is open.
 */
public final class GameIds {
    private static final Map<Object, String> KNOWN = new ConcurrentHashMap<>();

    private GameIds() {
    }

    public static String of(Block block) {
        return id(BuiltInRegistries.BLOCK, block);
    }

    static String of(Item item) {
        return id(BuiltInRegistries.ITEM, item);
    }

    static String of(EntityType<?> type) {
        return id(BuiltInRegistries.ENTITY_TYPE, type);
    }

    public static String of(ParticleType<?> type) {
        return id(BuiltInRegistries.PARTICLE_TYPE, type);
    }

    /** Kinds compare by identity, so one map holds them all. */
    private static <T> String id(Registry<T> registry, T kind) {
        String known = KNOWN.get(kind);
        if (known != null) return known;
        String id = String.valueOf(registry.getKey(kind));
        KNOWN.put(kind, id);
        return id;
    }
}
