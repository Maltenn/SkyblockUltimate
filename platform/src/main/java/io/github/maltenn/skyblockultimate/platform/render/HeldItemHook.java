package io.github.maltenn.skyblockultimate.platform.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.maltenn.skyblockultimate.api.render.HeldItems;
import io.github.maltenn.skyblockultimate.api.render.HeldItems.View;
import io.github.maltenn.skyblockultimate.core.render.HeldItemRegistry;
import io.github.maltenn.skyblockultimate.domain.item.LorePatterns;
import io.github.maltenn.skyblockultimate.platform.item.ItemBridge;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity.SwingDescription;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import org.slf4j.LoggerFactory;

/** A local playback clock. No swing calls, edits to the player's state or extra pose pushes. */
public final class HeldItemHook {
    private static boolean poseSeen;
    private static boolean swingSeen;
    private static boolean failed;
    private static View view;
    private static LocalPlayer owner;
    private static SwingDescription observed;
    private static SwingDescription playback;
    private static ItemStack source;
    private static int lastTick;
    private static float elapsed;
    private static boolean cycling;
    private static PoseStack.Pose scratch;
    private static long draws;
    private static final ItemStack[] SIZED = new ItemStack[2];
    private static final float[] SIZES = new float[2];
    private static View sizedView;
    private static long visualSwings;

    public static long visualSwings() {
        return visualSwings;
    }

    private HeldItemHook() {}

    public static boolean available() {
        return poseSeen && swingSeen && !failed;
    }

    public static long transformedHands() {
        return draws;
    }

