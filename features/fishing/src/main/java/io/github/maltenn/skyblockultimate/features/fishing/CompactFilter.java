package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;

/** Arrival-time view; trackers read the recorded facts, never this. */
final class CompactFilter implements ChatFilter.Filter {
    private final CatchLines lines;
    private final Settings settings;
    private final InstantSource clock;
    private final Alerts alerts;
    private Instant pendingAt;
    private String pendingText;
    private boolean recorded;

    CompactFilter(CatchLines lines, Settings settings, InstantSource clock, Alerts alerts) {
        this.lines = lines;
        this.settings = settings;
        this.clock = clock;
        this.alerts = alerts;
    }

    @Override
    public Decision decide(String line) {
        if (!settings.get(CompactCatch.ENABLED)) {
            clear();
            return Decision.KEEP;
        }
        expire();
        if (settings.get(CompactCatch.DOUBLE_HOOK) && lines.doubleHook(line)) {
            if (pendingAt != null) restore();
            pendingAt = clock.instant();
            pendingText = line;
            return Decision.HIDE;
        }
        var hit = lines.creature(line);
        if (hit.isEmpty()) {
            if (pendingAt != null && lines.cancels(line)) restore();
            return Decision.KEEP;
        }
        var species = hit.get().species();
        String hidden = pendingText;
        clear();
        String hover = settings.get(CompactCatch.HOVER) ? CatchLines.hover(line, hidden) : "";
        if (!settings.get(CompactCatch.SHORTEN) || (species.rare() && settings.get(CompactCatch.KEEP_RARE))) {
            if (hidden == null) return Decision.KEEP;
            return Decision.styled(List.of(CatchLines.TWO, new ChatFilter.Span(line, 0xFFFFFF, false)), hover);
        }
        return Decision.styled(CatchLines.spans(species, hidden != null || hit.get().inline()), hover);
    }

    void recorded(String line) {
        recorded = line.equals(pendingText);
    }

    void recordedCatch() {
        if (recorded) clear();
    }

    void expire() {
        if (pendingAt == null) return;
        Instant now = clock.instant();
        if (now.isBefore(pendingAt) || now.isAfter(pendingAt.plusSeconds(1))) restore();
    }

    // SkyHanni loses unmatched announcements. Restore ours once, locally, even on a loot cancel.
    private void restore() {
        String text = pendingText;
        clear();
        if (settings.get(CompactCatch.ENABLED) && settings.get(CompactCatch.DOUBLE_HOOK)) alerts.chat(text);
    }

    void clear() {
        pendingAt = null;
        pendingText = null;
        recorded = false;
    }
}
