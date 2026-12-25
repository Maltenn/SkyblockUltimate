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
                return "Minutes go from 1 to 240, for example /sbu pause 15";
            }
            long minutes = Long.parseLong(text);
            // The countdown starts over when the number changes, so the same number again needs a change too.
            if (paused && settings.get(PauseGate.MINUTES) == minutes) settings.set(PauseGate.MINUTES, 0L);
            settings.set(PauseGate.MINUTES, minutes);
        }
        settings.set(PauseGate.SWITCH, true);
        if (!settings.get(PauseGate.SWITCH)) return "Pause does not work right now. See /sbu notices";
        long minutes = settings.get(PauseGate.MINUTES);
        return minutes == 0 ? "Paused. /sbu pause resumes" : "Paused for " + minutes + " min";
    }
}
