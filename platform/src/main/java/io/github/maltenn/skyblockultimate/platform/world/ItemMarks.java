package io.github.maltenn.skyblockultimate.platform.world;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionfc;

/** The items of {@code Shape.Icon}, flat towards the player as a thrown item is, and hidden by blocks in front. */
final class ItemMarks {
    /** Item lists and skins arrive late, so an unknown item is asked for again. */
    private static final long AGAIN_NANOS = 2_000_000_000L;
    /** The ground pose draws a flat item half a block wide, two pixels up. */
    private static final float EDGE = .5f, UP = .125f;

    private record Known(ItemStackRenderState state, long read) {}

    private final Function<String, ItemStack> stacks;
    private final Map<String, Known> known = new HashMap<>();

    ItemMarks(Function<String, ItemStack> stacks) {
        this.stacks = stacks;
    }

    void forget() {
        if (!known.isEmpty()) known.clear();
    }

    boolean drawable(String itemId) {
        return !state(itemId).isEmpty();
    }

    /** @param centre of the item, @param size its edge in blocks */
    void submit(String itemId, Vec3 centre, float size, Vec3 camera, Quaternionfc facing, PoseStack pose,
            SubmitNodeCollector collector) {
        var state = state(itemId);
        if (state.isEmpty()) return;
        pose.pushPose();
        try {
            pose.translate((float) (centre.x - camera.x), (float) (centre.y - camera.y), (float) (centre.z - camera.z));
            pose.mulPose(new Matrix4f().rotation(facing));
            float scale = size / EDGE;
            pose.scale(scale, scale, scale);
            pose.translate(0, -UP, 0);
            state.submit(pose, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        } finally {
            pose.popPose();
        }
    }

    private ItemStackRenderState state(String itemId) {
        long now = System.nanoTime();
        var found = known.get(itemId);
        if (found != null && (!found.state.isEmpty() || now - found.read < AGAIN_NANOS)) return found.state;
        var state = new ItemStackRenderState();
        var client = Minecraft.getInstance();
        ItemStack stack = client.level == null ? ItemStack.EMPTY : stacks.apply(itemId);
        if (!stack.isEmpty()) {
            client.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.GROUND, client.level, null, 0);
        }
        known.put(itemId, new Known(state, now));
        return state;
    }
}
