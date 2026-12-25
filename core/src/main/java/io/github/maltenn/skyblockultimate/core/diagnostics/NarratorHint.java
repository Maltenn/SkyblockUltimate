package io.github.maltenn.skyblockultimate.core.diagnostics;

import java.util.Optional;

/** Minecraft's narrator can be on without anyone hearing it: it then speaks every line at volume 0. */
public final class NarratorHint {
    private NarratorHint() {}

    /**
     * @param on the narrator is switched on and works on this computer
     * @param hotkey the key that turns it off is enabled
     * @param mac that key is Cmd + B instead of Ctrl + B
     */
    public static Optional<String> of(boolean on, float voice, float master, boolean hotkey, boolean mac) {
        if (!on || voice > 0 && master > 0) return Optional.empty();
        return Optional.of("Minecraft's narrator is on, but " + (master > 0 ? "Narrator/Voice" : "Master Volume")
                + " is at 0, so you never hear it. Not using it? Turn it off "
                + (hotkey ? "with " + (mac ? "Cmd" : "Ctrl") + " + B or " : "") + "in Accessibility Settings.");
    }
}
