package io.github.maltenn.skyblockultimate.platform.world;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.object.skull.SkullModelBase;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.phys.Vec3;

/** Draws {@link Shape.GhostHead} with the game's own head model and skin cache, see-through. */
final class GhostHeads {
    private final Map<String, ResolvableProfile> profiles = new HashMap<>();
    private SkullModelBase model;

    void submit(Shape.GhostHead head, Vec3 camera, PoseStack pose, SubmitNodeCollector collector) {
        var skin = skin(head.texture());
        if (skin == null) return;
        if (model == null) {
            model = SkullBlockRenderer.createModel(Minecraft.getInstance().getEntityModels(), SkullBlock.Types.PLAYER);
            if (model == null) return;
        }
        int color = (int) Math.round(head.opacity() * 255) << 24 | 0xFFFFFF;
        for (var corner : head.corners()) {
            pose.pushPose();
            try {
                pose.translate(corner.x() - camera.x, corner.y() - camera.y, corner.z() - camera.z);
                pose.mulPose(SkullBlockRenderer.TRANSFORMATIONS.freeTransformations(0));
                collector.submitModel(model, new SkullModelBase.State(), pose, skin.renderType(),
                        LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color, null, 0);
            } finally {
                pose.popPose();
            }
        }
    }

    boolean loaded(String texture) {
        return skin(texture) != null;
    }

    /** Null while the game still loads it: its stand-in would be somebody's face in a flower bed. */
    private PlayerSkinRenderCache.RenderInfo skin(String texture) {
        return Minecraft.getInstance().playerSkinRenderCache().lookup(profiles.computeIfAbsent(texture, GhostHeads::profile))
                .getNow(java.util.Optional.empty()).orElse(null);
    }

    /** Carries only the skin, so drawing it never looks a player up. */
    private static ResolvableProfile profile(String texture) {
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + texture + "\"}}}";
        String value = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        var id = UUID.nameUUIDFromBytes(texture.getBytes(StandardCharsets.UTF_8));
        return ResolvableProfile.createResolved(new GameProfile(id, "sbu_ghost",
                new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", value)))));
    }
}