    public static void tick(Minecraft client, HeldItemRegistry registry, boolean skyblock) {
        try {
            registry.report(available());
            View next = skyblock && available() && client.player != null && client.level != null
                    && client.options.getCameraType().isFirstPerson() && client.getCameraEntity() == client.player
                    ? registry.current() : null;
            if (next == null && view == null) return;
            if (view != next || owner != client.player) {
                view = next;
                owner = next == null ? null : client.player;
                playback = null;
                source = null;
                observed = null;
            }
            if (owner == null) return;
            var real = owner.getCurrentSwing();
            // During continuous mining vanilla may restart at half duration. Keep the
            // visual cycle independent of those restarts and of the effect amplifier.
            boolean mining = client.gameMode != null && client.gameMode.isDestroying();
            // Each accepted swing creates a fresh description, even for the same animation.
            if (real != observed) {
                observed = real;
                if (real != null && !(mining && playing(real.hand(), owner.getMainHandItem())
                        && real.hand() == InteractionHand.MAIN_HAND)) {
                    playback = null;
                    source = null;
                    if (view.steady() || view.speed() != 100) begin(real);
                }
            }
            if (playback != null) {
                elapsed += owner.tickCount - lastTick;
                lastTick = owner.tickCount;
                cycling = mining && playback.hand() == InteractionHand.MAIN_HAND;
                if (cycling) elapsed %= cycleTicks();
                source = follow(source, owner.getItemInHand(playback.hand()));
                // Hold the end pose until vanilla also finishes, or a fast swing would play twice.
                if (source == null || !cycling && playback != real && view.progress(elapsed, duration()) >= 1) {
                    playback = null;
                    source = null;
                }
            }
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    /**
     * The stack the swing belongs to now, or null when another item is held. The server may send the
     * same item again at any time; vanilla goes on drawing it, so the swing goes on too. With new lore or
     * counters that is only so while {@link HeldStillHook} keeps the hand still.
     */
    static ItemStack follow(ItemStack swung, ItemStack held) {
        return swung == held || ItemStack.matches(swung, held) || HeldStillHook.follows(swung, held) ? held : null;
    }

    private static void begin(SwingDescription swing) {
        source = owner.getItemInHand(swing.hand());
        if (!eligible(source)) {
            source = null;
            return;
        }
        playback = swing;
        lastTick = owner.tickCount;
        cycling = false;
        elapsed = 0;
    }

    private static int duration() {
        return Math.max(1, view.steady() ? playback.animation().duration() : playback.durationTicks());
    }

    private static float cycleTicks() {
        return duration() * 100f / view.speed();
    }

    /** Observe the existing use-item callback. A real swing takes precedence. */
    public static void use(Player player, InteractionHand hand, ItemBridge items) {
        if (view == null || !view.ability() || player != owner) return;
        try {
            var stack = player.getItemInHand(hand);
            if (player.isSwinging() || !eligible(stack) || !rightClick(items.plainOf(stack).lore())) return;
            begin(new SwingDescription(hand, SwingAnimation.DEFAULT, SwingAnimation.DEFAULT.duration()));
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    static boolean rightClick(List<String> lore) {
        var pattern = LorePatterns.ABILITY.compiled();
        for (String line : lore) {
            var match = pattern.matcher(line);
            if (!match.matches()) continue;
            String key = match.group("key");
            if ("RIGHT CLICK".equals(key) || "SNEAK RIGHT CLICK".equals(key)) return true;
        }
        return false;
    }

    private static boolean eligible(ItemStack stack) {
        return !stack.isEmpty() && !stack.is(Items.MAP) && !stack.is(Items.FILLED_MAP)
                && !stack.has(DataComponents.MAP_ID);
    }

    private static boolean playing(InteractionHand hand, ItemStack stack) {
        return playback != null && playback.hand() == hand && stack == source;
    }

    public static SwingDescription animation(SwingDescription original, InteractionHand hand, ItemStack stack) {
        swingSeen = true;
        if (view == null || !playing(hand, stack)) return original;
        if (original == null) visualSwings++;
        return playback;
    }

    public static float draw(PlayerRenderState player, InteractionHand hand, ItemStack stack,
                             PoseStack poses, float partial, float progress) {
        poseSeen = true;
        if (view == null) return progress;
        try {
            if (!eligible(stack)) return progress;
            boolean right = (player.avatarRenderState.mainArm == HumanoidArm.RIGHT)
                    == (hand == InteractionHand.MAIN_HAND);
            float size = size(stack, hand) / 100f;
            float side = right ? 1 : -1;
            // Scale around a point inside the model, not the camera (which would cancel in projection).
            if (scratch == null) scratch = new PoseStack.Pose();
            scratch.set(poses.last());
            scratch.translate(side * (.42f + view.sideways() / 100f), -.3f + view.height() / 100f,
                    -.72f + view.depth() / 100f);
            var turn = view.turn();
            if (turn != HeldItems.Turn.NONE) {
                if (turn.tip() != 0) scratch.rotateDegrees(Axis.XP, -turn.tip());
                if (turn.swing() != 0) scratch.rotateDegrees(Axis.YP, -side * turn.swing());
                if (turn.roll() != 0) scratch.rotateDegrees(Axis.ZP, -side * turn.roll());
            }
            scratch.scale(size, size, size);
            scratch.translate(side * -.42f, .3f, .72f);
            float result = progress;
            if (playing(hand, stack)) {
                float time = elapsed + partial;
                result = view.progress(cycling ? time % cycleTicks() : time, duration());
            }
            poses.last().set(scratch);
            draws++;
            return result;
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
            return progress;
        }
    }

    /** Reads the name only when the hand holds another stack than in the last frame. */
    private static float size(ItemStack stack, InteractionHand hand) {
        if (view.items().isEmpty()) return view.size();
        int index = hand.ordinal();
        if (sizedView != view) {
            sizedView = view;
            SIZED[0] = SIZED[1] = null;
        }
        if (SIZED[index] != stack) {
            SIZED[index] = stack;
            SIZES[index] = view.size(stack.getHoverName().getString());
        }
        return SIZES[index];
    }

    private static void fail(Throwable error) {
        if (failed) return;
        failed = true;
        view = null;
        owner = null;
        playback = null;
        observed = null;
        source = null;
        LoggerFactory.getLogger(HeldItemHook.class).warn("Using vanilla first-person items", error);
    }
}
