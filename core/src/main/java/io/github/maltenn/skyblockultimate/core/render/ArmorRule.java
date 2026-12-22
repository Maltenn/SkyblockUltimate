package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Armor;

/** Slot decisions computed once per tick, shared by the armor, head and cape layers. */
public final class ArmorRule {
    public static final int HEAD = 1;
    public static final int CHEST = 2;
    public static final int LEGS = 4;
    public static final int FEET = 8;
    public static final int HEADS = 16;

    private ArmorRule() {}

    public static int mask(Armor rule, boolean self, boolean realPlayer, boolean invisible, boolean preview) {
        if (!rule.active() || (!self && !realPlayer) || invisible) return 0;
        if (self && preview && rule.keepPreviews()) return 0;
        if (!(self ? rule.self() : rule.others())) return 0;
        return (rule.head() ? HEAD : 0) | (rule.chest() ? CHEST : 0) | (rule.legs() ? LEGS : 0)
                | (rule.feet() ? FEET : 0) | (rule.heads() ? HEADS : 0);
    }

    public static boolean hides(int mask, int bit) {
        return (mask & bit) != 0;
    }
}
