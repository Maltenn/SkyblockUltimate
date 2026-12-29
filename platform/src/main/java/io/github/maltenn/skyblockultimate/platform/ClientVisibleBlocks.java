package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.platform.world.RealChunks;
import io.github.maltenn.skyblockultimate.platform.world.StandSight;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.world.BlockCube;
import io.github.maltenn.skyblockultimate.api.world.BlockLine;
import io.github.maltenn.skyblockultimate.api.world.ClickFaces;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.EtherwarpHit;
import io.github.maltenn.skyblockultimate.api.world.FacePlane;
import io.github.maltenn.skyblockultimate.api.world.PathHit;
import io.github.maltenn.skyblockultimate.api.world.SightedBlock;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlock;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.slf4j.LoggerFactory;

final class ClientVisibleBlocks implements VisibleBlocks {
    private static final VisibleCube.Cell UNLOADED = new VisibleCube.Cell(null, false);
    private static final Id COST = Id.of("reading.survey");
    private boolean failed;
    private final EtherwarpRay ray = new EtherwarpRay();
    private final TeleportRay jump = new TeleportRay();

    @Override
    public Optional<Vec3> landing(int range) {
        if (failed) return Optional.empty();
        try {
            var client = Minecraft.getInstance();
            if (client.level == null || client.player == null || client.gui.screen() != null) return Optional.empty();
            var player = client.player;
            var look = player.getLookAngle();
            var source = client.level.getChunkSource();
            return Optional.ofNullable(jump.floor(client.level, p -> {
                var chunk = source.getChunkNow(p.getX() >> 4, p.getZ() >> 4);
                return chunk == null ? null : chunk.getBlockState(p);
            }, player.getX(), player.getY() + (player.isShiftKeyDown() ? 1.27 : 1.62), player.getZ(),
                    look.x, look.y, look.z, Math.clamp(range, 1, 24)));
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return Optional.empty();
        }
    }

    @Override
    public Optional<EtherwarpHit> etherwarp(int range) {
        if (failed) return Optional.empty();
        try {
            var client = Minecraft.getInstance();
            if (client.level == null || client.player == null || client.gui.screen() != null) return Optional.empty();
            var player = client.player;
            var look = player.getLookAngle();
            boolean sneak = player.isShiftKeyDown();
            double height = player.getPose() == net.minecraft.world.entity.Pose.SWIMMING ? .4 : sneak ? 1.27 : 1.62;
            return Optional.of(ray.trace(client.level, player.getX(), player.getY() + height, player.getZ(),
                    look.x, look.y, look.z, range, sneak));
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return Optional.empty();
        }
    }

    @Override
    public Optional<ClickFaces> clickFaces(Vec3 corner) {
        if (failed) return Optional.empty();
        try {
            var client = Minecraft.getInstance();
            var level = client.level;
            var player = client.player;
            if (level == null || player == null) return Optional.empty();
            var eye = player.getEyePosition();
            double reach = player.blockInteractionRange();
            var pos = BlockPos.containing(corner.x(), corner.y(), corner.z());
            var block = new AABB(pos);
            if (block.distanceToSqr(eye) > reach * reach
                    || !RealChunks.has(level.getChunkSource(), pos.getX() >> 4, pos.getZ() >> 4)) return Optional.empty();
            var area = block.minmax(new AABB(eye, eye)).inflate(1);
            var dying = level.getEntities(player, area, e -> e instanceof LivingEntity living
                    && !(living instanceof ArmorStand) && living.isDeadOrDying()
                    && living.isPickable() && !living.isInvisible());
            if (dying.isEmpty()) return Optional.empty();
            List<Box> bodies = new ArrayList<>(dying.size());
            for (var entity : dying) {
                bodies.add(box(entity.getBoundingBox().inflate(entity.getPickRadius())));
            }
            var shape = level.getBlockState(pos).getShape(level, pos, net.minecraft.world.phys.shapes.CollisionContext.of(player));
            Box filled = shape.isEmpty() ? box(block) : box(shape.bounds().move(pos));
            return ClickCover.read(new Vec3(eye.x, eye.y, eye.z), new Vec3(pos.getX(), pos.getY(), pos.getZ()),
                    filled, reach, bodies, () -> outlines(level, player, pos, block.minmax(new AABB(eye, eye))));
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return Optional.empty();
        }
    }

