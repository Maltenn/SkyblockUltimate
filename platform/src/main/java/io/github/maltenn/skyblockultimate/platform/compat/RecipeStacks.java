package io.github.maltenn.skyblockultimate.platform.compat;

import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.core.item.ItemAppearance;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.core.price.PriceService;
import io.github.maltenn.skyblockultimate.features.items.RecipeViewer;
import io.github.maltenn.skyblockultimate.platform.RecipeAccess;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.PackPictures;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** Shared client-side layout, stack prototypes and current-profile quote. */
public final class RecipeStacks {
    private static final Map<String, ItemStack> CACHE = new HashMap<>();
    private static ItemCatalog catalog;
    private static int skins;
    private static Object packs;

    private RecipeStacks() {}

    public static String key(ItemStack stack) {
        if (stack.isEmpty() || !stack.has(DataComponents.CUSTOM_DATA)
                || !Minecraft.getInstance().isSameThread() || !RecipeAccess.visible()) return null;
        return RecipeAccess.bridge().read(stack).map(PriceService::key).orElse(null);
    }

    public static List<Recipe> lookup(RecipeKind kind, ItemStack stack, boolean uses) {
        String key = key(stack);
        if (key == null || !RecipeAccess.recipes().visible(kind)) return List.of();
        var recipes = RecipeAccess.recipes();
        return (uses ? recipes.using(key) : recipes.producing(key)).stream()
                .filter(r -> r.kind() == kind).toList();
    }

    public static boolean has(RecipeKind kind) {
        return !all(kind).isEmpty();
    }

    public static List<Recipe> all(RecipeKind kind) {
        if (!RecipeAccess.visible() || !RecipeAccess.recipes().visible(kind)) return List.of();
        return RecipeAccess.recipes().byKind(kind);
    }

    public static ItemStack stack(RecipeStack part) {
        var seen = RecipeAccess.bridge().skins();
        if (catalog != RecipeAccess.catalog() || skins != seen.revision()
                || packs != PackPictures.packs()) {
            catalog = RecipeAccess.catalog();
            skins = seen.revision();
            packs = PackPictures.packs();
            CACHE.clear();
        }
        return PackPictures.tag(CACHE.computeIfAbsent(part.key(), RecipeStacks::build)
                .copyWithCount(Math.toIntExact(part.count())), part.key());
    }

    private static ItemStack build(String key) {
        ItemStack stack;
        String name = catalog.name(key).orElse(key);
        if (key.startsWith("ENCHANTMENT_") && Character.isDigit(key.charAt(key.length() - 1))) {
            stack = new ItemStack(Items.ENCHANTED_BOOK);
            name = key.substring("ENCHANTMENT_".length()).replace('_', ' ');
        } else if (key.contains(";") && !key.startsWith("POTION_") && !key.startsWith("ATTRIBUTE_SHARD_")) {
            String type = key.substring(0, key.indexOf(';'));
            var skin = RecipeAccess.bridge().skins().skin("PET:" + type);
            stack = MinecraftPainter.build(new ItemAppearance("minecraft:player_head", skin, OptionalInt.empty(), false));
            String tier = key.substring(key.indexOf(';') + 1);
            for (var rarity : Rarity.values()) {
                if (Integer.toString(rarity.ordinal()).equals(tier)) tier = rarity.name();
            }
            name = type.replace('_', ' ') + " (" + tier + ")";
        } else {
            stack = catalog.appearance(key).map(MinecraftPainter::build).orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) stack = new ItemStack(Items.PAPER);
        }
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        // Local display only. Feeding the normalized id through ItemBridge makes nested R/U work too.
        var tag = new CompoundTag();
        tag.putString("id", key);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    public static String path(RecipeKind kind) { return kind.name().toLowerCase(Locale.ROOT); }
    public static Component title(RecipeKind kind) { return Component.translatable("sbu.recipes." + path(kind)); }

    public static ItemStack icon(RecipeKind kind) {
        return new ItemStack(switch (kind) {
            case CRAFTING -> Items.CRAFTING_TABLE;
            case FORGE -> Items.ANVIL;
            case NPC_SHOP -> Items.GOLD_NUGGET;
            case KAT_UPGRADE -> Items.BONE;
        });
    }

    public static int x(RecipeStack part) { return 5 + part.slot() % 3 * 18; }
    public static int y(RecipeStack part) { return 5 + part.slot() / 3 * 18; }

    public static List<Component> details(Recipe r) {
        var text = Component.literal(r.where().orElse(""));
        r.time().ifPresent(time -> text.append(time.toString().substring(2).toLowerCase(Locale.ROOT)));
        if (r.coins() > 0) {
            String coins = RecipeViewer.value(RecipeAccess.prices(), List.of(), r.coins());
            text.append(" ").append(Component.translatable("sbu.recipes.coins", coins));
        }
        r.requirement().ifPresent(req -> text.append(" " + req));
        String line = text.getString();
        var font = Minecraft.getInstance().font;
        if (font.width(line) <= 156) return List.of(text);
        int split = line.lastIndexOf(' ');
        while (split > 0 && font.width(line.substring(0, split)) > 156)
            split = line.lastIndexOf(' ', split - 1);
        if (split <= 0) return List.of(text);
        return List.of(Component.literal(line.substring(0, split)), Component.literal(line.substring(split + 1)));
    }

    public static Component quote(Recipe r) {
        if (!RecipeAccess.cost()) return Component.empty();
        var text = Component.translatable("sbu.recipes.cost", RecipeViewer.value(RecipeAccess.prices(), r.inputs(), r.coins()));
        if (r.kind() == RecipeKind.CRAFTING || r.kind() == RecipeKind.FORGE)
            text.append("   ").append(Component.translatable("sbu.recipes.sells", RecipeViewer.value(RecipeAccess.prices(), r.outputs(), 0)));
        return text;
    }
}
