package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.core.render.BodyFadeRegistry;
import io.github.maltenn.skyblockultimate.platform.mixin.RenderSetupAccessor;
import io.github.maltenn.skyblockultimate.platform.mixin.RenderTypeAccessor;
import io.github.maltenn.skyblockultimate.platform.mixin.TextureBindingAccessor;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.slf4j.LoggerFactory;

/**
 * Draws chosen bodies see-through. While one is handed to the renderer, everything it is made of (model,
 * armor, worn head, held item) goes in with a see-through material and less alpha, so no part stays solid.
 * Both {@code BodyFades} and the bodies of a {@code RenderLimits.Veil} are drawn here.
 * Client thread only.
 */
public final class BodyFadeHook {
    public interface Extracted {}
    public interface Submitted {}
    public interface Collected {}

    public interface State {
        float sbu$fade();
        void sbu$fade(float opacity);
    }

    private static BodyFadeRegistry registry;
    private static Map<Integer, Integer> rules = Map.of();
    /** Materials and item faces repeat every frame. */
    private static final Map<RenderType, RenderType> CLEAR = new IdentityHashMap<>();
    private static final Map<ItemQuads, ItemQuads> FACES = new IdentityHashMap<>();
    /** Opacity of the body being handed over now, 1 outside of one. */
    private static float now = 1;
    private static boolean failed;
    private static long parts;

    private BodyFadeHook() {}

    public static boolean available() {
        return !failed && Extracted.class.isAssignableFrom(LevelExtractor.class)
                && Submitted.class.isAssignableFrom(EntityRenderDispatcher.class)
                && Collected.class.isAssignableFrom(SubmitNodeCollection.class)
                && State.class.isAssignableFrom(LivingEntityRenderState.class);
    }

    public static void tick(Minecraft client, BodyFadeRegistry service, boolean skyblock) {
        registry = service;
        boolean ready = available();
        service.report(ready);
        rules = ready && skyblock && client.level != null ? service.current() : Map.of();
        if (rules.isEmpty() && !VeilHook.fades()) {
            CLEAR.clear();
            FACES.clear();
        }
    }

    /** The game makes a new state for each frame, so only a faded body is marked. */
    public static void extract(Entity entity, EntityRenderState state) {
        if (rules.isEmpty() && !VeilHook.fades()) return;
        if (!(entity instanceof LivingEntity) || !(state instanceof State target)) return;
        try {
            // Two features may name one body: the fainter wish stands, never one on top of the other.
            int percent = Math.min(rules.isEmpty() ? 100 : percent(entity), VeilHook.fade(entity));
            if (percent < 100) target.sbu$fade(percent / 100f);
        } catch (RuntimeException | LinkageError error) {
            fail(error);
        }
    }

    /** A rider and its mount are one creature with one name over them. */
    private static int percent(Entity entity) {
        // Hypixel's own player-shaped mobs do not have an account's id.
        if (entity instanceof Player player && player.getUUID().version() == 4) return 100;
        Integer own = rules.get(entity.getId());
        if (own != null) return own;
        for (Entity seat = entity.getVehicle(); seat != null; seat = seat.getVehicle()) {
            Integer below = rules.get(seat.getId());
            if (below != null) return below;
        }
        for (Entity rider : entity.getPassengers()) {
            Integer above = rules.get(rider.getId());
            if (above != null) return above;
        }
        return 100;
    }

    public static float opacity(EntityRenderState state) {
        return failed || !(state instanceof State faded) ? 1 : faded.sbu$fade();
    }

    public static void begin(float opacity) {
        now = opacity;
    }

    public static void end() {
        now = 1;
    }

    /** Whether the body handed over right now is faded. Asked for every model of a frame. */
    public static boolean fading() {
        return now < 1;
    }

    /** A shine is a second pass over a solid model. Without that model under it, it would float. */
    public static boolean shineOnly(RenderType type) {
        return fading() && type.forceSolidModelPhase();
    }

    /** Models drawn see-through so far, for the game test. */
    public static long parts() {
        return parts;
    }

    public static RenderType material(RenderType type) {
        if (!fading() || type.isOutline()) return type;
        parts++;
        if (type.hasBlending()) return type;
        try {
            return CLEAR.computeIfAbsent(type, solid -> clear(solid, RenderTypes::entityTranslucentCull));
        } catch (RuntimeException | LinkageError error) {
            fail(error);
            return type;
        }
    }

    /** The same material when it has no plain texture: that part then stays solid. */
    private static RenderType clear(RenderType type, Function<Identifier, RenderType> make) {
        var setup = (RenderSetupAccessor) (Object) ((RenderTypeAccessor) type).sbu$state();
        return setup.sbu$textures().get("Sampler0") instanceof TextureBindingAccessor texture
                ? make.apply(texture.sbu$location()) : type;
    }

    public static int color(int argb) {
        return fading() ? faded(argb, now) : argb;
    }

    static int faded(int argb, float opacity) {
        return Math.round((argb >>> 24) * opacity) << 24 | argb & 0xFFFFFF;
    }

    /** Untinted faces take their colour from a new first tint, so that they can carry the alpha. */
    public static int[] tints(int[] layers) {
        return fading() ? tints(layers, now) : layers;
    }

    static int[] tints(int[] layers, float opacity) {
        int[] result = new int[layers.length + 1];
        result[0] = faded(-1, opacity);
        for (int i = 0; i < layers.length; i++) result[i + 1] = faded(layers[i], opacity);
        return result;
    }

    public static ItemQuads faces(ItemQuads quads) {
        if (!fading()) return quads;
        ItemQuads known = FACES.get(quads);
        if (known != null) return known;
        try {
            known = clear(quads);
        } catch (RuntimeException | LinkageError error) {
            fail(error);
            return quads;
        }
        if (FACES.size() >= 512) FACES.clear();
        FACES.put(quads, known);
        return known;
    }

    private static ItemQuads clear(ItemQuads quads) {
        List<BakedQuad> all = new ArrayList<>(quads.all().size());
        for (BakedQuad q : quads.all()) {
            var m = q.materialInfo();
            RenderType type = m.itemRenderType().hasBlending() ? m.itemRenderType()
                    : clear(m.itemRenderType(), RenderTypes::itemTranslucent);
            var material = new BakedQuad.MaterialInfo(m.sprite(), m.layer(), type, type, type,
                    m.isTinted() ? m.tintIndex() + 1 : 0, m.shadeDirectionOverride(), m.lightEmission());
            all.add(new BakedQuad(q.position0(), q.position1(), q.position2(), q.position3(), q.packedUV0(),
                    q.packedUV1(), q.packedUV2(), q.packedUV3(), q.direction(), material));
        }
        return new ItemQuads(all, List.of(), all);
    }

    private static void fail(Throwable error) {
        if (failed) return;
        failed = true;
        now = 1;
        rules = Map.of();
        if (registry != null) registry.report(false);
        LoggerFactory.getLogger("skyblockultimate").warn("Drawing all mobs solid", error);
    }
}
