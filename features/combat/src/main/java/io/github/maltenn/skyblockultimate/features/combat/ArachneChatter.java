package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.time.InstantSource;
import java.util.function.Supplier;
import java.util.regex.Matcher;

/**
 * Hides other players' Arachne lines while the player is elsewhere in the Spider's Den. Her result
 * starts at ARACHNE DOWN! and ends at the first line that is not certainly part of it, so another
 * boss's or a slayer's summary always shows. Without a known area or own name it shows too much.
 */
final class ArachneChatter implements ChatFilter.Filter {
    static final String SANCTUARY = "Arachne's Sanctuary";
    /** Her result arrives at once. After this long the rest of it is not coming. */
    static final long RESULT_MILLIS = 2_000;

    private final Supplier<String> area;
    private final Supplier<String> self;
    private final InstantSource time;
    private boolean result;
    private boolean lastHidden;
    private long since;

    ArachneChatter(Supplier<String> area, Supplier<String> self, InstantSource time) {
        this.area = area;
        this.self = self;
        this.time = time;
    }

    void forget() {
        result = false;
    }

    @Override
    public ChatFilter.Decision decide(String line) {
        if (!result && !line.contains("rachne") && !line.contains("ARACHNE")) return ChatFilter.Decision.KEEP;
        String where = area.get();
        if (where.isBlank() || where.equals(SANCTUARY)) {
            forget();
            return ChatFilter.Decision.KEEP;
        }
        if (result && time.millis() - since > RESULT_MILLIS) forget();
        lastHidden = hides(line);
        return lastHidden ? ChatFilter.Decision.HIDE : ChatFilter.Decision.KEEP;
    }

    private boolean hides(String line) {
        if (match(AreaBosses.DEAD, line) != null) {
            result = true;
            since = time.millis();
            return true;
        }
        if (match(AreaBosses.BOSS, line) != null) return true;
        Matcher placed = match(AreaBosses.CALLING, line);
        if (placed == null) placed = match(AreaBosses.CRYSTAL, line);
        if (placed != null) return !mine(placed);
        if (!result) return false;
        // What frames the player's own line stays with it.
        if (line.isBlank()) return lastHidden;
        if (match(ArachnePatterns.BAR, line) != null) {
            forget();
            return lastHidden;
        }
        Matcher player = match(EndFightPatterns.DAMAGER, line);
        if (player == null) player = match(ArachnePatterns.FINAL_BLOW, line);
        if (player != null) return !mine(player);
        if (match(EndFightPatterns.YOUR_DAMAGE, line) == null) forget();
        return false;
    }

    private boolean mine(Matcher line) {
        String own = self.get();
        String player = line.group("player");
        return own.isBlank() || player.equalsIgnoreCase(own) || player.equalsIgnoreCase("You");
    }

    private static Matcher match(TextPattern pattern, String line) {
        Matcher matcher = pattern.compiled().matcher(line);
        return matcher.matches() ? matcher : null;
    }
}
