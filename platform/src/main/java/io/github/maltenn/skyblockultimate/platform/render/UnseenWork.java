package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import org.slf4j.LoggerFactory;

/**
 * Skips work of which nothing can be seen (docs/performance.md, "Smart skip"). SkyBlock builds name tags,
 * holograms and effects from invisible armor stands, and the game prepares, submits and ticks each as a
 * whole mob. Every rule here must leave the picture exactly as it was: when in doubt, the game does its
 * usual work. The crowd game test compares the pictures.
 */
public final class UnseenWork {
    public interface PushApplied {}
    public interface TickApplied {}
    public interface LayersApplied {}
    public interface WidthApplied {}

    /** How far the game draws name tags. */
    private static final double NAME_RANGE_SQ = 64.0 * 64.0;
    private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();
    private static final String VANILLA_LAYERS = "net.minecraft.client.renderer.entity.layers.";

    private static RenderLimitRegistry registry;
    private static BooleanSupplier onSkyblock = () -> false;
    private static boolean on;
    private static boolean failed;
    private static boolean noMinecarts;
    private static WeakReference<ClientLevel> world = new WeakReference<>(null);
    private static final TagWidths<Component> TAGS = new TagWidths<>(UnseenWork::looksSame);
    private static int ticks;
    private static int frames;
    private static long skipped;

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
                && WidthApplied.class.isAssignableFrom(SubmitNodeCollection.class);
    }

    public static String status() {
        return (failed ? "failed, off" : !available() ? "partly applied" : on ? "on" : "off") + ", "
                + (registry == null ? 0 : registry.unseenEntities()) + " entities skipped per frame";
    }

    /** Once per client tick. */
    public static void tick(Minecraft client) {
        if (registry == null) return;
        on = !failed && client.level != null && client.player != null && registry.skipsUnseenWork()
                && onSkyblock.getAsBoolean();
        if (!world.refersTo(client.level)) {
            world = new WeakReference<>(client.level);
            TAGS.clear();
        }
        if (++ticks < 20) return;
        ticks = 0;
        // Fonts can be reloaded and entities leave, so nothing measured is kept for long.
        TAGS.clear();
        registry.reportUnseen(available(), on && frames > 0 ? (int) (skipped / frames) : 0);
        frames = 0;
        skipped = 0;
    }

    /** Before a frame's entities are chosen. */
    public static void frame() {
        frames++;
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
            if (stand.isCustomNameVisible() && stand.distanceToSqr(x, y, z) < NAME_RANGE_SQ) return false;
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

    private static void fail(Throwable error) {
        if (failed) return;
        failed = true;
        on = false;
        noMinecarts = false;
        LoggerFactory.getLogger("skyblockultimate").error("Smart skip failed, doing the game's usual work", error);
    }
}
