package io.github.maltenn.skyblockultimate.core;

import io.github.maltenn.skyblockultimate.api.setting.Settings;

/** {@code /sbu pause}: the same session switch as in the settings screen, without opening it. */
public final class PauseCommand {
    private PauseCommand() {}

    /** @param text empty to switch, minutes to pause that long, or {@code off} */
    public static String run(Settings settings, String text) {
        boolean paused = settings.get(PauseGate.SWITCH);
        if (text.isEmpty() ? paused : text.equalsIgnoreCase("off")) {
            settings.set(PauseGate.SWITCH, false);
            return paused ? "Resumed" : "Not paused";
        }
        if (!text.isEmpty()) {
            if (!text.matches("[0-9]{1,3}") || Integer.parseInt(text) > 240) {
                return "Use /sbu pause, /sbu pause <0-240 minutes> or /sbu pause off";
            }
            settings.set(PauseGate.MINUTES, Long.parseLong(text));
        }
        settings.set(PauseGate.SWITCH, true);
        if (!settings.get(PauseGate.SWITCH)) return "Pause is not available";
        long minutes = settings.get(PauseGate.MINUTES);
        return minutes == 0 ? "Paused. /sbu pause resumes" : "Paused for " + minutes + " min";
    }
}
