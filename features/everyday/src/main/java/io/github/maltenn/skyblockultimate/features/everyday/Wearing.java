package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;

record Wearing(int legion, int bobbin) {
    static Wearing of(SkyblockItem... pieces) {
        int legion = 0;
        int bobbin = 0;
        for (var piece : pieces) {
            if (piece == null) continue;
            legion += piece.enchantments().getOrDefault(DistanceEnchant.LEGION.enchantId(), 0);
            bobbin += piece.enchantments().getOrDefault(DistanceEnchant.BOBBIN.enchantId(), 0);
        }
        return new Wearing(legion, bobbin);
    }

    int levels(DistanceEnchant kind) {
        return kind == DistanceEnchant.LEGION ? legion : bobbin;
    }

    boolean wears(DistanceEnchant kind) {
        return levels(kind) > 0;
    }
}
