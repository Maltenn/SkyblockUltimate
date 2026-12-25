package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.core.item.PackItemId;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Gives the item pictures we make ourselves the look the player's resource packs give the real item:
 * Hypixel's own pack through the item model component, Catharsis packs (FurfSky Reborn, Hypixel Plus)
 * through the entrypoint Catharsis offers other mods. Without a pack the vanilla look stays.
 */
public final class PackPictures {
    private static final Identifier NONE = Identifier.fromNamespaceAndPath("skyblockultimate", "no_such_model");
    private static BiConsumer<ItemStack, Identifier> catharsis;

    private PackPictures() {
    }

    /** Called by Catharsis as it starts ({@code catharsis:imc/item_id} in fabric.mod.json); never without it. */
    public static void itemIds(BiConsumer<ItemStack, Identifier> consumer) {
        catharsis = consumer;
    }

    /** Lets a Catharsis pack texture this picture as the item with our icon or price key. */
    public static ItemStack tag(ItemStack stack, String key) {
        if (catharsis != null && !stack.isEmpty()) {
            try {
                PackItemId.of(key).map(path -> Identifier.fromNamespaceAndPath("skyblock", path))
                        .ifPresent(id -> catharsis.accept(stack, id));
            } catch (RuntimeException | LinkageError changed) {
                catharsis = null;
            }
        }
        return stack;
    }

    /** Hypixel's model, but only while its pack is loaded: a model nobody has draws as a purple block. */
    static void model(ItemStack stack, Optional<String> model) {
        Identifier id = model.map(Identifier::tryParse).orElse(null);
        if (id != null && loaded(id)) {
            stack.set(DataComponents.ITEM_MODEL, id);
        }
    }

    private static boolean loaded(Identifier id) {
        var models = Minecraft.getInstance().getModelManager();
        return models.getItemModel(id) != models.getItemModel(NONE);
    }

    /**
     * A new object after every resource reload (the missing model is baked again), so pictures made for
     * the packs of before can be told apart. Hypixel's pack arrives while joining, after the first icons.
     */
    public static Object packs() {
        try {
            return Objects.requireNonNull(Minecraft.getInstance().getModelManager().getItemModel(NONE));
        } catch (RuntimeException beforeTheFirstLoad) {
            return NONE;
        }
    }
}
