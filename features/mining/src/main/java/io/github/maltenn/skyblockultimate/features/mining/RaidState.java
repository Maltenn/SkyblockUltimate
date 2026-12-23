package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.OptionalLong;

/** One raid. Retain the final readings until the next start for the summary. */
final class RaidState {
    enum Edge { STARTED, GOAL, ENDING, ENDED }

    private static final long GRACE = 10_000;
    // The sidebar clock alone changes about every 8.3 s, so a shorter wait could end a quiet raid.
    private static final long QUIET = 30_000;
    private final EnumSet<Edge> sent = EnumSet.noneOf(Edge.class);
    private final TextMemo<Reading> sidebar = new TextMemo<>(this::parse);
    private final LineMatcher name = new LineMatcher(GoblinPatterns.EVENT_NAME);
    private final LineMatcher hint = new LineMatcher(GoblinPatterns.RAID_HINT);
    private final LineMatcher where = new LineMatcher(GoblinPatterns.EVENT_ZONE);
    private final LineMatcher left = new LineMatcher(GoblinPatterns.RAID_REMAINING);
    private final LineMatcher own = new LineMatcher(GoblinPatterns.RAID_KILLS);

    private record Reading(boolean raid, String zone, Long remaining, Long kills) {}

    private static final Reading NOTHING = new Reading(false, null, null, null);

    private Reading parse(String raw) {
        String line = raw.strip();
        var event = name.match(line);
        boolean raid = event != null && "GOBLIN RAID".equals(event.group("event")) || hint.matches(line);
        var area = where.match(line);
        var count = left.match(line);
        var mine = own.match(line);
        if (!raid && area == null && count == null && mine == null) return NOTHING;
        return new Reading(raid, area == null ? null : area.group("zone"),
                count == null ? null : MiningTab.number(count.group("left")).orElse(-1),
                mine == null ? null : MiningTab.number(mine.group("kills")).orElse(-1));
    }
    private boolean active;
    private boolean fromChat;
    private long start;
    private long lastSignal;
    private long now;
    private long goal = 25;
    private long warning = 30;
    private String zone = "";
    private long remaining = -1;
    private long highest = -1;
    private long kills = -1;
    private OptionalLong deadline = OptionalLong.empty();

    void configure(long goalKills, long endingSeconds) {
        goal = goalKills;
        warning = endingSeconds;
    }

    boolean active() { return active; }
    boolean midRaid() { return !fromChat; }
    String zone() { return zone; }
    long remaining() { return remaining; }
    long highestRemaining() { return highest; }
    long kills() { return kills; }
    double progress() { return highest > 0 ? 1.0 - (double) remaining / highest : 0; }
    double perMinute() { return now > start && kills > 0 ? kills * 60_000.0 / (now - start) : 0; }

    OptionalLong secondsLeft() {
        return deadline.isEmpty() ? OptionalLong.empty()
                : OptionalLong.of(Math.max(0, (deadline.getAsLong() - now + 999) / 1000));
    }

    private void signal(long time, boolean chat) {
        if (!active) {
            // A final scoreboard echo after ENDED must not open a second raid.
            if (!chat && sent.contains(Edge.ENDED) && time - lastSignal < GRACE) return;
            sent.clear();
            active = true;
            start = time;
            fromChat = false;
            remaining = highest = kills = -1;
            zone = "";
            deadline = OptionalLong.empty();
        }
        fromChat |= chat;
        lastSignal = time;
    }

    EnumSet<Edge> event(String name, long time) {
        if ("Goblin Raid".equals(name)) signal(time, false);
        return edges(time);
    }

    EnumSet<Edge> chatStarted(long time) {
        signal(time, true);
        return edges(time);
    }

    EnumSet<Edge> chatEnded(long time) {
        now = time;
        if (!active) return EnumSet.noneOf(Edge.class);
        active = false;
        lastSignal = time;
        sent.add(Edge.ENDED);
        return EnumSet.of(Edge.ENDED);
    }

    EnumSet<Edge> sidebar(List<String> lines, long time) {
        String location = "";
        long left = -1;
        long personal = -1;
        boolean raid = false;
        sidebar.begin(GoblinPatterns.EVENT_NAME.compiled(), GoblinPatterns.RAID_HINT.compiled(),
                GoblinPatterns.EVENT_ZONE.compiled(), GoblinPatterns.RAID_REMAINING.compiled(),
                GoblinPatterns.RAID_KILLS.compiled(), MiningPatterns.NUMBER.compiled());
        for (String raw : lines) {
            var reading = sidebar.get(raw);
            raid |= reading.raid();
            if (reading.zone() != null) location = reading.zone();
            if (reading.remaining() != null) left = reading.remaining();
            if (reading.kills() != null) personal = reading.kills();
        }
        if (raid || active && (personal >= 0 || left >= 0)) signal(time, false);
        if (active) {
            if (!location.isEmpty()) zone = location;
            if (personal >= 0) kills = personal;
            if (left >= 0) {
                remaining = left;
                highest = Math.max(highest, left);
            }
        }
        return edges(time);
    }

    EnumSet<Edge> tab(TabList tab, long time) {
        deadline = OptionalLong.empty();
        // Skyblocker PlayerListManager sees "Mining Event: ..." and "Ends in: ..." as unindented headers;
        // SkyHanni MiningEventsApi reads them as lines of the "Event:" widget. Read both layouts in order.
        List<String> rows = new ArrayList<>();
        for (var widget : tab.widgets()) {
            rows.add(widget.header());
            rows.addAll(widget.lines());
        }
        for (int i = 0; i < rows.size(); i++) {
            String row = rows.get(i).strip();
            if (GoblinPatterns.EVENT_NONE.compiled().matcher(row).matches()) return chatEnded(time);
            var event = GoblinPatterns.EVENT_WIDGET.compiled().matcher(row);
            if (!event.matches()) continue;
            if (!"Goblin Raid".equals(event.group("event"))) return chatEnded(time);
            signal(time, false);
            for (int j = i + 1; j < Math.min(rows.size(), i + 3) && deadline.isEmpty(); j++) duration(rows.get(j), time);
            break;
        }
        return edges(time);
    }

    private void duration(String line, long time) {
        var end = GoblinPatterns.EVENT_ENDS.compiled().matcher(line.strip());
        if (end.matches()) MiningTab.seconds(end.group("duration"))
                .ifPresent(seconds -> deadline = OptionalLong.of(time + seconds * 1000));
    }

    EnumSet<Edge> tick(long time) {
        if (active && time - lastSignal >= QUIET) return chatEnded(time);
        return edges(time);
    }

    private EnumSet<Edge> edges(long time) {
        now = time;
        var result = EnumSet.noneOf(Edge.class);
        if (!active) return result;
        if (!zone.isEmpty() || time - start >= GRACE) result.add(Edge.STARTED);
        if (goal > 0 && kills >= 0) {
            if (kills >= goal) result.add(Edge.GOAL);
            else if (kills > 0 && warning > 0 && secondsLeft().orElse(Long.MAX_VALUE) <= warning) result.add(Edge.ENDING);
        }
        result.removeAll(sent);
        sent.addAll(result);
        return result;
    }
}
