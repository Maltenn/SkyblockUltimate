package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.item.ItemLooks;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Look;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Trim;
import io.github.maltenn.skyblockultimate.core.item.ItemAppearance;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.trim.ArmorTrim;

/** One immutable set of pictures per actual inventory stack, shared by slots and the avatar. */
final class ArmorPictures implements ItemLooks.Armor {
    private final ItemBridge bridge;
    private final Supplier<ItemCatalog> catalog;
    private final LinkedHashMap<ItemStack, Pictures> cache = new LinkedHashMap<>(16, .75f, true);
    private record Pictures(Look look, ItemCatalog catalog, RegistryAccess registries, ItemStack original,
                            ItemStack[] frames) {}

    ArmorPictures(ItemBridge bridge, Supplier<ItemCatalog> catalog) {
        this.bridge = bridge;
        this.catalog = catalog;
    }

    @Override public boolean supports(String uuid, String slot, String kind) {
        var player = Minecraft.getInstance().player;
        if (player == null) return false;
        var stack = player.getItemBySlot(switch (slot) {
            case "helmet" -> EquipmentSlot.HEAD;
            case "chestplate" -> EquipmentSlot.CHEST;
            case "leggings" -> EquipmentSlot.LEGS;
            case "boots" -> EquipmentSlot.FEET;
            default -> EquipmentSlot.MAINHAND;
        });
        var facts = bridge.read(stack).orElse(null);
        if (facts == null || !uuid.equals(facts.uuid().orElse(null))) return false;
        return switch (kind) {
            case "head" -> stack.is(ItemTags.HEAD_ARMOR) || stack.is(Items.PLAYER_HEAD)
                    && (slot.equals("helmet") || facts.type().endsWith("HELMET"));
            case "dye" -> leather(stack);
            case "trim" -> stack.is(ItemTags.TRIMMABLE_ARMOR);
            default -> false;
        };
    }

    private static boolean leather(ItemStack stack) {
        var equipment = stack.get(DataComponents.EQUIPPABLE);
        return equipment != null && equipment.assetId().orElse(null) == EquipmentAssets.LEATHER
                && stack.is(ItemTags.TRIMMABLE_ARMOR);
    }

    private static ArmorTrim resolve(RegistryAccess access, Trim trim) {
        var material = Identifier.tryParse(trim.material());
        var pattern = Identifier.tryParse(trim.pattern());
        if (material == null || pattern == null) return null;
        var m = access.lookupOrThrow(Registries.TRIM_MATERIAL).get(material).orElse(null);
        var p = access.lookupOrThrow(Registries.TRIM_PATTERN).get(pattern).orElse(null);
        return m == null || p == null ? null : new ArmorTrim(m, p);
    }

    @Override public boolean trim(Trim trim) {
        var level = Minecraft.getInstance().level;
        return level != null && resolve(level.registryAccess(), trim) != null;
    }

    @Override public boolean head(String id) {
        return catalog.get().appearance(id).flatMap(ItemAppearance::skin).flatMap(ItemCatalog::textureHash).isPresent();
    }

    @Override public List<String> choices(String field, String prefix) {
        if (field.equals("head")) {
            return catalog.get().names().keySet().stream()
                    .filter(id -> id.regionMatches(true, 0, prefix, 0, prefix.length()))
                    .filter(this::head).limit(40).toList();
        }
        var level = Minecraft.getInstance().level;
        if (level == null) return List.of();
        var access = level.registryAccess();
        var ids = field.equals("material") ? access.lookupOrThrow(Registries.TRIM_MATERIAL).keySet()
                : access.lookupOrThrow(Registries.TRIM_PATTERN).keySet();
        return ids.stream().map(id -> id.getNamespace().equals("minecraft") && !prefix.contains(":")
                        ? id.getPath() : id.toString())
                .filter(id -> id.startsWith(prefix)).sorted().limit(40).toList();
    }

    ItemStack draw(ItemStack real, Look look, long time) {
        var access = Minecraft.getInstance().level.registryAccess();
        var current = catalog.get();
        var set = cache.get(real);
        if (set == null || set.look != look || set.catalog != current || set.registries != access
                || !ItemStack.matches(real, set.original)) {
            set = new Pictures(look, current, access, real.copy(), prepare(real, look, access));
            cache.put(real, set);
            if (cache.size() > 64) cache.pollFirstEntry();
        }
        if (set.frames.length == 1) return set.frames[0];
        int period = look.dye().millis();
        return set.frames[Math.floorMod(time, period) * set.frames.length / period];
    }

    private ItemStack[] prepare(ItemStack real, Look look, RegistryAccess access) {
        ItemStack copy = real.copy();
        if (!look.head().isEmpty() && head(look.head()) && (real.is(ItemTags.HEAD_ARMOR) || real.is(Items.PLAYER_HEAD))) {
            var skull = MinecraftPainter.build(catalog.get().appearance(look.head()).orElseThrow());
            if (skull.has(DataComponents.PROFILE)) copy = skull;
        }
        copy.setCount(real.getCount());
        if (look.glint() != ItemLooks.Glint.NORMAL) {
            copy.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, look.glint() == ItemLooks.Glint.ON);
        }
        if (look.trim() != null && copy.is(ItemTags.TRIMMABLE_ARMOR)) {
            var trim = resolve(access, look.trim());
            if (trim != null) copy.set(DataComponents.TRIM, trim);
        }
        var dye = look.dye();
        if (dye == null || !leather(copy)) return new ItemStack[]{copy};
        // Bounded palette, prepared only on change. Never mutate a previously submitted picture.
        var frames = new ItemStack[dye.millis() == 0 ? 1 : 120];
        for (int i = 0; i < frames.length; i++) {
            frames[i] = copy.copy();
            int color = dye.color((long) i * dye.millis() / frames.length, false);
            frames[i].set(DataComponents.DYED_COLOR, new DyedItemColor(color));
        }
        return frames;
    }
}
