package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.GroundDrop;
import io.github.maltenn.skyblockultimate.api.world.GroundDrops;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.platform.item.ItemBridge;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.item.ItemEntity;
import org.slf4j.LoggerFactory;

final class ClientGroundDrops implements GroundDrops {
    private final ItemBridge items;
    private boolean failed;

    ClientGroundDrops(ItemBridge items) {
        this.items = items;
    }

    @Override
    public List<GroundDrop> near(double range) {
        if (failed) return List.of();
        try {
            var client = Minecraft.getInstance();
            if (client.level == null || client.player == null) return List.of();
            var player = client.player;
            var found = client.level.getEntitiesOfClass(ItemEntity.class,
                    player.getBoundingBox().inflate(Math.clamp(range, 1, 32)),
                    item -> !item.isRemoved() && !item.isInvisible());
            if (found.isEmpty()) return List.of();
            found.sort(Comparator.comparingDouble(player::distanceToSqr));
            List<GroundDrop> drops = new ArrayList<>();
            for (var entity : found) {
                if (drops.size() == MOST) break;
                items.read(entity.getItem()).ifPresent(item -> drops.add(new GroundDrop(entity.getId(), item,
                        new Vec3(entity.getX(), entity.getY(), entity.getZ()))));
            }
            return drops;
        } catch (RuntimeException | LinkageError failure) {
            failed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Items on the ground are not read", failure);
            return List.of();
        }
    }

    @Override
    public boolean available() {
        return !failed;
    }
}
