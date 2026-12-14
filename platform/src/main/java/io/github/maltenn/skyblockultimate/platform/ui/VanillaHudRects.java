package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import java.util.EnumMap;
import java.util.Map;

/**
 * Where the vanilla HUD elements are, in GUI pixels. For now these are the fixed positions of the
 * game's own layout for the elements that do not move; elements whose size depends on content
 * (boss bars, sidebar, chat, action bar) are left out until they are measured from the game.
 * The map is rebuilt only when the screen size changes, so per-frame callers get the same instance
 * and {@code HudRuntime} sees no change.
 */
public final class VanillaHudRects {
    private int width = -1;
    private int height = -1;
    private Map<VanillaElement, Rect> rects = Map.of();

    public Map<VanillaElement, Rect> at(int guiWidth, int guiHeight) {
        if (guiWidth != width || guiHeight != height) {
            width = guiWidth;
            height = guiHeight;
            rects = compute(guiWidth, guiHeight);
        }
        return rects;
    }

    static Map<VanillaElement, Rect> compute(int w, int h) {
        Map<VanillaElement, Rect> out = new EnumMap<>(VanillaElement.class);
        float left = w / 2f - 91;
        out.put(VanillaElement.HOTBAR, new Rect(left, h - 22, 182, 22));
        out.put(VanillaElement.EXPERIENCE_BAR, new Rect(left, h - 29, 182, 5));
        out.put(VanillaElement.HEALTH_AND_FOOD, new Rect(left, h - 39, 182, 10));
        return Map.copyOf(out);
    }
}
