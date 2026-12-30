package io.github.maltenn.skyblockultimate.platform.ui;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.ui.WornPiece;
import io.github.maltenn.skyblockultimate.core.item.ItemAppearance;
import io.github.maltenn.skyblockultimate.core.item.Pictures;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalogService;
import io.github.maltenn.skyblockultimate.core.item.SeenSkins;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.PixelArt;
import io.github.maltenn.skyblockultimate.core.ui.RoundedRect;
import io.github.maltenn.skyblockultimate.core.ui.TextEdge;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.anim.AmbientClock;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Draws the toolkit's draw lists with the game's GUI renderer (26.4 {@link GuiGraphicsExtractor}).
 *
 * <p>Every shape is drawn as a unit square under the pose transform, so fractional positions and
 * hairlines (1 / scale wide) survive instead of being rounded to whole GUI pixels. Rounded corners
 * are cut into rows by {@link RoundedRect}, with partly covered edge pixels drawn at lower alpha;
 * an SDF render pipeline is the later upgrade (docs/ui-toolkit.md). Item icons take SkyBlock ids
 * through the {@link ItemCatalogService} and vanilla ids through the item registry. One painter is
 * reused frame after frame; {@link #begin} points it at the frame's graphics.
 *
 * <p>Round 2 (design-language.md sections 3.2, 4.5 and 11): text is drawn in the UI font at the exact
 * screen size through {@link UiFonts} (the game font when chosen or unavailable); gradients are
 * the game's vertical gradient fill, turned a quarter for horizontal ones and split at their middle
 * stop, cut into rows for rounded corners like plain fills; grain is the {@code grain} tile sprite
 * at one texel per screen pixel; shadows are the {@code shadow} nine-slice sprite; the key light
 * is the {@code light} sprite stretched over its ellipse. If a sprite
 * fails to draw, that primitive switches itself off and the flat look stays.
 */
public final class MinecraftPainter implements Painter {
    private static final int OUTLINE_COLOR = 0xFF000000;
    private static final int PLACEHOLDER = 0x80808080;
    private static final String PET = "PET:";
    private static final String FACE = "player:";

    private static final Identifier GRAIN = Identifier.fromNamespaceAndPath("skyblockultimate", "grain");
    private static final Identifier SHADOW = Identifier.fromNamespaceAndPath("skyblockultimate", "shadow");
    private static final Identifier LIGHT = Identifier.fromNamespaceAndPath("skyblockultimate", "light");
    /** The light sprite's size in texels (tools/ui/textures.py). */
    private static final int LIGHT_SIZE = 64;
    /** The shadow sprite's nine-slice border, in texels (tools/ui/textures.py). */
    private static final float SHADOW_BORDER = 23;
    /** UI font text over the world: a 1 device-pixel shadow in black 60 % (section 3.3). */
    private static final int SMOOTH_SHADOW_ALPHA = 153;

    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private final WornFigure figure = new WornFigure();
    private boolean figureBroken;
    private final Map<String, ItemStack> items = new HashMap<>();
    private final Map<String, ItemColors.Look> colors = new HashMap<>();
    private final Map<String, Mine> slots = new HashMap<>();
    private final Map<String, PlayerInfo> faces = new HashMap<>();
    private ClientPacketListener facesFrom;
    /** Reused for every rounded shape, so drawing one allocates nothing. */
    private final RoundedRect.Sink sink = this::fillCovered;
    private final RoundedRect.Sink gradientSink = this::fillGradientPiece;
    /** The current gradient for {@link #gradientSink}: three stops along y (vertical) or x. */
    private boolean gradientHorizontal;
    private float gradientFrom;
    private float gradientLength;
    private int gradientFirst;
    private int gradientMid;
    private float gradientStop;
    private int gradientLast;
    /** Product of the scales pushed with {@link #pushTransform}, for text and grain at device size. */
    private final float[] scales = new float[64];
    private AmbientClock ambient;
    /** The player's edge for text over the world, or null to draw each text as it asks. */
    private TextEdge edge;
    private boolean grainBroken;
    private boolean shadowBroken;
    private boolean lightBroken;
    private ItemCatalogService catalog;
    private int catalogRevision = -1;
    private Object packs;
    private SeenSkins skins = new SeenSkins();
    private int skinsRevision;
    private int sinkColor;
    private GuiGraphicsExtractor graphics;
    private Font font;
    private int transformDepth;
    private int clipDepth;

    /** Points the painter at this frame's graphics. */
    public MinecraftPainter begin(GuiGraphicsExtractor value) {
        graphics = value;
        edge = null;
        font = Minecraft.getInstance().font;
        transformDepth = 0;
        clipDepth = 0;
        scales[0] = 1;
        Object loaded = PackPictures.packs();
        if (loaded != packs) {
            packs = loaded;
            forget();
            figure.clear();
        }
        return this;
    }

    private void forget() {
        items.clear();
        colors.clear();
    }

    /** The clock the ambient colour loops read ({@link #ambientDrift()}); without one they stay still. */
    public void setAmbient(AmbientClock value) {
        ambient = value;
    }

    /**
     * Gives every light text the player's {@link TextEdge} until {@link #end}; null draws each text as
     * it asks.
     */
    public MinecraftPainter withEdge(TextEdge value) {
        edge = value;
        return this;
    }

    @Override
    public float ambientDrift() {
        return ambient == null ? 0 : ambient.drift();
    }

    /** Device pixels per unit of the current transform. */
    private float deviceScale() {
        return UiFonts.guiScale() * scales[Math.min(transformDepth, scales.length - 1)];
    }

    /** Undoes any transform or clip a broken draw list left open, so the game's own GUI is unaffected. */
    public void end() {
        QuadBatch.flush();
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
        forget();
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

    /** The unit square under the current pose, {@code first} at its top and {@code last} at its bottom. */
    private void quad(int first, int last) {
        if (QuadBatch.on()) {
            QuadBatch.add(graphics, first, last);
        } else if (first == last) {
            graphics.fill(0, 0, 1, 1, first);
        } else {
            graphics.fillGradient(0, 0, 1, 1, first, last);
        }
    }

    private void fillSquare(float x, float y, float width, float height, int argb) {
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(width, height);
        quad(argb, argb);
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
    public void text(String text, float x, float y, TextStyle style, int argb, TextShadow shadow) {
        if (text.isEmpty() || (argb >>> 24) == 0) {
            return;
        }
        // Light text only: an edge under dark text (on an accent button) only muddies it.
        boolean light = (argb >> 16 & 0xFF) + (argb >> 8 & 0xFF) + (argb & 0xFF) > 3 * 110;
        TextEdge over = edge == null || !light ? null : edge.over(shadow);
        if (shadow == TextShadow.QUIET) {
            shadow = TextShadow.SHADOW;
        }
        if (UiFonts.smooth(style)) {
            smoothText(text, x, y, style, argb, shadow, over);
            return;
        }
        if (over == null && shadow == TextShadow.NONE && UiFonts.pixelShadow() && light) {
            shadow = TextShadow.SHADOW;
        }
        boolean outline = over == null ? shadow == TextShadow.OUTLINE : over.outline();
        boolean dropped = over == null ? shadow == TextShadow.SHADOW : over.shadow();
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        float scale = style.scale();
        if (scale != 1) {
            pose.scale(scale);
        }
        if (UiFonts.gameBold(style)) {
            Component component = UiFonts.gameText(text, true);
            if (outline) {
                outline(component, argb, 1);
            }
            graphics.text(font, component, 0, 0, argb, dropped);
        } else {
            Component component = UiFonts.gameText(text, false);
            if (outline) {
                outline(component, argb, 1);
            }
            graphics.text(font, component, 0, 0, argb, dropped);
        }
        pose.popMatrix();
    }

    /**
     * The UI font at the exact device size: the font rasterised for this many device pixels per GUI
     * pixel, the origin snapped to a whole device pixel, never scaled (section 3.2). Its shadow is
     * one device pixel, not the game's one GUI pixel, which reads as a double image at scale 3.
     */
    private void smoothText(String text, float x, float y, TextStyle style, int argb, TextShadow shadow,
            TextEdge over) {
        float device = deviceScale();
        // Under a card's own scale (or a HUD scale) the device size of the text is not a whole
        // multiple of a generated font: pick the generated size and raster whose pixels land
        // closest to one device pixel each, and scale by the small rest, so scaled cards stay
        // sharp instead of stretching glyph pixels unevenly (round 3: "text looks pixelated").
        // Measuring uses the generated size nearest the style's, so drawing aims at that size too.
        float size = UiFonts.drawnSize(style);
        // Small print is the smallest font drawn smaller: the one it was measured in, so width and line hold.
        int[] pick = size < UiFonts.SIZES[0] ? new int[] {UiFonts.SIZES[0],
                Math.clamp(Math.round(size * device / UiFonts.SIZES[0]), 1, UiFonts.MAX_OVERSAMPLE)}
                : UiFonts.closestRaster(size, device);
        float rest = size / pick[0];
        int oversample = pick[1];
        Component component = UiFonts.component(text, UiFonts.font(style.withSize(pick[0]), oversample));
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        // Every generated size stands 7 px down in its own pixels: a borrowed one is moved onto the line that was measured.
        float line = size < UiFonts.SIZES[0] ? 0 : 7 - 7 * rest;
        pose.translate(x, y + line);
        // Snap the origin to the device pixel grid (the pose has no rotation here).
        float gui = UiFonts.guiScale();
        float ax = pose.m20() * gui;
        float ay = pose.m21() * gui;
        float sx = pose.m00() * gui;
        float sy = pose.m11() * gui;
        if (sx > 0 && sy > 0) {
            pose.translate((Math.round(ax) - ax) / sx, (Math.round(ay) - ay) / sy);
        }
        if (Math.abs(rest - 1) > 1e-3f) {
            pose.scale(rest);
            device *= rest;
        }
        float px = 1 / device;
        if (over != null) {
            edge(component, argb, over, px);
        } else if (shadow == TextShadow.NONE) {
            // Option A's soft edge on our surfaces (round 5): depth without blur.
            UiFonts.edge(graphics, px, argb >>> 24, color -> graphics.text(font, component, 0, 0, color, false));
        } else if (shadow == TextShadow.SHADOW) {
            int a = Math.round((argb >>> 24) * SMOOTH_SHADOW_ALPHA / 255f);
            // The game draws text with a very low alpha as opaque, so a faded shadow is left out.
            if (a >= 8) {
                pose.pushMatrix();
                pose.translate(px, px);
                graphics.text(font, component, 0, 0, a << 24, false);
                pose.popMatrix();
            }
        } else if (shadow == TextShadow.OUTLINE) {
            outline(component, argb, px);
        }
        graphics.text(font, component, 0, 0, argb, false);
        pose.popMatrix();
    }

    /** A drop shadow half a GUI pixel away and a ring one device pixel wide, as the player chose. */
    private void edge(Component text, int argb, TextEdge over, float px) {
        Matrix3x2fStack pose = graphics.pose();
        int alpha = argb >>> 24;
        if (over.shadow() && alpha >= 16) {
            float drop = Math.max(px, 0.5f) + (over.outline() ? px : 0);
            pose.pushMatrix();
            pose.translate(drop, drop);
            graphics.text(font, text, 0, 0, Math.round(alpha * 0.6f) << 24, false);
            pose.popMatrix();
        }
        if (over.outline()) {
            TextCopies.begin();
            try {
                for (float[] step : RING) {
                    pose.pushMatrix();
                    pose.translate(step[0] * px, step[1] * px);
                    graphics.text(font, text, 0, 0, alpha << 24 | OUTLINE_COLOR & 0x00FFFFFF, false);
                    pose.popMatrix();
                }
            } finally {
                TextCopies.end();
            }
        }
    }

    private static final float[][] RING = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1}};

    private void outline(Component text, int argb, float offset) {
        int color = (argb & 0xFF000000) | (OUTLINE_COLOR & 0x00FFFFFF);
        Matrix3x2fStack pose = graphics.pose();
        TextCopies.begin();
        try {
            for (int i = 0; i < 4; i++) {
                float[] step = RING[i];
                pose.pushMatrix();
                pose.translate(step[0] * offset, step[1] * offset);
                graphics.text(font, text, 0, 0, color, false);
                pose.popMatrix();
            }
        } finally {
            TextCopies.end();
        }
    }

    /** Where the pictures of pets come from ({@code SkyblockItem.iconId}); without it they draw as a plain head. */
    public void setSeenSkins(SeenSkins value) {
        skins = value;
        skinsRevision = value.revision();
        forget();
    }

    private void refreshCatalog() {
        if (catalog != null && catalog.revision() != catalogRevision) {
            // A new item list arrived: stacks built from the old one (or placeholders) are stale.
            catalogRevision = catalog.revision();
            forget();
            figure.clear();
        }
    }

    /** The face of a player by name. Whoever is in the tab list has a skin; their last one stays when they leave it. */
    private void face(String name, float x, float y, float size) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != facesFrom) {
            facesFrom = connection;
            faces.clear();
        }
        PlayerInfo info = faces.get(name);
        if (info == null && connection != null) {
            info = connection.getPlayerInfo(name);
            if (info != null) faces.put(name, info);
        }
        if (info == null) return;
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(size / 8f);
        PlayerFaceExtractor.extractRenderState(graphics, info.getSkin(), 0, 0, 8);
        pose.popMatrix();
    }

    @Override
    public void item(String itemId, float x, float y, float size, float opacity) {
        if (opacity <= 0) {
            return;
        }
        float before = ClearItems.opacity(opacity);
        try {
            item(itemId, x, y, size);
        } finally {
            ClearItems.opacity(before);
        }
    }

    /** A slot of the player's inventory, see {@link Element.ItemIcon#SLOT}. */
    private record Mine(int slot, String otherwise) {
        static Mine of(String id) {
            int bar = id.indexOf('|');
            String number = id.substring(Element.ItemIcon.SLOT.length(), bar < 0 ? id.length() : bar);
            return new Mine(Integer.parseInt(number), bar < 0 ? "" : id.substring(bar + 1));
        }
    }

    private void mine(String itemId, float x, float y, float size) {
        if (slots.size() > 500) {
            slots.clear();
        }
        Mine mine = slots.computeIfAbsent(itemId, Mine::of);
        var player = Minecraft.getInstance().player;
        ItemStack stack = player == null ? ItemStack.EMPTY : player.getInventory().getItem(mine.slot);
        if (stack.isEmpty()) {
            if (!mine.otherwise.isEmpty()) {
                item(mine.otherwise, x, y, size);
            }
            return;
        }
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(size / 16f);
        graphics.item(stack, 0, 0);
        // Without a count: the card writes its own, large enough to read.
        graphics.itemDecorations(Minecraft.getInstance().font, stack, 0, 0, "");
        pose.popMatrix();
    }

    @Override
    public void item(String itemId, float x, float y, float size) {
        if (itemId.startsWith(Element.ItemIcon.SLOT)) {
            mine(itemId, x, y, size);
            return;
        }
        if (Ui.COIN.equals(itemId) || Ui.SOWDUST.equals(itemId)) {
            art(itemId, x, y, size);
            return;
        }
        if (itemId.startsWith(FACE)) {
            face(itemId.substring(FACE.length()), x, y, size);
            return;
        }
        if (skins.revision() != skinsRevision) {
            skinsRevision = skins.revision();
            items.keySet().removeIf(id -> id.contains(PET));
        }
        refreshCatalog();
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

    /**
     * Our coin or Sowdust's flower in the middle of an item's square: each of its pixels is a whole number of device
     * pixels, so it keeps its edges at every size.
     */
    private void art(String itemId, float x, float y, float size) {
        float pixel = PixelArt.coinPixel(size, deviceScale());
        float inset = (size - PixelArt.COIN * pixel) / 2;
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x + inset, y + inset);
        pose.scale(pixel);
        PixelArt.symbol(this, itemId, 0, 0);
        pose.popMatrix();
    }

    @Override
    public int[] colors(String itemId) {
        return look(itemId).colors();
    }

    @Override
    public int[][] fragments(String itemId) {
        return look(itemId).pieces();
    }

    private ItemColors.Look look(String itemId) {
        ItemColors.Look found = colors.get(itemId);
        if (found == null && Minecraft.getInstance().level != null) {
            ItemStack stack = known(itemId);
            found = stack.isEmpty() ? ItemColors.Look.NONE : ItemColors.of(stack);
            if (found != null) {
                colors.put(itemId, found);
            }
        }
        return found == null ? ItemColors.Look.NONE : found;
    }

    @Override
    public void worn(List<WornPiece> pieces, float x, float y, float width, float height) {
        if (!figureBroken) {
            try {
                if (figure.draw(graphics, pieces, x, y, width, height, this::known)) {
                    return;
                }
            } catch (RuntimeException | LinkageError e) {
                figureBroken = true;
                LOG.warn("Skyblock Ultimate cannot draw armor on the player's model; the icons stay", e);
            }
        }
        Painter.super.worn(pieces, x, y, width, height);
    }

    /** SkyBlock id to name, for looking an icon up. */
    java.util.Map<String, String> itemNames() {
        return catalog == null ? java.util.Map.of() : catalog.catalog().names();
    }

    private ItemStack known(String itemId) {
        refreshCatalog();
        return items.computeIfAbsent(itemId, this::lookup);
    }

    /** How often a worn set was prepared and drawn, for the client game test. */
    public long[] figureCounts() {
        return new long[] {figure.builds(), figure.draws()};
    }

    /** An item of the open menu as it is worn, for {@link #worn}. */
    public static WornPiece.Look look(ItemStack stack) {
        ItemStack copy = stack.copyWithCount(1);
        copy.remove(DataComponents.LORE);
        return new WornFigure.StackLook(copy);
    }

    /** The picture's stack, to copy; never empty while a world is open and the id is known. */
    public ItemStack stack(String itemId) {
        return lookup(itemId);
    }

    /** A SkyBlock id ({@code ASPECT_OF_THE_END}) from the item list, else a vanilla id ({@code diamond}). */
    private ItemStack lookup(String itemId) {
        if (itemId.startsWith(Element.ItemIcon.GLINT)) {
            ItemStack stack = lookup(itemId.substring(Element.ItemIcon.GLINT.length()));
            if (!stack.isEmpty()) {
                stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            }
            return stack;
        }
        int other = itemId.indexOf('|');
        if (other >= 0) {
            ItemStack known = lookup(itemId.substring(0, other));
            return known.isEmpty() ? lookup(itemId.substring(other + 1)) : known;
        }
        if (itemId.startsWith(PET)) {
            Optional<String> skin = skins.skin(itemId);
            return skin.isPresent()
                    ? PackPictures.tag(build(new ItemAppearance("minecraft:player_head", skin, OptionalInt.empty(), false)),
                            itemId)
                    : picture(itemId).orElseGet(() -> lookup("PET"));
        }
        Optional<ItemAppearance> appearance = catalog == null ? Optional.empty() : catalog.catalog().appearance(itemId);
        if (appearance.isPresent()) {
            ItemStack stack = build(appearance.get());
            if (!stack.isEmpty()) {
                return PackPictures.tag(stack, itemId);
            }
        }
        ItemStack stack = vanilla(itemId);
        if (!stack.isEmpty()) {
            return stack;
        }
        return picture(itemId).orElseGet(() -> catalog == null ? ItemStack.EMPTY
                : catalog.catalog().picture(itemId).map(MinecraftPainter::build).orElse(ItemStack.EMPTY));
    }

    /** From our own table, which needs neither the item list nor a look at the real thing first. */
    private static Optional<ItemStack> picture(String itemId) {
        return Pictures.of(itemId).map(look -> PackPictures.tag(build(look), itemId)).filter(stack -> !stack.isEmpty());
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

    /** The vanilla item with the SkyBlock item's head skin, leather dye, glint and, if loaded, pack model. */
    public static ItemStack build(ItemAppearance appearance) {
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
            PackPictures.model(stack, appearance.model());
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
    public void fillGradient(float x, float y, float width, float height, float radius, int top, int mid,
            float midStop, int bottom) {
        if (width <= 0 || height <= 0 || ((top | mid | bottom) >>> 24) == 0) {
            return;
        }
        gradient(false, y, height, top, mid, midStop, bottom);
        RoundedRect.fill(x, y, width, height, radius, gradientSink);
    }

    @Override
    public void fillHorizontalGradient(float x, float y, float width, float height, float radius, int left, int mid,
            float midStop, int right) {
        if (width <= 0 || height <= 0 || ((left | mid | right) >>> 24) == 0) {
            return;
        }
        gradient(true, x, width, left, mid, midStop, right);
        RoundedRect.fill(x, y, width, height, radius, gradientSink);
    }

    @Override
    public void strokeGradient(float x, float y, float width, float height, float lineWidth, float radius, int top,
            int bottom, float stop) {
        if (width <= 0 || height <= 0 || lineWidth <= 0 || ((top | bottom) >>> 24) == 0) {
            return;
        }
        gradient(false, y, height, top, bottom, stop, bottom);
        RoundedRect.stroke(x, y, width, height, lineWidth, radius, gradientSink);
    }

    private void gradient(boolean horizontal, float from, float length, int first, int mid, float stop, int last) {
        gradientHorizontal = horizontal;
        gradientFrom = from;
        gradientLength = length;
        gradientFirst = first;
        gradientMid = mid;
        gradientStop = Math.max(0, Math.min(1, stop));
        gradientLast = last;
    }

    private int gradientAt(float position) {
        float t = (position - gradientFrom) / gradientLength;
        return Colors.threeStop(gradientFirst, gradientMid, gradientStop, gradientLast, Math.max(0, Math.min(1, t)));
    }

    /** One piece of a rounded shape: the gradient over it, split at the middle stop. */
    private void fillGradientPiece(float x, float y, float width, float height, float coverage) {
        float start = gradientHorizontal ? x : y;
        float length = gradientHorizontal ? width : height;
        float split = gradientFrom + gradientStop * gradientLength;
        if (split > start + 0.01f && split < start + length - 0.01f) {
            gradientSpan(x, y, width, height, start, split - start, coverage);
            gradientSpan(x, y, width, height, split, start + length - split, coverage);
        } else {
            gradientSpan(x, y, width, height, start, length, coverage);
        }
    }

    private void gradientSpan(float x, float y, float width, float height, float from, float length, float coverage) {
        int a = gradientAt(from);
        int b = gradientAt(from + length);
        if (coverage < 1) {
            a = Colors.scaleAlpha(a, coverage);
            b = Colors.scaleAlpha(b, coverage);
        }
        if (((a | b) >>> 24) == 0) {
            return;
        }
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        if (gradientHorizontal) {
            // A quarter turn: the game's gradient runs top to bottom, so run it from right to left.
            pose.translate(from + length, y);
            pose.rotate((float) (Math.PI / 2));
            pose.scale(height, length);
            quad(b, a);
        } else {
            pose.translate(x, from);
            pose.scale(width, length);
            quad(a, b);
        }
        pose.popMatrix();
    }

    @Override
    public void grain(float x, float y, float width, float height, float radius, float peakAlpha) {
        int alpha = Math.round(Math.max(0, Math.min(1, peakAlpha)) * 255);
        if (grainBroken || alpha == 0 || width <= 0 || height <= 0) {
            return;
        }
        float r = RoundedRect.clampRadius(width, height, radius);
        int tint = alpha << 24 | 0xFFFFFF;
        try {
            // The middle band at full width, then the top and bottom strips inset by the radius,
            // so the grain stays inside the rounded corners.
            grainRect(x, y + r, width, height - 2 * r, tint);
            if (r > 0) {
                grainRect(x + r, y, width - 2 * r, r, tint);
                grainRect(x + r, y + height - r, width - 2 * r, r, tint);
            }
        } catch (RuntimeException e) {
            grainBroken = true;
        }
    }

    /** The grain tile at one texel per screen pixel: drawn under a pose of one device pixel per unit. */
    private void grainRect(float x, float y, float width, float height, int tint) {
        float device = deviceScale();
        int w = Math.round(width * device);
        int h = Math.round(height * device);
        if (w <= 0 || h <= 0) {
            return;
        }
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(1 / device);
        graphics.blitSprite(GuiPipeline.TEXTURED, GRAIN, 0, 0, w, h, tint);
        pose.popMatrix();
    }

    /**
     * Fine diagonal lines (rising to the right) {@code spacing} apart and {@code lineWidth} wide,
     * clipped to the rectangle: a woven texture for fills such as the stat bars.
     */
    public void hatch(float x, float y, float width, float height, float spacing, float lineWidth, int argb) {
        if (width <= 0 || height <= 0 || spacing <= 0 || lineWidth <= 0 || (argb >>> 24) == 0) {
            return;
        }
        pushClip(x, y, width, height);
        Matrix3x2fStack pose = graphics.pose();
        float length = height * 1.5f;
        try {
            for (float s = -height; s < width; s += spacing) {
                pose.pushMatrix();
                pose.translate(x + s, y + height);
                pose.rotate((float) (-Math.PI / 4));
                pose.scale(length, lineWidth);
                quad(argb, argb);
                pose.popMatrix();
            }
        } finally {
            popClip();
        }
    }

    @Override
    public void shadow(float x, float y, float width, float height, float radius, float spread, float offsetY,
            int argb) {
        if (shadowBroken) {
            Painter.super.shadow(x, y, width, height, radius, spread, offsetY, argb);
            return;
        }
        if ((argb >>> 24) == 0 || spread <= 0 || width <= 0 || height <= 0) {
            return;
        }
        // The sprite's falloff spans its border; scale it so the border covers the spread outside the
        // edge and as much inside it (hidden under the box).
        float k = 2 * spread / SHADOW_BORDER;
        int w = Math.round((width + 2 * spread) / k);
        int h = Math.round((height + 2 * spread) / k);
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(x - spread, y - spread + offsetY);
            pose.scale(k);
            graphics.blitSprite(GuiPipeline.TEXTURED, SHADOW, 0, 0, w, h, argb);
        } catch (RuntimeException e) {
            shadowBroken = true;
        } finally {
            pose.popMatrix();
        }
    }

    @Override
    public void radialLight(float centerX, float centerY, float radiusX, float radiusY, int argb) {
        if (lightBroken || (argb >>> 24) == 0 || radiusX <= 0 || radiusY <= 0) {
            return;
        }
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        try {
            // The sprite stretched over the light's bounding box: its inscribed circle is the ellipse.
            pose.translate(centerX - radiusX, centerY - radiusY);
            pose.scale(2 * radiusX / LIGHT_SIZE, 2 * radiusY / LIGHT_SIZE);
            graphics.blitSprite(GuiPipeline.TEXTURED, LIGHT, 0, 0, LIGHT_SIZE, LIGHT_SIZE, argb);
        } catch (RuntimeException e) {
            lightBroken = true;
        } finally {
            pose.popMatrix();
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
    public void layer() {
        graphics.nextStratum();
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
        if (transformDepth < scales.length) {
            scales[transformDepth] = scales[transformDepth - 1] * scale;
        }
    }

    @Override
    public void popTransform() {
        if (transformDepth > 0) {
            graphics.pose().popMatrix();
            transformDepth--;
        }
    }
}
