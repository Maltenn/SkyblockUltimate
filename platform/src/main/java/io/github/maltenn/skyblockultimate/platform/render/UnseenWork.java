package io.github.maltenn.skyblockultimate.platform.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.platform.mixin.FontAccessor;
import io.github.maltenn.skyblockultimate.platform.mixin.RenderSetupAccessor;
import io.github.maltenn.skyblockultimate.platform.mixin.RenderTypeAccessor;
import io.github.maltenn.skyblockultimate.platform.mixin.TextureBindingAccessor;
import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.slf4j.LoggerFactory;

/**
 * Skips work of which nothing can be seen (docs/performance.md, "Smart skip"). SkyBlock builds name tags,
 * holograms and effects from invisible armor stands, and the game prepares, submits and ticks each as a
 * whole mob. The far sides of items, and heads and signs outside the view, are left out too. Every rule
 * here must leave the picture exactly as it was: when in doubt, the game does its usual work. The crowd
 * game test compares the pictures.
 */
public final class UnseenWork {
    public interface PushApplied {}
    public interface TickApplied {}
    public interface LayersApplied {}
    public interface WidthApplied {}
    public interface FacesApplied {}
    public interface LevelFacesApplied {}
    public interface BlocksApplied {}
    public interface BlockViewApplied {}
    public interface SignApplied {}
    public interface AlphaApplied {}
    public interface ModelApplied {}
    public interface PartsApplied {}
    public interface LettersApplied {}

    /** How far the game draws name tags unless the server sets another distance. */
    private static final double NAME_RANGE_SQ = 64.0 * 64.0;
    private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();
    /** No head, sign, banner or chest reaches farther out of its block. */
    private static final double BLOCK_REACH = 1.5;
    private static final String VANILLA_LAYERS = "net.minecraft.client.renderer.entity.layers.";

    private static RenderLimitRegistry registry;
    private static BooleanSupplier onSkyblock = () -> false;
    private static boolean on;
    private static boolean failed;
    private static boolean noMinecarts;
    private static WeakReference<ClientLevel> world = new WeakReference<>(null);
    private static final TagWidths<Component> TAGS = new TagWidths<>(UnseenWork::looksSame);
    private static final SteadyText<FormattedCharSequence, Font.PreparedText> LETTERS =
            new SteadyText<>(UnseenWork::steady);
    private static final BackFaces FACES = new BackFaces();
    /** See-through places by texture. Filled whether on or not, as a texture is only read once. */
    private static final Map<GpuTexture, ModelTexture> LOOKS = new WeakHashMap<>();
    /** The one plain texture a kind of model is drawn with; {@code NO_TEXTURE} when it is not that simple. */
    private static final Map<RenderType, Identifier> TEXTURES = new IdentityHashMap<>();
    private static final Identifier NO_TEXTURE = Identifier.fromNamespaceAndPath("skyblockultimate", "none");
    /** Kinds of model that hide whatever is behind them. */
    private static final Set<RenderType> COVERING = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Matrix4f INVERSE = new Matrix4f();
    private static final Vector3f EYE = new Vector3f();
    private static final Matrix4f TURNED = new Matrix4f();
    private static final Matrix4f PROJECTED = new Matrix4f();
    private static final ScreenGrid SCREEN = new ScreenGrid();
    private static ModelTexture model;
    private static boolean covering;
    private static boolean levelFaces;
    private static Frustum view;
    private static int ticks;
    private static int frames;
    private static long skipped;
    private static long faces;
    private static long blocks;
    private static long parts;
    private static int partsPerFrame;
    private static boolean buildsAllParts;
    private static boolean buildsAllNames;
    private static int facesPerFrame;
    private static int blocksPerFrame;

    private UnseenWork() {
    }

    public static void install(RenderLimitRegistry limits, BooleanSupplier skyblock) {
        registry = limits;
        onSkyblock = skyblock;
    }

    public static boolean available() {
        return !failed && RenderLimitHook.entityHookApplied() && NameTagTextHook.applied()
                && PushApplied.class.isAssignableFrom(ArmorStand.class)
                && TickApplied.class.isAssignableFrom(ClientLevel.class)
                && LayersApplied.class.isAssignableFrom(LivingEntityRenderer.class)
                && WidthApplied.class.isAssignableFrom(SubmitNodeCollection.class)
                && FacesApplied.class.isAssignableFrom(ItemFeatureRenderer.class)
                && LevelFacesApplied.class.isAssignableFrom(LevelRenderer.class)
                && BlocksApplied.class.isAssignableFrom(BlockEntityRenderDispatcher.class)
                && BlockViewApplied.class.isAssignableFrom(LevelExtractor.class)
                && SignApplied.class.isAssignableFrom(AbstractSignRenderer.class)
                && AlphaApplied.class.isAssignableFrom(TextureResources.class)
                && ModelApplied.class.isAssignableFrom(ModelFeatureRenderer.class)
                && PartsApplied.class.isAssignableFrom(ModelPart.class)
                && LettersApplied.class.isAssignableFrom(TextFeatureRenderer.class)
                && SolidBox.Made.class.isAssignableFrom(ModelPart.Cube.class);
    }

