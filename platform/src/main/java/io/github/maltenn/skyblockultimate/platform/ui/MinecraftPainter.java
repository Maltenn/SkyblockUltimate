package io.github.maltenn.skyblockultimate.platform.ui;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.core.item.ItemAppearance;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalogService;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.RoundedRect;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;
import org.joml.Matrix3x2fStack;

/**
 * Draws the toolkit's draw lists with the game's GUI renderer (26.4 {@link GuiGraphicsExtractor}).
 *
 * <p>Every shape is drawn as a unit square under the pose transform, so fractional positions and
 * hairlines (1 / scale wide) survive instead of being rounded to whole GUI pixels. Rounded corners
 * are cut into rows by {@link RoundedRect}, with partly covered edge pixels drawn at lower alpha;
 * an SDF render pipeline is the later upgrade (docs/ui-toolkit.md). Item icons take SkyBlock ids
 * through the {@link ItemCatalogService} and vanilla ids through the item registry. One painter is
 * reused frame after frame; {@link #begin} points it at the frame's graphics.
 */
public final class MinecraftPainter implements Painter {
    private static final int OUTLINE_COLOR = 0xFF000000;
    private static final int PLACEHOLDER = 0x80808080;

    private final Map<String, ItemStack> items = new HashMap<>();
    /** Reused for every rounded shape, so drawing one allocates nothing. */
    private final RoundedRect.Sink sink = this::fillCovered;
    private ItemCatalogService catalog;
    private int catalogRevision = -1;
    private int sinkColor;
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

    /** Where SkyBlock item ids are looked up; without it only vanilla ids draw. */
    public void setItemCatalog(ItemCatalogService value) {
        catalog = value;
        items.clear();
    }

    @Override
    public void fillRect(float x, float y, float width, float height, float radius, int argb) {
        if (width <= 0 || height <= 0 || (argb >>> 24) == 0) {
            return;
        }
        if (radius >= RoundedRect.MIN_RADIUS) {
            sinkColor = argb;
            RoundedRect.fill(x, y, width, height, radius, sink);
            return;
        }
        fillSquare(x, y, width, height, argb);
    }

    private void fillCovered(float x, float y, float width, float height, float coverage) {
        int argb = sinkColor;
        if (coverage < 1) {
            int alpha = Math.round((argb >>> 24) * coverage);
            if (alpha == 0) {
                return;
            }
            argb = (argb & 0x00FFFFFF) | alpha << 24;
        }
        fillSquare(x, y, width, height, argb);
    }

    private void fillSquare(float x, float y, float width, float height, int argb) {
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(width, height);
        graphics.fill(0, 0, 1, 1, argb);
        pose.popMatrix();
    }

    @Override
    public void strokeRect(float x, float y, float width, float height, float lineWidth, float radius, int argb) {
        if (width <= 0 || height <= 0 || lineWidth <= 0 || (argb >>> 24) == 0) {
            return;
        }
        sinkColor = argb;
        RoundedRect.stroke(x, y, width, height, lineWidth, radius, sink);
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
        if (catalog != null && catalog.revision() != catalogRevision) {
            // A new item list arrived: stacks built from the old one (or placeholders) are stale.
            catalogRevision = catalog.revision();
            items.clear();
        }
        ItemStack stack = items.get(itemId);
        if (stack == null && Minecraft.getInstance().level != null) {
            // Item stacks can only be made once the game has bound item components, which happens
            // when a world is joined; before that (title screen) the placeholder is drawn.
            stack = lookup(itemId);
            items.put(itemId, stack);
        }
        if (stack == null || stack.isEmpty()) {
            fillSquare(x, y, size, size, PLACEHOLDER);
            return;
        }
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(size / 16f);
        graphics.item(stack, 0, 0);
        pose.popMatrix();
    }

    /** A SkyBlock id ({@code ASPECT_OF_THE_END}) from the item list, else a vanilla id ({@code diamond}). */
    private ItemStack lookup(String itemId) {
        Optional<ItemAppearance> appearance = catalog == null ? Optional.empty() : catalog.catalog().appearance(itemId);
        if (appearance.isPresent()) {
            ItemStack stack = build(appearance.get());
            if (!stack.isEmpty()) {
                return stack;
            }
        }
        return vanilla(itemId);
    }

    private static ItemStack vanilla(String itemId) {
        Item item = item(itemId);
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    private static Item item(String id) {
        Identifier identifier = Identifier.tryParse(id.toLowerCase(Locale.ROOT));
        if (identifier == null) {
            return null;
        }
        try {
            return BuiltInRegistries.ITEM.getOptional(identifier).filter(item -> item != Items.AIR).orElse(null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The vanilla item with the SkyBlock item's head skin, leather dye and glint. */
    static ItemStack build(ItemAppearance appearance) {
        Item item = item(appearance.item());
        if (item == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(item);
        try {
            appearance.skin().ifPresent(skin -> stack.set(DataComponents.PROFILE, profile(skin)));
            appearance.dyeColor().ifPresent(rgb -> stack.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb)));
            if (appearance.glint()) {
                stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            }
        } catch (RuntimeException | LinkageError e) {
            // The plain item is still a fair icon if the game changed how components are made.
        }
        return stack;
    }

    /**
     * A resolved profile carrying only the skin texture, so drawing it never looks anything up.
     * The id is derived from the texture so that equal skins share the game's skin cache entry.
     */
    private static ResolvableProfile profile(String texture) {
        UUID id = UUID.nameUUIDFromBytes(texture.getBytes(StandardCharsets.UTF_8));
        PropertyMap properties = new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", texture)));
        return ResolvableProfile.createResolved(new GameProfile(id, "sbu_item", properties));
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
