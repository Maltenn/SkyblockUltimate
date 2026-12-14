package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix3x2fStack;

/**
 * Draws the toolkit's draw lists with the game's GUI renderer (26.4 {@link GuiGraphicsExtractor}).
 *
 * <p>Every shape is drawn as a unit square under the pose transform, so fractional positions and
 * hairlines (1 / scale wide) survive instead of being rounded to whole GUI pixels. Corners are
 * square for now: rounded corners need an SDF render pipeline (docs/ui-toolkit.md). One painter is
 * reused frame after frame; {@link #begin} points it at the frame's graphics.
 */
public final class MinecraftPainter implements Painter {
    private static final int OUTLINE_COLOR = 0xFF000000;
    private static final int PLACEHOLDER = 0x80808080;

    private final Map<String, ItemStack> items = new HashMap<>();
    private GuiGraphicsExtractor graphics;
    private Font font;
    private int transformDepth;
    private int clipDepth;

    /** Points the painter at this frame's graphics. */
    public MinecraftPainter begin(GuiGraphicsExtractor value) {
        graphics = value;
        font = Minecraft.getInstance().font;
        transformDepth = 0;
        clipDepth = 0;
        return this;
    }

    /** Undoes any transform or clip a broken draw list left open, so the game's own GUI is unaffected. */
    public void end() {
        while (clipDepth > 0) {
            popClip();
        }
        while (transformDepth > 0) {
            popTransform();
        }
        graphics = null;
    }

    @Override
    public void fillRect(float x, float y, float width, float height, float radius, int argb) {
        if (width <= 0 || height <= 0 || (argb >>> 24) == 0) {
            return;
        }
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(width, height);
        graphics.fill(0, 0, 1, 1, argb);
        pose.popMatrix();
    }

    @Override
    public void strokeRect(float x, float y, float width, float height, float lineWidth, float radius, int argb) {
        if (width <= 0 || height <= 0 || lineWidth <= 0) {
            return;
        }
        float line = Math.min(lineWidth, Math.min(width, height) / 2);
        fillRect(x, y, width, line, 0, argb);
        fillRect(x, y + height - line, width, line, 0, argb);
        fillRect(x, y + line, line, height - 2 * line, 0, argb);
        fillRect(x + width - line, y + line, line, height - 2 * line, 0, argb);
    }

    @Override
    public void text(String text, float x, float y, float scale, int argb, boolean bold, TextShadow shadow) {
        if (text.isEmpty() || (argb >>> 24) == 0) {
            return;
        }
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        if (scale != 1) {
            pose.scale(scale);
        }
        if (bold) {
            Component component = Component.literal(text).withStyle(ChatFormatting.BOLD);
            if (shadow == TextShadow.OUTLINE) {
                outline(component, argb);
            }
            graphics.text(font, component, 0, 0, argb, shadow == TextShadow.SHADOW);
        } else {
            if (shadow == TextShadow.OUTLINE) {
                outline(Component.literal(text), argb);
            }
            graphics.text(font, text, 0, 0, argb, shadow == TextShadow.SHADOW);
        }
        pose.popMatrix();
    }

    private void outline(Component text, int argb) {
        int color = (argb & 0xFF000000) | (OUTLINE_COLOR & 0x00FFFFFF);
        graphics.text(font, text, -1, 0, color, false);
        graphics.text(font, text, 1, 0, color, false);
        graphics.text(font, text, 0, -1, color, false);
        graphics.text(font, text, 0, 1, color, false);
    }

    @Override
    public void item(String itemId, float x, float y, float size) {
        ItemStack stack = items.get(itemId);
        if (stack == null && Minecraft.getInstance().level != null) {
            // Item stacks can only be made once the game has bound item components, which happens
            // when a world is joined; before that (title screen) the placeholder is drawn.
            stack = lookup(itemId);
            items.put(itemId, stack);
        }
        if (stack == null || stack.isEmpty()) {
            fillRect(x, y, size, size, 0, PLACEHOLDER);
            return;
        }
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(size / 16f);
        graphics.item(stack, 0, 0);
        pose.popMatrix();
    }

    /** Vanilla ids ("diamond", "minecraft:diamond") draw their item; SkyBlock ids are a later data job. */
    private static ItemStack lookup(String itemId) {
        Identifier id = Identifier.tryParse(itemId.toLowerCase(Locale.ROOT));
        if (id == null) {
            return ItemStack.EMPTY;
        }
        try {
            return BuiltInRegistries.ITEM.getOptional(id)
                    .filter(item -> item != Items.AIR)
                    .map(ItemStack::new)
                    .orElse(ItemStack.EMPTY);
        } catch (RuntimeException e) {
            return ItemStack.EMPTY;
        }
    }

    @Override
    public void pushClip(float x, float y, float width, float height) {
        // The game's scissor applies the pose itself and intersects with the clip around it.
        graphics.enableScissor((int) Math.floor(x), (int) Math.floor(y),
                (int) Math.ceil(x + width), (int) Math.ceil(y + height));
        clipDepth++;
    }

    @Override
    public void popClip() {
        if (clipDepth > 0) {
            graphics.disableScissor();
            clipDepth--;
        }
    }

    @Override
    public void pushTransform(float translateX, float translateY, float scale) {
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(translateX, translateY);
        if (scale != 1) {
            pose.scale(scale);
        }
        transformDepth++;
    }

    @Override
    public void popTransform() {
        if (transformDepth > 0) {
            graphics.pose().popMatrix();
            transformDepth--;
        }
    }
}