    public static String status() {
        return (failed ? "failed, off" : !available() ? "partly applied" : on ? "on" : "off") + ", "
                + (registry == null ? 0 : registry.unseenEntities()) + " entities, " + blocksPerFrame
                + " heads and signs, " + facesPerFrame + " item and model faces and " + partsPerFrame
                + " empty model parts skipped per frame";
    }

    /** Head and sign blocks left out per frame, over the last second. */
    public static int blocksPerFrame() {
        return blocksPerFrame;
    }

    /** Faces of items and models left out per frame, over the last second. */
    public static int facesPerFrame() {
        return facesPerFrame;
    }

    /** See-through boxes of models left out per frame, over the last second. */
    public static int partsPerFrame() {
        return partsPerFrame;
    }

    /** For the game test: builds models whole, so that everything else can be compared by itself. */
    public static void buildAllParts(boolean all) {
        buildsAllParts = all;
    }

    /** For the game test: names as they were built before their letters were kept, to compare that step by itself. */
    public static void buildAllNames(boolean all) {
        buildsAllNames = all;
    }

    static boolean buildsAllNames() {
        return buildsAllNames;
    }

    /** Once per client tick. */
    public static void tick(Minecraft client) {
        if (registry == null) return;
        on = !failed && client.level != null && client.player != null && registry.skipsUnseenWork()
                && onSkyblock.getAsBoolean();
        if (!world.refersTo(client.level)) {
            world = new WeakReference<>(client.level);
            TAGS.clear();
            LETTERS.clear();
        }
        if (++ticks < 20) return;
        ticks = 0;
        // Fonts can be reloaded, options change and entities leave, so nothing measured is kept for long.
        TAGS.clear();
        LETTERS.clear();
        TEXTURES.clear();
        COVERING.clear();
        registry.reportUnseen(available(), on && frames > 0 ? (int) (skipped / frames) : 0);
        partsPerFrame = on && frames > 0 ? (int) (parts / frames) : 0;
        parts = 0;
        facesPerFrame = on && frames > 0 ? (int) (faces / frames) : 0;
        blocksPerFrame = on && frames > 0 ? (int) (blocks / frames) : 0;
        frames = 0;
        skipped = 0;
        faces = 0;
        blocks = 0;
    }

    /** Before a frame's entities are chosen. */
    public static void frame() {
        frames++;
        LETTERS.frame();
    }

