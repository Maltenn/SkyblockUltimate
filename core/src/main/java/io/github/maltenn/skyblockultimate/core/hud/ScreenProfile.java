package io.github.maltenn.skyblockultimate.core.hud;

import java.util.List;

/**
 * A screen to preview a layout on: window size and GUI scale, as the editor's resolution preview
 * simulates them. Lets players see clamping and overlaps before they happen on another monitor.
 */
public record ScreenProfile(String name, int windowWidth, int windowHeight, int guiScale) {
    public ScreenProfile {
        if (windowWidth <= 0 || windowHeight <= 0 || guiScale <= 0) {
            throw new IllegalArgumentException("invalid screen profile");
        }
    }

    public float guiWidth() {
        return (float) Math.ceil((double) windowWidth / guiScale);
    }

    public float guiHeight() {
        return (float) Math.ceil((double) windowHeight / guiScale);
    }

    /** Common setups to cycle through in the editor. */
    public static final List<ScreenProfile> PRESETS = List.of(
            new ScreenProfile("1080p, GUI 2", 1920, 1080, 2),
            new ScreenProfile("1080p, GUI 3", 1920, 1080, 3),
            new ScreenProfile("1080p, GUI 4", 1920, 1080, 4),
            new ScreenProfile("1440p, GUI 3", 2560, 1440, 3),
            new ScreenProfile("Ultrawide, GUI 3", 2560, 1080, 3),
            new ScreenProfile("Laptop 768p, GUI 2", 1366, 768, 2),
            new ScreenProfile("4K, GUI 4", 3840, 2160, 4));
}
