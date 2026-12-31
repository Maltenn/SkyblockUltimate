package io.github.maltenn.skyblockultimate.platform.item;

import com.mojang.serialization.JsonOps;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.core.item.SeenSkins;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/**
 * Turns an {@link ItemStack} into a {@link SkyblockItem}. The custom data is converted to plain
 * values (through JSON) and read by the domain's {@link ItemReader}. Results are cached per stack
 * instance and checked against the stack's current custom data, name, lore and count, so a slot drawn
 * every frame is read once. Client thread only.
 */
public final class ItemBridge {
    private static final int CACHE_SIZE = 512;

    private final SeenSkins skins = new SeenSkins();

    private record Cached(CustomData data, Object name, ItemLore lore, int count, Optional<SkyblockItem> item) {
    }

    /** Keyed by stack instance: ItemStack does not override equals. */
    private final Map<ItemStack, Cached> cache = new LinkedHashMap<>(CACHE_SIZE, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<ItemStack, Cached> eldest) {
            return size() > CACHE_SIZE;
        }
    };

    private record CachedPlain(Object name, Object itemName, ItemLore lore, Plain plain) {
    }

    private final Map<ItemStack, CachedPlain> plains = new LinkedHashMap<>(CACHE_SIZE, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<ItemStack, CachedPlain> eldest) {
            return size() > CACHE_SIZE;
        }
    };

    /** {@link #plain(ItemStack)}, read once for a stack that is drawn every frame. */
    public Plain plainOf(ItemStack stack) {
        Object name = stack.get(DataComponents.CUSTOM_NAME);
        Object itemName = stack.get(DataComponents.ITEM_NAME);
        ItemLore lore = stack.get(DataComponents.LORE);
        CachedPlain cached = plains.get(stack);
        if (cached == null || cached.name != name || cached.itemName != itemName || cached.lore != lore) {
            cached = new CachedPlain(name, itemName, lore, plain(stack));
            plains.put(stack, cached);
        }
        return cached.plain;
    }

    /** The SkyBlock item, or empty for vanilla items, menu panes and anything without an id. */
    public Optional<SkyblockItem> read(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || data.isEmpty()) {
            return Optional.empty();
        }
        Object name = stack.get(DataComponents.CUSTOM_NAME);
        ItemLore lore = stack.get(DataComponents.LORE);
        Cached cached = cache.get(stack);
        if (cached != null && cached.data == data && cached.name == name && cached.lore == lore
                && cached.count == stack.getCount()) {
            return cached.item;
        }
        Optional<SkyblockItem> item = parse(stack, data);
        cache.put(stack, new Cached(data, name, lore, stack.getCount(), item));
        item.filter(read -> read.pet().isPresent()).ifPresent(pet -> learnSkin(pet, stack));
        return item;
    }

    /** Head textures of the pets read so far, for their icons. */
    public SeenSkins skins() {
        return skins;
    }

    private void learnSkin(SkyblockItem pet, ItemStack stack) {
        try {
            var profile = stack.get(DataComponents.PROFILE);
            if (profile != null) {
                profile.partialProfile().properties().get("textures").stream().findFirst()
                        .ifPresent(texture -> skins.put(pet.iconId(), texture.value()));
            }
        } catch (RuntimeException | LinkageError e) {
            // The icon falls back to the plain pet head.
        }
    }

    /** A menu icon's name and lore without colour codes, for icon overlays. */
    public record Plain(String name, List<String> lore) {
    }

    public static Plain plain(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        List<String> lines = lore == null ? List.of()
                : lore.lines().stream().map(line -> GameTexts.plain(line)).toList();
        return new Plain(GameTexts.plain(stack.getHoverName()), lines);
    }

    private static Optional<SkyblockItem> parse(ItemStack stack, CustomData data) {
        try {
            String json = NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, data.copyTag()).toString();
            Map<String, Object> values = ItemReader.parseJson(json);
            var color = stack.get(DataComponents.DYED_COLOR);
            // Only the stack knows it, and an unusual color can be most of what a piece is worth.
            if (color != null) {
                values = new HashMap<>(values);
                values.put(ItemReader.DYED_COLOR, color.rgb());
            }
            ItemLore lore = stack.get(DataComponents.LORE);
            List<String> lines = lore == null ? List.of()
                    : lore.lines().stream().map(line -> GameTexts.plain(line)).toList();
            return ItemReader.read(values, GameTexts.plain(stack.getHoverName()), lines, stack.getCount());
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
