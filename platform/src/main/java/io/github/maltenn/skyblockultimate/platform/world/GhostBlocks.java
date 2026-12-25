package io.github.maltenn.skyblockultimate.platform.world;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Draws {@link Shape.Ghost} with the block's own model and texture, see-through. Faces between two ghosts and
 * against a solid block are left out, so nothing shimmers or shows twice.
 */
final class GhostBlocks {
    /** Light and neighbours change rarely, and the shape comes anew when the aim does. */
    private static final long REBUILD_NANOS = 500_000_000L;

    private record Face(BakedQuad quad, int color, int light) {}
    private record Cell(BlockPos corner, List<Face> faces) {}
    private record Mesh(ClientLevel level, long built, List<Cell> cells) {}

    private final Map<Shape.Ghost, Mesh> meshes = new IdentityHashMap<>();

    /** Nothing to preview: a kept mesh would keep the world it was built in, even after a warp. */
    void forget() {
        if (!meshes.isEmpty()) meshes.clear();
    }

    /** Whether the ghosts have a texture to draw. */
    boolean submit(Shape.Ghost ghost, Vec3 camera, PoseStack pose, SubmitNodeCollector collector) {
        var cells = mesh(ghost).cells();
        if (cells.isEmpty()) return false;
        collector.submitCustomGeometry(pose, RenderTypes.translucentMovingBlock(), (at, out) -> draw(cells, camera, at, out));
        return true;
    }

    boolean textured(Shape.Ghost ghost) {
        return !mesh(ghost).cells().isEmpty();
    }

    private static void draw(List<Cell> cells, Vec3 camera, PoseStack.Pose origin, VertexConsumer out) {
        var look = new QuadInstance();
        look.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        for (Cell cell : cells) {
            var pose = origin.copy();
            pose.translate((float) (cell.corner.getX() - camera.x), (float) (cell.corner.getY() - camera.y),
                    (float) (cell.corner.getZ() - camera.z));
            for (Face face : cell.faces) {
                look.setColor(face.color);
                look.setLightCoords(face.light);
                out.putBakedQuad(pose, face.quad, look);
            }
        }
    }

    private Mesh mesh(Shape.Ghost ghost) {
        var level = Minecraft.getInstance().level;
        long now = System.nanoTime();
        Mesh mesh = meshes.get(ghost);
        if (mesh == null || mesh.level != level || now - mesh.built > REBUILD_NANOS) {
            mesh = new Mesh(level, now, level == null || ghost.state().isEmpty() ? List.of() : build(ghost, level));
            // A feature replaces its shape on every new aim. The few on screen come back at once.
            // A Greenhouse layout shows several kinds of crops together: only what is due anyway goes first.
            if (meshes.size() > 8) meshes.values().removeIf(old -> now - old.built > REBUILD_NANOS);
            if (meshes.size() > 32) meshes.clear();
            meshes.put(ghost, mesh);
        }
        return mesh;
    }

    private static List<Cell> build(Shape.Ghost ghost, ClientLevel level) {
        BlockState state;
        try {
            state = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, ghost.state(), false).blockState();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException unknown) {
            return List.of();
        }
        var client = Minecraft.getInstance();
        var parts = new ArrayList<BlockStateModelPart>();
        client.getModelManager().getBlockStateModelSet().get(state).collectParts(RandomSource.create(42), parts);
        Set<BlockPos> own = new HashSet<>();
        for (var c : ghost.corners()) own.add(BlockPos.containing(c.x(), c.y(), c.z()));
        var cells = new ArrayList<Cell>();
        var cursor = new BlockPos.MutableBlockPos();
        for (BlockPos pos : own) {
            int light = LightCoordsUtil.pack(level.getBrightness(LightLayer.BLOCK, pos), level.getBrightness(LightLayer.SKY, pos));
            var faces = new ArrayList<Face>();
            for (var part : parts) {
                for (Direction side : Direction.values()) {
                    cursor.setWithOffset(pos, side);
                    var beyond = own.contains(cursor) ? state : level.getBlockState(cursor);
                    if (Block.shouldRenderFace(state, beyond, side)) add(part.getQuads(side), state, level, pos, light, ghost, faces);
                }
                add(part.getQuads(null), state, level, pos, light, ghost, faces);
            }
            if (!faces.isEmpty()) cells.add(new Cell(pos, List.copyOf(faces)));
        }
        return List.copyOf(cells);
    }

    private static void add(List<BakedQuad> quads, BlockState state, ClientLevel level, BlockPos pos, int light,
            Shape.Ghost ghost, List<Face> into) {
        for (var quad : quads) {
            var material = quad.materialInfo();
            int rgb = 0xFFFFFF;
            if (material.isTinted()) {
                var tint = Minecraft.getInstance().getBlockColors().getTintSource(state, material.tintIndex());
                if (tint != null) rgb = tint.colorInWorld(state, level, pos);
            }
            var side = material.shadeDirectionOverride() == null ? quad.direction() : material.shadeDirectionOverride();
            float shade = level.cardinalLighting().byFace(side);
            int color = (int) Math.round(ghost.opacity() * 255) << 24;
            for (int shift = 0; shift <= 16; shift += 8) {
                color |= Math.clamp(Math.round((rgb >> shift & 0xFF) * shade), 0, 255) << shift;
            }
            into.add(new Face(quad, color, light));
        }
    }
}