    /** Before the client ticks its entities. */
    public static void beforeEntities(ClientLevel level) {
        noMinecarts = false;
        if (!on) return;
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof AbstractMinecart) return;
        }
        noMinecarts = true;
    }

    /**
     * Every armor stand looks through all entities around it for minecarts to push, every tick. In a
     * crowd of stands that is most of the entity tick, and without minecarts it never finds one.
     */
    public static boolean nothingToPush(ArmorStand stand) {
        return noMinecarts && on && stand.level().isClientSide();
    }

    /**
     * True for an armor stand in view of which the game would draw nothing: invisible, bare, not
     * glowing or burning, and without a name within the range names are drawn at.
     */
    public static boolean drawsNothing(Entity entity, double x, double y, double z) {
        if (!on || !(entity instanceof ArmorStand stand) || !stand.isInvisible()) return false;
        try {
            if (stand.isCustomNameVisible() && nameDrawn(stand, stand.distanceToSqr(x, y, z))) return false;
            for (EquipmentSlot slot : SLOTS) {
                if (!stand.getItemBySlot(slot).isEmpty()) return false;
            }
            Minecraft client = Minecraft.getInstance();
            LocalPlayer player = client.player;
            if (player == null || !stand.isInvisibleTo(player) || stand.isOnFire()
                    || client.shouldEntityAppearGlowing(stand)) {
                return false;
            }
            skipped++;
            return true;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    /** The server can set the distance for each entity, up to 512 blocks. */
    private static boolean nameDrawn(ArmorStand stand, double distanceSq) {
        return distanceSq < NAME_RANGE_SQ || nameDrawn(distanceSq, stand.getAttributeValue(Attributes.NAME_TAG_DISTANCE),
                stand.getAttributeValue(Attributes.BELOW_NAME_DISTANCE));
    }

    /** The score below a name has a distance of its own and is drawn without the name too. */
    static boolean nameDrawn(double distanceSq, double nameDistance, double scoreDistance) {
        double reach = Math.max(nameDistance, scoreDistance);
        return distanceSq < reach * reach;
    }

    /** True when an invisible stand wears nothing its layers could draw. Other mods' layers always run. */
    public static boolean bareLayers(LivingEntityRenderState state, List<? extends RenderLayer<?, ?>> layers) {
        if (!on || !(state instanceof ArmorStandRenderState stand) || !stand.isInvisible) return false;
        if (!stand.headEquipment.isEmpty() || !stand.chestEquipment.isEmpty() || !stand.legsEquipment.isEmpty()
                || !stand.feetEquipment.isEmpty() || !stand.headItem.isEmpty() || stand.wornHeadType != null
                || !stand.rightHandItemState.isEmpty() || !stand.leftHandItemState.isEmpty()) {
            return false;
        }
        for (int i = 0; i < layers.size(); i++) {
            if (!layers.get(i).getClass().getName().startsWith(VANILLA_LAYERS)) return false;
        }
        return true;
    }

    /** The tag as drawn before when it is equal to it, so the game reuses its line and we its width. */
    public static Component tag(Entity entity, Component drawn) {
        return on && drawn != null ? TAGS.same(entity.getId(), drawn) : drawn;
    }

    /** Our own replacement tags are kept by their cache already, so only their width is missing. */
    public static Component rewritten(Component tag, Component drawn) {
        if (on && drawn != tag && drawn != null) TAGS.repeats(drawn);
        return drawn;
    }

    /**
     * Equal in everything that is drawn. The game puts a hover text with the whole name on the outer part
     * of every tag; comparing that each frame costs more than the rest. On the outer part an unset
     * format and one that is off are the same, inside they are not, so there the game's comparison decides.
     */
    static boolean looksSame(Component a, Component b) {
        if (a == b) return true;
        Style left = a.getStyle();
        Style right = b.getStyle();
        return a.getSiblings().equals(b.getSiblings()) && a.getContents().equals(b.getContents())
                && Objects.equals(left.getColor(), right.getColor())
                && Objects.equals(left.getShadowColor(), right.getShadowColor()) && left.isBold() == right.isBold()
                && left.isItalic() == right.isItalic() && left.isUnderlined() == right.isUnderlined()
                && left.isStrikethrough() == right.isStrikethrough() && left.isObfuscated() == right.isObfuscated()
                && left.getFont().equals(right.getFont());
    }

    /** The width measured before for this very tag, or -1. */
    public static int width(Object text) {
        return on && text instanceof Component name ? TAGS.width(name) : -1;
    }

    public static void measured(Object text, int width) {
        if (on && text instanceof Component name) TAGS.measured(name, width);
    }

    public static boolean keepsLetters() {
        return on && !buildsAllNames;
    }

    /** The placed letters of a line of text in the world, those of the frame before when it is the same line. */
    public static Font.PreparedText letters(Font font, FormattedCharSequence line, float x, float y, int color,
            boolean shadow, int background, Supplier<Font.PreparedText> place) {
        Object glyphs;
        try {
            // The fonts' own plain white glyph is made anew whenever they are loaded again.
            glyphs = ((FontAccessor) font).sbu$provider().effect();
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return place.get();
        }
        return LETTERS.letters(line, font, glyphs, new SteadyText.Look(x, y, color, shadow, background), place);
    }

    /** Not for scrambled text, which changes every frame, nor for player heads, whose skin may still be loading. */
    private static boolean steady(FormattedCharSequence line) {
        return line.accept((position, style, letter) -> !style.isObfuscated()
                && style.getFont() instanceof FontDescription.Resource);
    }

    /** While {@code work} runs, block entities outside the camera's view are left out. */
    public static void withView(Frustum camera, Runnable work) {
        view = on ? camera : null;
        try {
            work.run();
        } finally {
            view = null;
        }
    }

    /**
     * The game draws every head, sign, banner and chest of a map section as soon as a corner of the
     * section is in view. Only for the camera itself: a shader's shadows look from elsewhere.
     */
    public static boolean outOfView(BlockEntity block) {
        if (view == null || !(block instanceof SkullBlockEntity || block instanceof SignBlockEntity
                || block instanceof BannerBlockEntity || block instanceof ChestBlockEntity)) {
            return false;
        }
        if (view.isVisible(new AABB(block.getBlockPos()).inflate(BLOCK_REACH))) return false;
        blocks++;
        return true;
    }

    /** While the world's own items are built; items in menus and in the hand are seen differently. */
    public static <T> T inLevel(Supplier<T> build) {
        levelFaces = on;
        if (on) aim();
        try {
            return build.get();
        } finally {
            levelFaces = false;
        }
    }

    private static void aim() {
        try {
            GameRenderer game = Minecraft.getInstance().gameRenderer;
            RenderTarget picture = game.mainRenderTarget();
            SCREEN.set(game.mainCamera().getViewRotationMatrix(TURNED),
                    game.mainCamera().getViewRotationProjectionMatrix(PROJECTED), picture.width, picture.height);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    /** The faces of an item in the world that can be seen from the camera. */
    public static List<BakedQuad> facing(PoseStack.Pose pose, List<BakedQuad> quads) {
        if (!levelFaces || quads.size() < 2) return quads;
        try {
            List<BakedQuad> seen = FACES.facing(pose.pose(), quads, UnseenWork::oneSided);
            faces += quads.size() - seen.size();
            return seen;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return quads;
        }
    }

    private static boolean oneSided(BakedQuad quad) {
        return ((RenderTypeAccessor) quad.materialInfo().itemRenderType()).sbu$pipeline().isCull();
    }

    /** Only the game's own skins and entity textures: other mods may repaint theirs later. */
    public static void textureLoaded(Supplier<String> label, NativeImage image, GpuSampler sampler,
                                     TextureResources texture) {
        if (failed || sampler.getMagFilter() != FilterMode.NEAREST || sampler.getMinFilter() != FilterMode.NEAREST) {
            return;
        }
        try {
            String name = label.get();
            if (!name.startsWith("minecraft:textures/entity/") && !name.startsWith("minecraft:skins/")) return;
            ModelTexture look = ModelTexture.of(image);
            if (look != null) LOOKS.put(texture.texture(), look);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    /** Before a model is turned into vertices. */
    public static void beforeModel(ModelFeatureRenderer.Submit<?> submit) {
        model = null;
        if (!on || buildsAllParts || submit.uvMapping() != null || submit.sheetedDecalPose() != null) return;
        try {
            Identifier texture = TEXTURES.computeIfAbsent(submit.renderType(), UnseenWork::plainTexture);
            if (texture == NO_TEXTURE) return;
            model = LOOKS.get(Minecraft.getInstance().getTextureManager().getTexture(texture).textureView().texture());
            covering = model != null && levelFaces && submit.tintedColor() >>> 24 == 255
                    && COVERING.contains(submit.renderType());
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    public static void afterModel() {
        model = null;
    }

    /** What to build of a box of the model being built; null when nothing of it can be seen. */
    public static ModelPart.Cube seen(ModelPart.Cube cube, PoseStack.Pose pose) {
        if (model == null) return cube;
        try {
            if (model.clear(cube)) {
                parts++;
                return null;
            }
            SolidBox box = covering ? model.solid(cube) : null;
            if (box == null) return cube;
            ModelPart.Cube seen = box.seen(pose.pose(), cube, INVERSE, EYE, SCREEN.reach());
            if (seen != cube && box.alongPixels(pose.pose(), SCREEN)) return cube;
            faces += cube.polygons.length - seen.polygons.length;
            return seen;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return cube;
        }
    }

    /** Only where the game drops see-through pixels and does not slide the texture along. */
    private static Identifier plainTexture(RenderType type) {
        RenderTypeAccessor drawn = (RenderTypeAccessor) type;
        RenderSetupAccessor setup = (RenderSetupAccessor) (Object) drawn.sbu$state();
        if (setup.sbu$transform() != TextureTransform.DEFAULT_TEXTURING
                || !drawn.sbu$pipeline().getShaderDefines().values().containsKey("ALPHA_CUTOUT")
                || !(setup.sbu$textures().get("Sampler0") instanceof TextureBindingAccessor texture)) {
            return NO_TEXTURE;
        }
        Identifier location = texture.sbu$location();
        // Improved transparency blends every layer, so there the far side of a player might show through.
        if (type == RenderTypes.entityCutout(location) || type == RenderTypes.entityCutout(location, false)
                || type == RenderTypes.entityCutoutZOffset(location)
                || type == RenderTypes.entityCutoutZOffset(location, false)
                || type == RenderTypes.armorCutoutNoCull(location)
                || !Minecraft.getInstance().gameRenderer.useImprovedTransparency()
                && (type == RenderTypes.entityTranslucent(location)
                || type == RenderTypes.entityTranslucent(location, false))) {
            COVERING.add(type);
        }
        return location;
    }

    /** Most signs have empty lines, and an empty line is still laid out and handed on. */
    public static boolean emptyLine(FormattedCharSequence line) {
        return on && line == FormattedCharSequence.EMPTY;
    }

    private static void fail(Throwable error) {
        if (failed) return;
        failed = true;
        on = false;
        noMinecarts = false;
        model = null;
        LoggerFactory.getLogger("skyblockultimate").error("Smart skip failed, doing the game's usual work", error);
    }
}
