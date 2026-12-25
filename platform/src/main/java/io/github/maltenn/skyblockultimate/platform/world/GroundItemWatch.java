package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.world.GroundItem;
import io.github.maltenn.skyblockultimate.api.world.GroundItems;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.world.GroundItemRegistry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.slf4j.LoggerFactory;

/** Reads the dropped items around the player, only while a feature asks. Reading only. */
public final class GroundItemWatch {
    private static final int EVERY = 4;
    private static final int MOST = 64;

    /** The stack stays the same object until the server changes it. */
    private record Read(ItemStack stack, Optional<SkyblockItem> item) {}

    private final GroundItemRegistry registry;
    private final Function<ItemStack, Optional<SkyblockItem>> reader;
    private Map<Integer, Read> reads = new HashMap<>();
    private int ticks;
    private boolean failed;

    public GroundItemWatch(GroundItemRegistry registry, Function<ItemStack, Optional<SkyblockItem>> reader) {
        this.registry = registry;
        this.reader = reader;
    }

    public void tick(Minecraft client, boolean skyblock) {
        registry.report(!failed);
        if (failed) return;
        if (!skyblock || client.level == null || client.player == null || !registry.wanted()) {
            if (!reads.isEmpty()) reads = new HashMap<>();
            registry.update(List.of());
            return;
        }
        if (++ticks % EVERY != 0) return;
        try {
            read(client);
        } catch (RuntimeException | LinkageError error) {
            failed = true;
            reads = Map.of();
            registry.report(false);
            registry.update(List.of());
            LoggerFactory.getLogger("skyblockultimate").warn("Dropped items unavailable this session", error);
        }
    }

    private void read(Minecraft client) {
        var player = client.player;
        var near = client.level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(GroundItems.RANGE),
                // Shops show items that hang still or ride a stand.
                item -> !item.isRemoved() && !item.isInvisible() && !item.isPassenger() && !item.isNoGravity()
                        && item.distanceToSqr(player) <= GroundItems.RANGE * GroundItems.RANGE);
        if (near.size() > 1) near.sort(Comparator.comparingDouble(item -> item.distanceToSqr(player)));
        Map<Integer, Read> next = new HashMap<>();
        List<GroundItem> items = new ArrayList<>();
        for (ItemEntity entity : near) {
            if (items.size() == MOST) break;
            ItemStack stack = entity.getItem();
            Read read = reads.get(entity.getId());
            if (read == null || read.stack() != stack) {
                read = new Read(stack, stack.isEmpty() ? Optional.empty() : reader.apply(stack));
            }
            next.put(entity.getId(), read);
            read.item().ifPresent(item -> items.add(new GroundItem(entity.getId(), item,
                    new Vec3(entity.getX(), entity.getY(), entity.getZ()))));
        }
        reads = next;
        registry.update(items);
    }
}
