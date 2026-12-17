package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.world.MobState;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;

/** Optional polling paths. A mapping failure disables just the affected path for this session. */
final class BlockScan {
    private static final int RADIUS = 12;
    private boolean worn = true;
    private boolean carried = true;
    private boolean held = true;
    private boolean placed = true;
    private boolean above = true;

    void placed(ClientLevel level, BlockPos center, Set<String> ids, List<SeenEntity> seen, MobState mobs) {
        if (!placed) return;
        try {
            var cursor = new BlockPos.MutableBlockPos();
            var names = new IdentityHashMap<Block, String>();
            for (int x = -RADIUS; x <= RADIUS; x++) {
                for (int z = -RADIUS; z <= RADIUS; z++) {
                    cursor.set(center.getX() + x, center.getY(), center.getZ() + z);
                    if (!level.getChunkSource().hasChunk(cursor.getX() >> 4, cursor.getZ() >> 4)) continue;
                    for (int y = -RADIUS; y <= RADIUS; y++) {
                        cursor.setY(center.getY() + y);
                        var block = level.getBlockState(cursor).getBlock();
                        String id = names.computeIfAbsent(block, BlockScan::id);
                        if (ids.contains(id)) {
                            String upper = null;
                            if (above) {
                                try {
                                    var top = level.getBlockState(cursor.above()).getBlock();
                                    upper = names.computeIfAbsent(top, BlockScan::id);
                                } catch (RuntimeException | LinkageError failure) {
                                    above = false;
                                    mobs.blockAboveAvailable(false);
                                    warn("Above", failure);
                                }
                            }
                            seen.add(new SeenEntity(0, SeenEntity.BLOCK, id,
                                    cursor.getX(), cursor.getY(), cursor.getZ(), 0, 0, upper, null));
                        }
                    }
                }
            }
        } catch (RuntimeException | LinkageError failure) {
            placed = false;
            mobs.blocksAvailable(false);
            warn("Placed", failure);
        }
    }

    void worn(ArmorStand stand, Set<String> ids, List<SeenEntity> seen) {
        if (!worn) return;
        try {
            if (stand.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof BlockItem item) {
                capture(stand, item.getBlock(), SeenEntity.WORN_BLOCK, ids, seen);
            }
        } catch (RuntimeException | LinkageError failure) {
            worn = false;
            warn("Worn", failure);
        }
    }

    void carried(LivingEntity mob, Set<String> ids, List<SeenEntity> seen) {
        if (!carried) return;
        try {
            if (mob instanceof Enderman enderman) {
                var state = enderman.getCarriedBlock();
                if (state != null) capture(mob, state.getBlock(), SeenEntity.CARRIED_BLOCK, ids, seen);
            }
        } catch (RuntimeException | LinkageError failure) {
            carried = false;
            warn("Carried", failure);
        }
    }

    void held(LivingEntity mob, Set<String> ids, List<SeenEntity> seen) {
        if (!held) return;
        try {
            int before = seen.size();
            if (mob.getMainHandItem().getItem() instanceof BlockItem item) {
                capture(mob, item.getBlock(), SeenEntity.CARRIED_BLOCK, ids, seen);
            }
            if (seen.size() == before && mob.getOffhandItem().getItem() instanceof BlockItem item) {
                capture(mob, item.getBlock(), SeenEntity.CARRIED_BLOCK, ids, seen);
            }
        } catch (RuntimeException | LinkageError failure) {
            held = false;
            warn("Held", failure);
        }
    }

    private static String id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    private static void capture(LivingEntity entity, Block block, String kind, Set<String> ids, List<SeenEntity> seen) {
        String name = id(block);
        if (ids.contains(name)) {
            seen.add(new SeenEntity(entity.getId(), kind, name, entity.getX(), entity.getY(), entity.getZ(), 0, 0));
        }
    }

    private static void warn(String part, Throwable failure) {
        System.getLogger(BlockScan.class.getName()).log(System.Logger.Level.WARNING,
                part + " block reading unavailable this session", failure);
    }
}