    private static Box box(AABB box) {
        return new Box(new Vec3(box.minX, box.minY, box.minZ), new Vec3(box.maxX, box.maxY, box.maxZ));
    }

    /** What a click hits of the other blocks in the area. Reach keeps that to a few hundred cells, most of them air. */
    private static List<Box> outlines(ClientLevel level, LocalPlayer player, BlockPos target, AABB area) {
        var context = net.minecraft.world.phys.shapes.CollisionContext.of(player);
        List<Box> found = new ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(area.minX, area.minY, area.minZ),
                BlockPos.containing(area.maxX, area.maxY, area.maxZ))) {
            var state = level.getBlockState(at);
            if (state.isAir() || at.equals(target)) continue;
            for (AABB part : state.getShape(level, at, context).toAabbs()) found.add(box(part.move(at)));
        }
        return found;
    }

    @Override public boolean available() { return !failed; }

    @Override
    public Optional<PathHit> pathHit(List<Vec3> points) {
        if (failed) return Optional.empty();
        try {
            var client = Minecraft.getInstance();
            var level = client.level;
            var player = client.player;
            if (level == null || player == null) return Optional.empty();
            for (int i = 1; i < Math.min(points.size(), 128); i++) {
                var from = points.get(i - 1);
                var to = points.get(i);
                var hit = level.clip(new ClipContext(new net.minecraft.world.phys.Vec3(from.x(), from.y(), from.z()),
                        new net.minecraft.world.phys.Vec3(to.x(), to.y(), to.z()),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                if (hit.getType() != HitResult.Type.BLOCK) continue;
                var at = hit.getLocation();
                var p = hit.getBlockPos();
                return Optional.of(new PathHit(i - 1, new Vec3(at.x, at.y, at.z), new Vec3(p.getX(), p.getY(), p.getZ())));
            }
            return Optional.empty();
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return Optional.empty();
        }
    }

    @Override
    public boolean shown(Vec3 point) {
        if (failed) return false;
        try {
            var level = Minecraft.getInstance().level;
            return level != null && RealChunks.has(level.getChunkSource(), (int) Math.floor(point.x()) >> 4,
                    (int) Math.floor(point.z()) >> 4);
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return false;
        }
    }

    private final List<SightSurvey> surveys = new ArrayList<>();
    private ClientLevel surveyed;

    @Override
    public Survey survey(Set<String> blockIds, int range) {
        if (failed || blockIds.isEmpty()) return Survey.NONE;
        var survey = new SightSurvey[1];
        survey[0] = new SightSurvey(new Loaded(blockIds), range, () -> surveys.remove(survey[0]));
        surveys.add(survey[0]);
        return survey[0];
    }

    /** Once per client tick, on SkyBlock. */
    void tick(Minecraft client) {
        if (surveys.isEmpty() || failed) return;
        Id before = CostMeter.enter(COST);
        try {
            if (surveyed != client.level) {
                surveyed = client.level;
                surveys.forEach(SightSurvey::reset);
            }
            if (client.level == null || client.player == null) return;
            var eye = client.player.getEyePosition();
            var from = new Vec3(eye.x, eye.y, eye.z);
            for (var survey : List.copyOf(surveys)) survey.tick(from);
        } catch (RuntimeException | LinkageError failure) {
            surveys.forEach(SightSurvey::reset);
            disable(failure);
        } finally {
            CostMeter.leave(before);
        }
    }

    /** The loaded world for one survey. A section's palette rules out most of it without reading a block. */
    private static final class Loaded implements SightSurvey.World {
        private final Map<Block, String> blocks = new IdentityHashMap<>();
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        Loaded(Set<String> ids) {
            for (String name : ids) {
                var id = Identifier.tryParse(name);
                if (id != null) BuiltInRegistries.BLOCK.getOptional(id).ifPresent(block -> blocks.put(block, name));
            }
        }

        private static ClientLevel level() { return Minecraft.getInstance().level; }

        @Override
        public boolean loaded(int chunkX, int chunkZ) { return RealChunks.has(level().getChunkSource(), chunkX, chunkZ); }

        @Override
        public boolean find(int chunkX, int chunkZ, int minY, int maxY, List<Vec3> into) {
            var level = level();
            if (!loaded(chunkX, chunkZ)) return false;
            var chunk = level.getChunk(chunkX, chunkZ);
            var sections = chunk.getSections();
            for (int i = 0; i < sections.length; i++) {
                int bottom = level.getSectionYFromSectionIndex(i) << 4;
                var section = sections[i];
                if (bottom + 15 < minY || bottom > maxY || section.hasOnlyAir()
                        || !section.maybeHas(state -> blocks.containsKey(state.getBlock()))) continue;
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            if (blocks.containsKey(section.getBlockState(x, y, z).getBlock())) {
                                into.add(new Vec3((chunkX << 4) + x, bottom + y, (chunkZ << 4) + z));
                            }
                        }
                    }
                }
            }
            return true;
        }

        @Override
        public SightedBlock at(Vec3 corner) {
            var level = level();
            var state = level.getBlockState(cursor.set(corner.x(), corner.y(), corner.z()));
            String id = blocks.get(state.getBlock());
            if (id == null) return null;
            var count = state.hasProperty(SeaPickleBlock.PICKLES) ? OptionalInt.of(state.getValue(SeaPickleBlock.PICKLES))
                    : state.hasProperty(BeehiveBlock.HONEY_LEVEL) ? OptionalInt.of(state.getValue(BeehiveBlock.HONEY_LEVEL))
                    : OptionalInt.empty();
            String above = BuiltInRegistries.BLOCK.getKey(level.getBlockState(cursor.move(0, 1, 0)).getBlock()).toString();
            return new SightedBlock(id, corner, above, count);
        }

        @Override
        public boolean clear(Vec3 corner) {
            var client = Minecraft.getInstance();
            var hit = blocker(client.level, client.player, client.player.getEyePosition(), corner.add(.5, .5, .5));
            return hit == null || hit.equals(corner);
        }
    }

    @Override
    public Optional<TargetBlock> aimed(double raise, int reach) {
        if (failed) return Optional.empty();
        try {
            var client = Minecraft.getInstance();
            var level = client.level;
            var player = client.player;
            if (level == null || player == null || !Double.isFinite(raise)) return Optional.empty();
            var start = player.getEyePosition().add(0, Math.clamp(raise, 0, 1), 0);
            var end = start.add(player.getLookAngle().scale(Math.clamp(reach, 1, 24)));
            var hit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (hit.getType() != HitResult.Type.BLOCK) return Optional.empty();
            var p = hit.getBlockPos();
            String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).toString();
            return Optional.of(new TargetBlock(id, new Vec3(p.getX(), p.getY(), p.getZ())));
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return Optional.empty();
        }
    }

    @Override
    public Optional<BlockCube> cube(Vec3 corner, int low, int high) {
        if (failed) return Optional.empty();
        try {
            var client = Minecraft.getInstance();
            var level = client.level;
            var player = client.player;
            if (level == null || player == null) return Optional.empty();
            var eye = player.getEyePosition();
            var cursor = new BlockPos.MutableBlockPos();
            var states = new IdentityHashMap<BlockState, VisibleCube.Cell>();
            return VisibleCube.cube(new Vec3(eye.x(), eye.y(), eye.z()), corner, low, high, (x, y, z) -> {
                if (!RealChunks.has(level.getChunkSource(), x >> 4, z >> 4)) return null;
                return states.computeIfAbsent(level.getBlockState(cursor.set(x, y, z)), state ->
                        new VisibleCube.Cell(state.isAir() ? null
                                : BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), !state.isSolidRender()));
            }, end -> level.clip(new ClipContext(eye, new net.minecraft.world.phys.Vec3(end.x(), end.y(), end.z()),
                    ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS);
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return Optional.empty();
        }
    }

    @Override
    public Optional<FacePlane> facePlane(int max) {
        if (failed) return Optional.empty();
        try {
            var client = Minecraft.getInstance();
            var level = client.level;
            var player = client.player;
            if (level == null || player == null || !(client.hitResult instanceof BlockHitResult hit)
                    || hit.getType() != HitResult.Type.BLOCK) return Optional.empty();
            var pos = hit.getBlockPos();
            var chunks = level.getChunkSource();
            if (!RealChunks.has(chunks, pos.getX() >> 4, pos.getZ() >> 4)) return Optional.empty();
            var start = level.getBlockState(pos);
            if (start.isAir()) return Optional.empty();
            var eye = player.getEyePosition();
            var cursor = new BlockPos.MutableBlockPos();
            return FaceWalk.read(new Vec3(eye.x(), eye.y(), eye.z()),
                    BuiltInRegistries.BLOCK.getKey(start.getBlock()).toString(),
                    new Vec3(pos.getX(), pos.getY(), pos.getZ()), hit.getDirection().getName(), max, p -> {
                int x = (int) p.x(), z = (int) p.z();
                if (!RealChunks.has(chunks, x >> 4, z >> 4)) return FaceWalk.Cell.UNLOADED;
                var state = level.getBlockState(cursor.set(x, (int) p.y(), z));
                if (state == start) return FaceWalk.Cell.SAME;
                return state.isAir() ? FaceWalk.Cell.AIR : FaceWalk.Cell.OTHER;
            }, end -> blocker(level, player, eye, end), shape(start.getShape(level, pos)))
                    .map(plane -> plane.withState(BlockStateParser.serialize(start)));
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return Optional.empty();
        }
    }

    @Override
    public Optional<FacePlane> cluster(int max) {
        if (failed) return Optional.empty();
        try {
            var client = Minecraft.getInstance();
            var level = client.level;
            var player = client.player;
            if (level == null || player == null || !(client.hitResult instanceof BlockHitResult hit)
                    || hit.getType() != HitResult.Type.BLOCK) return Optional.empty();
            var pos = hit.getBlockPos();
            var chunks = level.getChunkSource();
            if (!RealChunks.has(chunks, pos.getX() >> 4, pos.getZ() >> 4)) return Optional.empty();
            var start = level.getBlockState(pos);
            if (start.isAir()) return Optional.empty();
            var eye = player.getEyePosition();
            var cursor = new BlockPos.MutableBlockPos();
            return ClusterWalk.read(new Vec3(eye.x(), eye.y(), eye.z()),
                    BuiltInRegistries.BLOCK.getKey(start.getBlock()).toString(),
                    new Vec3(pos.getX(), pos.getY(), pos.getZ()), hit.getDirection().getName(), max, p -> {
                int x = (int) p.x(), z = (int) p.z();
                if (!RealChunks.has(chunks, x >> 4, z >> 4)) return FaceWalk.Cell.UNLOADED;
                return level.getBlockState(cursor.set(x, (int) p.y(), z)).getBlock() == start.getBlock()
                        ? FaceWalk.Cell.SAME : FaceWalk.Cell.OTHER;
            }, end -> blocker(level, player, eye, end), shape(start.getShape(level, pos)));
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return Optional.empty();
        }
    }

    @Override
    public Optional<BlockLine> line(int max) {
        if (failed) return Optional.empty();
        try {
            var client = Minecraft.getInstance();
            var level = client.level;
            var player = client.player;
            if (level == null || player == null || !(client.hitResult instanceof BlockHitResult hit)
                    || hit.getType() != HitResult.Type.BLOCK) return Optional.empty();
            var pos = hit.getBlockPos();
            var chunks = level.getChunkSource();
            if (!RealChunks.has(chunks, pos.getX() >> 4, pos.getZ() >> 4)) return Optional.empty();
            var start = level.getBlockState(pos);
            if (start.isAir()) return Optional.empty();
            var eye = player.getEyePosition();
            var cursor = new BlockPos.MutableBlockPos();
            return LineWalk.read(new Vec3(eye.x(), eye.y(), eye.z()),
                    BuiltInRegistries.BLOCK.getKey(start.getBlock()).toString(),
                    new Vec3(pos.getX(), pos.getY(), pos.getZ()), hit.getDirection().getName(),
                    player.getDirection().getName(), player.isShiftKeyDown(), max, p -> {
                int x = (int) p.x(), z = (int) p.z();
                if (!RealChunks.has(chunks, x >> 4, z >> 4)) return FaceWalk.Cell.UNLOADED;
                var state = level.getBlockState(cursor.set(x, (int) p.y(), z));
                if (state.getBlock() == start.getBlock()) return FaceWalk.Cell.SAME;
                return state.isAir() ? FaceWalk.Cell.AIR : FaceWalk.Cell.OTHER;
            }, end -> blocker(level, player, eye, end), shape(start.getShape(level, pos)));
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return Optional.empty();
        }
    }

    private static Vec3 blocker(ClientLevel level, LocalPlayer player, net.minecraft.world.phys.Vec3 eye, Vec3 end) {
        var hit = level.clip(new ClipContext(eye, new net.minecraft.world.phys.Vec3(end.x(), end.y(), end.z()),
                ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.MISS) return null;
        var p = hit.getBlockPos();
        return new Vec3(p.getX(), p.getY(), p.getZ());
    }

    /** The outline the game itself draws around the aimed block, as boxes; empty for a full cube. */
    private static List<Box> shape(VoxelShape outline) {
        if (outline.isEmpty() || Block.isShapeFullBlock(outline)) return List.of();
        var boxes = outline.toAabbs();
        if (boxes.size() > FacePlane.MAX_SHAPE) boxes = List.of(outline.bounds());
        return boxes.stream().map(b -> new Box(new Vec3(b.minX, b.minY, b.minZ), new Vec3(b.maxX, b.maxY, b.maxZ))).toList();
    }

    private void disable(Throwable failure) {
        failed = true;
        LoggerFactory.getLogger("skyblockultimate").warn("Visible block read disabled", failure);
    }

    @Override
    public List<VisibleBlock> near(Set<String> ids, int radius) {
        if (failed || ids.isEmpty()) return List.of();
        try {
            var client = Minecraft.getInstance();
            var level = client.level;
            var player = client.player;
            if (level == null || player == null) return List.of();
            var eye = player.getEyePosition();
            return VisibleCube.read(new Vec3(eye.x(), eye.y(), eye.z()), radius, cells(level, ids), inView(level, player, eye));
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return List.of();
        }
    }

    @Override
    public OptionalInt inSight(Set<String> ids, Vec3 middle, int radius, int enough) {
        if (failed || ids.isEmpty()) return OptionalInt.empty();
        try {
            var client = Minecraft.getInstance();
            var level = client.level;
            var player = client.player;
            if (level == null || player == null) return OptionalInt.empty();
            // With the border the scan reads round every block.
            int reach = Math.clamp(radius, 1, 12) + 1;
            int x = (int) Math.floor(middle.x()), z = (int) Math.floor(middle.z());
            for (int cx = x - reach >> 4; cx <= x + reach >> 4; cx++) {
                for (int cz = z - reach >> 4; cz <= z + reach >> 4; cz++) {
                    if (!RealChunks.has(level.getChunkSource(), cx, cz)) return OptionalInt.empty();
                }
            }
            var eye = player.getEyePosition();
            return VisibleCube.inSight(new Vec3(eye.x(), eye.y(), eye.z()), middle, radius, enough,
                    cells(level, ids), inView(level, player, eye));
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return OptionalInt.empty();
        }
    }

    @Override
    public boolean figureInSight(Vec3 feet) {
        if (failed) return false;
        try {
            var client = Minecraft.getInstance();
            return client.level != null && client.player != null && shown(feet)
                    && StandSight.sees(client.level, client.player, feet.x(), feet.y(), feet.z());
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return false;
        }
    }

    private static VisibleCube.Lookup cells(ClientLevel level, Set<String> ids) {
        var cursor = new BlockPos.MutableBlockPos();
        var states = new IdentityHashMap<BlockState, VisibleCube.Cell>();
        return (x, y, z) -> {
            if (!RealChunks.has(level.getChunkSource(), x >> 4, z >> 4)) return UNLOADED;
            return states.computeIfAbsent(level.getBlockState(cursor.set(x, y, z)), key -> {
                String id = BuiltInRegistries.BLOCK.getKey(key.getBlock()).toString();
                return new VisibleCube.Cell(ids.contains(id) ? id : null, !key.isSolidRender());
            });
        };
    }

    private static Predicate<Vec3> inView(ClientLevel level, LocalPlayer player, net.minecraft.world.phys.Vec3 eye) {
        return end -> level.clip(new ClipContext(eye, new net.minecraft.world.phys.Vec3(end.x(), end.y(), end.z()),
                ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }
}
