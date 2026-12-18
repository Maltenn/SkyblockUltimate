package io.github.maltenn.skyblockultimate.features.fishing;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Set;

final class ReadySession {
    private final EnumMap<Issue, String> warned = new EnumMap<>(Issue.class);
    private final Set<String> tools = new HashSet<>();
    private Duration idle;
    private Instant last;
    private String island;
    private String area;
    private String server;

    ReadySession(Duration idle) {
        this.idle = idle;
    }

    void idle(Duration duration) {
        idle = duration;
    }

    boolean expired(Instant now) {
        return last != null && now.isAfter(last.plus(idle));
    }

    boolean cast(Instant now, String island, String area, String server) {
        boolean fresh = last == null || expired(now) || !island.equals(this.island)
                || !area.equals(this.area) || !server.equals(this.server);
        if (fresh) reset();
        last = now;
        this.island = island;
        this.area = area;
        this.server = server;
        return fresh;
    }

    void reset() {
        last = null;
        warned.clear();
        tools.clear();
    }

    boolean shouldWarn(Issue issue, String detail) {
        String key = issue == Issue.ARMOR || issue == Issue.BAIT_SACK ? detail : "";
        return !key.equals(warned.put(issue, key));
    }

    boolean toolWarned(String itemId) {
        return !tools.add(itemId);
    }
}
