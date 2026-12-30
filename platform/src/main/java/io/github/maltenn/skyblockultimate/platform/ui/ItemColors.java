package io.github.maltenn.skyblockultimate.platform.ui;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.maltenn.skyblockultimate.core.ui.Fragments;
import io.github.maltenn.skyblockultimate.core.ui.Palette;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * The colours and pieces of an item's own picture, for what flies when a drop is shown: read from the texture file its model shows, or from the head of a
 * skin while the game loads it, because the game keeps no skin's pixels.
 */
public final class ItemColors {
    private static final int SKINS_KEPT = 256;
    private static final int SKIN_WIDTH = 64;
    /** The head and its hat are the upper quarter of a skin. */
    private static final int HEAD_ROWS = 16;
    /** The front of the head: this many pixels wide and high, as far from the skin's left and upper edge. */
    private static final int FACE = 8;

    /** What a picture gives: its colours, see {@link Palette}, and its pieces, see {@link Fragments}. */
    record Look(int[] colors, int[][] pieces) {
        static final Look NONE = new Look(Palette.NONE, Fragments.NONE);
    }

    private static final Map<String, Look> SKINS = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Look> eldest) {
            return size() > SKINS_KEPT;
        }
    };

    private ItemColors() {
    }

    /** Called for each texture that is loaded, on whichever thread loads it. */
    public static void loaded(Supplier<String> label, NativeImage image) {
        try {
            if (image.getWidth() != SKIN_WIDTH || image.getHeight() != SKIN_WIDTH || image.format() != NativeImage.Format.RGBA) {
                return;
            }
            String name = label.get();
            if (!name.startsWith("minecraft:skins/")) {
                return;
            }
            int[] pixels = image.getPixels();
            int[] face = new int[FACE * FACE];
            for (int row = 0; row < FACE; row++) {
                System.arraycopy(pixels, (FACE + row) * SKIN_WIDTH + FACE, face, row * FACE, FACE);
            }
            Look look = new Look(Palette.of(Arrays.copyOf(pixels, SKIN_WIDTH * HEAD_ROWS)), Fragments.of(face, FACE));
            synchronized (SKINS) {
                SKINS.put(name, look);
            }
        } catch (RuntimeException | LinkageError e) {
            // Without them what flies has the colour of the rarity.
        }
    }

    /** Null while a head's skin is still on its way. */
    static Look of(ItemStack stack) {
        try {
            var profile = stack.get(DataComponents.PROFILE);
            if (profile != null) {
                var skin = Minecraft.getInstance().getSkinManager().get(profile.partialProfile()).getNow(Optional.empty());
                if (skin.isEmpty()) {
                    return null;
                }
                synchronized (SKINS) {
                    return SKINS.get(skin.get().body().texturePath().toString());
                }
            }
            return texture(stack);
        } catch (IOException | RuntimeException | LinkageError e) {
            return Look.NONE;
        }
    }

    private static Look texture(ItemStack stack) throws IOException {
        Minecraft client = Minecraft.getInstance();
        var state = new ItemStackRenderState();
        client.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.GROUND, client.level, null, 0);
        var material = state.isEmpty() ? null : state.pickParticleMaterial(RandomSource.create(0));
        if (material == null) {
            return Look.NONE;
        }
        Identifier sprite = material.sprite().contents().name();
        var file = client.getResourceManager().getResource(sprite.withPath(path -> "textures/" + path + ".png"));
        if (file.isEmpty()) {
            return Look.NONE;
        }
        try (var in = file.get().open(); NativeImage image = NativeImage.read(in)) {
            int[] pixels = image.getPixels();
            var dye = stack.get(DataComponents.DYED_COLOR);
            int[] seen = dye == null ? pixels : Palette.tinted(pixels, dye.rgb());
            return new Look(Palette.of(seen), Fragments.of(seen, image.getWidth()));
        }
    }
}
