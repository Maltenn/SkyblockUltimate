package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.VanillaEnchant;
import io.github.maltenn.skyblockultimate.core.item.TooltipRegistry;
import io.github.maltenn.skyblockultimate.core.item.TooltipRegistry.OwnedEdit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** The stack owns immutable components. Recheck their identities before reusing a decision. */
final class VanillaEnchantLines {
    private record Decision(SkyblockItem item, ItemEnchantments normal, ItemEnchantments stored,
                            Language language, long revision, List<OwnedEdit> edits, List<Component> hide) { }

    private final WeakHashMap<ItemStack, Decision> cache = new WeakHashMap<>();

    void filter(TooltipRegistry registry, ItemStack stack, SkyblockItem item, List<OwnedEdit> edits,
                List<Component> lines) {
        long revision = registry.enchantRevision();
        if (revision == 0 || item.lore().isEmpty()) return;
        var display = stack.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT);
        if (!display.shows(DataComponents.LORE)) return;
        var normal = display.shows(DataComponents.ENCHANTMENTS)
                ? stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY) : ItemEnchantments.EMPTY;
        var stored = display.shows(DataComponents.STORED_ENCHANTMENTS)
                ? stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY) : ItemEnchantments.EMPTY;
        if (normal.isEmpty() && stored.isEmpty()) return;
        var lore = stack.get(DataComponents.LORE);
        if (lore == null || lore.styledLines().size() != item.lore().size()) return;

        var decision = cache.get(stack);
        if (decision == null || decision.item != item || decision.normal != normal || decision.stored != stored
                || decision.language != Language.getInstance() || decision.revision != revision
                || !decision.edits.equals(edits)) {
            var vanilla = new LinkedHashMap<VanillaEnchant, Component>();
            collect(normal, vanilla);
            collect(stored, vanilla);
            var hidden = registry.hiddenEnchantments(LoreSplice.visible(item.lore(), edits),
                    List.copyOf(vanilla.keySet()));
            var remove = vanilla.entrySet().stream().filter(e -> hidden.contains(e.getKey()))
                    .map(java.util.Map.Entry::getValue).toList();
            decision = new Decision(item, normal, stored, Language.getInstance(), revision, edits, remove);
            cache.put(stack, decision);
        }
        LoreSplice.removeVanilla(lines, lore.styledLines(), decision.hide);
    }

    private static void collect(ItemEnchantments source, LinkedHashMap<VanillaEnchant, Component> vanilla) {
        for (var entry : source.entrySet()) {
            var holder = entry.getKey();
            int level = entry.getIntValue();
            var key = new VanillaEnchant(holder.value().description().getString(), level, holder.value().getMaxLevel() == 1);
            vanilla.put(key, Enchantment.getFullname(holder, level));
        }
    }
}
