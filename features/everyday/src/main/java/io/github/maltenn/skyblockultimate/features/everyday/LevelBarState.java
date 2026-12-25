package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockXpGained;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.regex.Pattern;

final class LevelBarState {
    private static final Pattern LABEL = Pattern.compile("([0-9]{1,4}):([0-9]{1,2})");
    private XpLevel xp = new XpLevel();
    private String source = "none";
    // A gain confirms the fraction but carries no absolute level.
    private boolean provisionalLevel;

    void restore(String label) {
        var match = LABEL.matcher(label);
        if (!match.matches()) return;
        clear();
        xp.seed(Long.parseLong(match.group(1)), Long.parseLong(match.group(2)), 100);
        source = "saved";
        provisionalLevel = true;
    }

    /** A tab list with the bare level, read before the profile was known: the saved fraction still completes it. */
    void complete(String label) {
        var match = LABEL.matcher(label);
        if (fresh() && progress().isEmpty() && match.matches()
                && level().orElse(-1) == Long.parseLong(match.group(1))) {
            xp.seed(level().getAsLong(), Long.parseLong(match.group(2)), 100);
        }
    }

    String label() {
        if (level().isEmpty() || progress().isEmpty()) return "";
        return level().getAsLong() + ":" + progress().getAsLong();
    }

    void onLevel(long level) {
        if (level < 0 || level > 9999) return;
        // A different live level invalidates the saved fraction in either direction.
        if (provisionalLevel && level().orElse(level) != level) clear();
        provisionalLevel = false;
        if (level <= level().orElse(-1) && fresh()) return;
        xp.onLevel(level);
        source = "tab";
    }

    void onTab(long level, long progress) {
        seed(level, progress, "tab");
    }

    void onMenu(long level, long progress) {
        seed(level, progress, "menu");
    }

    private void seed(long level, long progress, String reader) {
        if (level < 0 || level > 9999 || progress < 0 || progress >= 100) return;
        if (provisionalLevel) clear();
        if (level < level().orElse(-1)) return;
        xp.seed(level, progress, 100);
        source = reader;
    }

    void onGain(SkyblockXpGained gain) {
        long current = gain.progress().orElse(-1);
        if (current < 0 || current >= 100 || gain.needed().orElse(-1) != 100) return;
        xp.onGain(gain.gained(), gain.progress(), gain.needed());
        source = "action_bar";
    }

    void clear() {
        xp = new XpLevel();
        source = "none";
        provisionalLevel = false;
    }

    OptionalLong level() { return xp.level(); }
    OptionalLong progress() { return xp.progress(); }
    OptionalLong toNext() { return xp.toNext(); }
    Optional<String> nextUnlock() { return xp.nextUnlock(); }
    String source() { return source; }
    boolean fresh() { return !source.equals("none") && !source.equals("saved"); }
}
