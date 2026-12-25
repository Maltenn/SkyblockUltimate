package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.features.everyday.ChatFilters.Category;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** What the filter knows from earlier lines: who waits on the Garden, what was said once, what belongs together. */
final class FilterMemory {
    /** Lines of one message arrive together. */
    private static final long TOGETHER = 1000;
    /** A tree that says why it takes no damage says so again after this long without it. */
    private static final long TREE_QUIET = 60_000;
    /** A visitor's last words come after the offer is answered, sometimes after the tab list dropped the name. */
    private static final long GONE = 60_000;
    /** Their words matter. Source: SkyHanni-REPO constants/Garden.json (show_chat_message). */
    private static final Set<String> HEARD = Set.of("Beth", "Maeve", "Spaceman");
    private static final long NEVER = Long.MIN_VALUE;

    private final Set<String> reminded;
    private final Map<String, Long> trees = new HashMap<>();
    private final Map<String, Long> visitors = new HashMap<>();
    private long rewardUntil = NEVER;
    private long frameUntil = NEVER;
    private boolean silent;

    /** @param reminded reminders shown since the game started, kept across warps */
    FilterMemory(Set<String> reminded) {
        this.reminded = reminded;
    }

    /** @param names the waiting visitors, as {@code garden.visitor_names} lists them */
    void waiting(String names, long now) {
        visitors.replaceAll((name, until) -> until == Long.MAX_VALUE ? now + GONE : until);
        visitors.values().removeIf(until -> until < now);
        if (!names.isBlank()) for (String name : names.split(", ")) visitors.put(name.strip(), Long.MAX_VALUE);
    }

    /** A line that is only noise because of what came before it. Asked first, for every line. */
    Optional<Category> match(String line, Settings settings, String island, boolean quiet, long now) {
        silent = false;
        boolean reward = now <= rewardUntil;
        rewardUntil = NEVER;
        if (reward && FilterPatterns.REWARD_NPC.compiled().matcher(line).matches()) return Optional.of(ChatFilters.REMINDERS);
        if (now <= frameUntil) {
            if (FilterPatterns.BLANK_LINES.compiled().matcher(line).matches()) {
                if (!line.isBlank()) frameUntil = NEVER;
                silent = true;
                return Optional.of(ChatFilters.EVENT_LEVEL);
            }
            if (!FilterPatterns.EVENT_LEVEL.compiled().matcher(line).matches()) frameUntil = NEVER;
        }
        if (!ChatFilters.VISITORS.active(settings, island, quiet)) return Optional.empty();
        if (line.startsWith("[NPC] ")) {
            var talk = FilterPatterns.VISITOR_TALK.compiled().matcher(line);
            if (talk.matches() && !HEARD.contains(talk.group("name"))
                    && visitors.getOrDefault(talk.group("name"), NEVER) >= now) return Optional.of(ChatFilters.VISITORS);
        } else if (line.endsWith("Garden!")) {
            var arrived = FilterPatterns.VISITORS.compiled().matcher(line);
            // The tab list names them a moment later.
            if (arrived.matches()) visitors.merge(arrived.group("name").strip(), now + GONE, Math::max);
        }
        return Optional.empty();
    }

    /** Whether the line just matched frames another and is not worth showing anywhere else. */
    boolean silent() {
        return silent;
    }

    /** Whether this line stays in chat because it says something for the first time. */
    boolean news(Category category, String line, long now) {
        if (category == ChatFilters.TREES) {
            Long last = trees.put(line, now);
            return last == null || now - last > TREE_QUIET;
        }
        if (category == ChatFilters.EVENT_LEVEL && !silent && line.contains(" LEVEL UP! ")) frameUntil = now + TOGETHER;
        if (category != ChatFilters.REMINDERS || !FilterPatterns.REMINDERS.compiled().matcher(line).matches()) return false;
        if (reminded.add(line)) return true;
        rewardUntil = now + TOGETHER;
        return false;
    }
}
