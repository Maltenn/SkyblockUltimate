package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.api.world.BlockArea;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.world.AreaFact;
import java.util.ArrayList;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.world.MobState;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunkSection;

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
    private final Map<Set<String>, Set<Block>> wanted = new HashMap<>();

    void areas(ClientLevel level, double px, double py, double pz, List<SeenEntity> seen, MobState mobs) {
        if (!area) return;
        int start = seen.size();
        try {
            var requests = mobs.areaRequests();
            if (requests.isEmpty()) return;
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
                            ids.add(state.isAir() ? "minecraft:air" : GameIds.of(state.getBlock()));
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
        var wanted = blocks(ids);
        if (wanted.isEmpty()) return;
        var cursor = new BlockPos.MutableBlockPos();
        int west = center.getX() - horizontal >> 4, north = center.getZ() - horizontal >> 4;
        int across = (center.getX() + horizontal >> 4) - west + 1, deep = (center.getZ() + horizontal >> 4) - north + 1;
        int bottom = Math.max(center.getY() - vertical, level.getMinY());
        int top = Math.min(center.getY() + vertical, level.getMaxY());
        // Most ground holds none of the blocks. A section knows which kinds it may hold, so it is left out whole.
        var sections = new LevelChunkSection[across * deep][];
        for (int i = 0; i < across; i++) {
            for (int j = 0; j < deep; j++) {
                sections[i * deep + j] = holding(level, west + i, north + j, bottom, top, wanted);
            }
        }
        for (int x = -horizontal; x <= horizontal; x++) {
            for (int z = -horizontal; z <= horizontal; z++) {
                if (outer && Math.abs(x) <= RADIUS && Math.abs(z) <= RADIUS) continue;
                cursor.set(center.getX() + x, center.getY(), center.getZ() + z);
                var column = sections[((cursor.getX() >> 4) - west) * deep + (cursor.getZ() >> 4) - north];
                if (column == null) continue;
                for (int y = bottom; y <= top; y++) {
                    var section = column[(y >> 4) - (bottom >> 4)];
                    if (section == null) {
                        y |= 15;
                        continue;
                    }
                    var state = section.getBlockState(cursor.getX() & 15, y & 15, cursor.getZ() & 15);
                    var block = state.getBlock();
                    if (wanted.contains(block)) {
                        cursor.setY(y);
                        String id = GameIds.of(block);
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
                                upper = GameIds.of(level.getBlockState(cursor.above()).getBlock());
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

    /** The chunk's sections from {@code bottom} to {@code top} that may hold a wanted block; null when none does. */
    private static LevelChunkSection[] holding(ClientLevel level, int cx, int cz, int bottom, int top, Set<Block> wanted) {
        if (top < bottom || !RealChunks.has(level.getChunkSource(), cx, cz)) return null;
        var chunk = level.getChunk(cx, cz);
        LevelChunkSection[] result = null;
        for (int y = bottom >> 4; y <= top >> 4; y++) {
            var section = chunk.getSection(chunk.getSectionIndexFromSectionY(y));
            if (!section.maybeHas(state -> wanted.contains(state.getBlock()))) continue;
            if (result == null) result = new LevelChunkSection[(top >> 4) - (bottom >> 4) + 1];
            result[y - (bottom >> 4)] = section;
        }
        return result;
    }

<<<<<<< HEAD
    /** The blocks with these ids. Features keep asking for the same ones, so each list is looked up once. */
    private Set<Block> blocks(Set<String> ids) {
        var known = wanted.get(ids);
        if (known != null) return known;
        Set<Block> result = Collections.newSetFromMap(new IdentityHashMap<>());
        for (String id : ids) {
            var key = Identifier.tryParse(id);
            // As before, only the full id counts: "chest" is not "minecraft:chest".
            if (key != null && key.toString().equals(id)) BuiltInRegistries.BLOCK.getOptional(key).ifPresent(result::add);
        }
        if (wanted.size() >= 16) wanted.clear();
        wanted.put(Set.copyOf(ids), result);
        return result;
    }

    private void capture(LivingEntity entity, Block block, String kind, Set<String> ids, List<SeenEntity> seen) {
        String name = GameIds.of(block);
=======
    private static void capture(LivingEntity entity, Block block, String kind, Set<String> ids, List<SeenEntity> seen) {
        capture(entity, block, kind, null, ids, seen);
    }

    private static void capture(LivingEntity entity, Block block, String kind, Double yaw, Set<String> ids,
            List<SeenEntity> seen) {
        String name = id(block);
>>>>>>> origin/main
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
