package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.api.world.BlockArea;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.world.AreaFact;
import java.util.ArrayList;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.world.MobState;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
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
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Optional polling paths. A mapping failure disables just the affected path for this session. */
final class BlockScan {
    private static final int RADIUS = 12;
    private boolean worn = true;
    private boolean carried = true;
    private boolean held = true;
    private boolean placed = true;
    private boolean above = true;
    private boolean count = true;
    private boolean facing = true;
    private boolean powered = true;
    private boolean wide = true;
    private boolean area = true;

    void areas(ClientLevel level, double px, double py, double pz, List<SeenEntity> seen, MobState mobs) {
        if (!area) return;
        int start = seen.size();
        try {
            var requests = mobs.areaRequests();
            if (requests.isEmpty()) return;
            var names = new IdentityHashMap<Block, String>();
            var cursor = new BlockPos.MutableBlockPos();
            var player = new Vec3(px, py, pz);
            boxes: for (var box : requests) {
                var min = box.min();
                if (!box.far() && min.add(box.x() * .5, box.y() * .5, box.z() * .5).distanceTo(player) > 40) continue;
                int x = (int) min.x(), y = (int) min.y(), z = (int) min.z();
                for (int cx = x >> 4; cx <= (x + box.x() - 1) >> 4; cx++) {
                    for (int cz = z >> 4; cz <= (z + box.z() - 1) >> 4; cz++) {
                        if (!RealChunks.has(level.getChunkSource(), cx, cz)) continue boxes;
                    }
                }
                var ids = new ArrayList<String>(box.x() * box.y() * box.z());
                for (int k = 0; k < box.z(); k++) {
                    for (int j = 0; j < box.y(); j++) {
                        for (int i = 0; i < box.x(); i++) {
                            var state = level.getBlockState(cursor.set(x + i, y + j, z + k));
                            ids.add(state.isAir() ? "minecraft:air" : names.computeIfAbsent(state.getBlock(), BlockScan::id));
                        }
                    }
                }
                seen.add(AreaFact.encode(new BlockArea(min, box.x(), box.y(), box.z(), ids)));
            }
        } catch (RuntimeException | LinkageError failure) {
            seen.subList(start, seen.size()).clear();
            area = false;
            mobs.areasAvailable(false);
            warn("Area", failure);
        }
    }

    void placed(ClientLevel level, BlockPos center, Set<String> ids, List<SeenEntity> seen, MobState mobs,
                Optional<MobState.Wide> reach) {
        if (!placed) return;
        try {
            scan(level, center, ids, seen, mobs, RADIUS, RADIUS, false);
        } catch (RuntimeException | LinkageError failure) {
            placed = false;
            mobs.blocksAvailable(false);
            warn("Placed", failure);
        }
        if (!placed || !wide || reach.isEmpty()) return;
        var request = reach.get();
        int start = seen.size();
        try {
            scan(level, center, request.ids(), seen, mobs, request.horizontal(), request.vertical(), true);
        } catch (RuntimeException | LinkageError failure) {
            seen.subList(start, seen.size()).clear();
            wide = false;
            warn("Wide", failure);
        }
    }

    private void scan(ClientLevel level, BlockPos center, Set<String> ids, List<SeenEntity> seen,
                      MobState mobs, int horizontal, int vertical, boolean outer) {
        var cursor = new BlockPos.MutableBlockPos();
        var names = new IdentityHashMap<Block, String>();
        for (int x = -horizontal; x <= horizontal; x++) {
            for (int z = -horizontal; z <= horizontal; z++) {
                if (outer && Math.abs(x) <= RADIUS && Math.abs(z) <= RADIUS) continue;
                cursor.set(center.getX() + x, center.getY(), center.getZ() + z);
                if (!RealChunks.has(level.getChunkSource(), cursor.getX() >> 4, cursor.getZ() >> 4)) continue;
                for (int y = -vertical; y <= vertical; y++) {
                    cursor.setY(center.getY() + y);
                    var state = level.getBlockState(cursor);
                    var block = state.getBlock();
                    String id = names.computeIfAbsent(block, BlockScan::id);
                    if (ids.contains(id)) {
                        Long amount = null;
                        if (count) {
                            try {
                                if (state.hasProperty(SeaPickleBlock.PICKLES)) {
                                    amount = state.getValue(SeaPickleBlock.PICKLES).longValue();
                                }
                            } catch (RuntimeException | LinkageError failure) {
                                count = false;
                                mobs.blockCountAvailable(false);
                                warn("Count", failure);
                                if (outer) throw failure;
                            }
                        }
                        Double direction = null;
                        if (facing) {
                            try {
                                if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                                    direction = switch (state.getValue(BlockStateProperties.HORIZONTAL_FACING)) {
                                        case NORTH -> 0.0;
                                        case EAST -> 1.0;
                                        case SOUTH -> 2.0;
                                        case WEST -> 3.0;
                                        default -> null;
                                    };
                                }
                            } catch (RuntimeException | LinkageError failure) {
                                facing = false;
                                mobs.blockFacingAvailable(false);
                                warn("Facing", failure);
                                if (outer) throw failure;
                            }
                        }
                        Double power = null;
                        if (powered) {
                            try {
                                if (state.hasProperty(BlockStateProperties.POWERED)) {
                                    power = state.getValue(BlockStateProperties.POWERED) ? 1.0 : 0.0;
                                }
                            } catch (RuntimeException | LinkageError failure) {
                                powered = false;
                                mobs.blockPoweredAvailable(false);
                                warn("Powered", failure);
                            }
                        }
                        String upper = null;
                        if (above) {
                            try {
                                var top = level.getBlockState(cursor.above()).getBlock();
                                upper = names.computeIfAbsent(top, BlockScan::id);
                            } catch (RuntimeException | LinkageError failure) {
                                if (outer) throw failure;
                                above = false;
                                mobs.blockAboveAvailable(false);
                                warn("Above", failure);
                            }
                        }
                        seen.add(new SeenEntity(0, SeenEntity.BLOCK, id,
                                cursor.getX(), cursor.getY(), cursor.getZ(), 0, 0, upper, amount, direction, power));
                        if (mobs.blockLitAvailable()) {
                            try {
                                if (state.hasProperty(BlockStateProperties.LIT)) {
                                    seen.add(new SeenEntity(state.getValue(BlockStateProperties.LIT) ? 1 : 0,
                                            "lit", id, cursor.getX(), cursor.getY(), cursor.getZ(), 0, 0));
                                }
                            } catch (RuntimeException | LinkageError failure) {
                                mobs.blockLitAvailable(false);
                                warn("Lit", failure);
                            }
                        }
                    }
                }
            }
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
                capture(mob, item.getBlock(), SeenEntity.CARRIED_BLOCK, (double) mob.getYRot(), ids, seen);
            }
            if (seen.size() == before && mob.getOffhandItem().getItem() instanceof BlockItem item) {
                capture(mob, item.getBlock(), SeenEntity.CARRIED_BLOCK, (double) mob.getYRot(), ids, seen);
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
        capture(entity, block, kind, null, ids, seen);
    }

    private static void capture(LivingEntity entity, Block block, String kind, Double yaw, Set<String> ids,
            List<SeenEntity> seen) {
        String name = id(block);
        if (ids.contains(name)) {
            seen.add(new SeenEntity(entity.getId(), kind, name, entity.getX(), entity.getY(), entity.getZ(), 0, 0,
                    null, null, yaw, null));
        }
    }

    private static void warn(String part, Throwable failure) {
        System.getLogger(BlockScan.class.getName()).log(System.Logger.Level.WARNING,
                part + " block reading unavailable this session", failure);
    }
}
