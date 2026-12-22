package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.NightVision;

/** Intensity shared by the lightmap and fog while Night Vision is present. */
public final class NightVisionRule {
    private NightVisionRule() {}

    public static float scale(NightVision rule, float vanilla, boolean infinite, float ticksLeft) {
        if (!rule.active()) return vanilla;
        float strength = rule.strength() / 100f;
        if (infinite || ticksLeft >= 200) return strength;
        if (rule.fade().equals("vanilla")) {
            return vanilla > 0 ? strength * Math.min(1f, vanilla) : 0;
        }
        if (!(ticksLeft > 0)) return 0;
        int duration = rule.fadeSeconds() * 20;
        if (rule.fade().equals("hold") || ticksLeft >= duration) return strength;
        return strength * (ticksLeft / duration);
    }
}
