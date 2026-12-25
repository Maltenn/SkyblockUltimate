package io.github.maltenn.skyblockultimate.core.keys;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** Asks once before a key, wheel or button of ours leaves something behind. The same command again goes through. */
public final class WarpHold {
    /** Long enough to open the wheel a second time. */
    public static final long CONFIRM_MILLIS = 5000;
    /**
     * Commands that take the player away. Sources: SkyHanni TransferCooldown.kt, SkyOcean WeatherAlertSystem.kt,
     * Skyblocker JoinInstanceAutocomplete.java.
     */
    private static final Set<String> LEAVING = Set.of("warp", "travel", "warpforge", "savethejerrys", "hub", "is", "island",
            "visit", "lobby", "l", "play", "joindungeon", "joinkuudra", "joininstance");
    /** Without a place these only open the Fast Travel menu (its icon's own lore, recording 2026-12-17). */
    private static final Set<String> MENU = Set.of("warp", "travel");

    private String asked = "";
    private long askedAt;

    /**
     * Whether to stop this command now.
     *
     * @param command without its slash
     * @param held what would be left behind
     */
    public boolean stop(String command, Optional<String> held, long nowMillis) {
        if (held.isEmpty() || !leaves(command)) return false;
        String text = command.strip().toLowerCase(Locale.ROOT);
        boolean again = text.equals(asked) && nowMillis >= askedAt && nowMillis - askedAt <= CONFIRM_MILLIS;
        asked = again ? "" : text;
        askedAt = nowMillis;
        return !again;
    }

    static boolean leaves(String command) {
        String text = command.strip().toLowerCase(Locale.ROOT);
        return !MENU.contains(text) && LEAVING.contains(text.split("\\s+", 2)[0]);
    }
}
