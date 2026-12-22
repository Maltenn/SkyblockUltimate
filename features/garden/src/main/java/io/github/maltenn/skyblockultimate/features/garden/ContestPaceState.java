package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.features.garden.ContestRead.Bracket;
import java.time.Instant;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.ContestPacePatterns.*;

final class ContestPaceState {
    record Live(String crop, long seconds, long count, Bracket word, double top, long pace, boolean paused) {
        long projected() {
            return ContestPace.project(count, paused ? 0 : pace, seconds);
        }
    }
    record Crossing(Bracket bracket, long threshold, boolean estimated) {}
    private record Sample(long second, long count) {}

    private Instant start;
    private long end;
    private String sidebarCrop = "";
    private long expires;
    private long count = -1;
    private Bracket word;
    private final Map<String, Double> ranks = new HashMap<>();
    private final Deque<Sample> samples = new ArrayDeque<>();
    private long rise;
    private long rate;
    private final Map<String, Long> previous = new HashMap<>();
    private final Set<Bracket> reached = EnumSet.noneOf(Bracket.class);

    boolean active(Instant now) {
        var window = SkyblockEvent.JACOBS_CONTEST.current(now);
        if (!window.isActive(now)) return false;
        if (!window.start().equals(start)) {
            start = window.start();
            end = window.end().getEpochSecond();
            sidebarCrop = "";
            count = -1;
            word = null;
            ranks.clear();
            resetRate();
            previous.clear();
            reached.clear();
        }
        return true;
    }

    void tab(List<String> lines) {
        ranks.clear();
        for (String line : lines) {
            var match = TOP.compiled().matcher(line);
            if (!match.matches()) continue;
            String crop = ContestPace.crop(match.group("crop"));
            if (!crop.isEmpty()) ranks.put(crop, Double.parseDouble(match.group("top")));
        }
    }

    void sidebar(Sidebar sidebar, Instant now) {
        String crop = "";
        count = -1;
        word = null;
        expires = end;
        for (var section : sidebar.sections()) {
            if (section.isEmpty() || !"Jacob's Contest".equals(section.getFirst())
                    || !TITLE.compiled().matcher(section.getFirst()).matches()) continue;
            for (int i = 1; i < Math.min(4, section.size()); i++) {
                var m = CROP.compiled().matcher(section.get(i));
                if (m.matches()) {
                    crop = ContestPace.crop(m.group("crop"));
                    if (crop.isEmpty()) {
                        count = -1;
                        word = null;
                        break;
                    }
                    expires = now.getEpochSecond() + GardenTab.seconds(m.group("time")).orElseThrow();
                } else {
                    try {
                        if (m.usePattern(COLLECTED.compiled()).matches()) count = ContestRead.amount(m);
                        else if (m.usePattern(BRACKET.compiled()).matches()) {
                            if (count < 0) count = ContestRead.amount(m);
                            word = Bracket.valueOf(m.group("bracket"));
                        }
                    } catch (NumberFormatException overflow) {
                        // An unreadable count cannot establish a crossing.
                    }
                }
            }
            break;
        }
        if (!crop.equals(sidebarCrop)) resetRate();
        sidebarCrop = crop;
        if (count >= 0 && !crop.isEmpty()) sample(now.getEpochSecond());
    }

    private void resetRate() {
        samples.clear();
        rate = 0;
    }

    private void sample(long second) {
        if (!samples.isEmpty() && count < samples.getLast().count) resetRate();
        if (samples.isEmpty() || count > samples.getLast().count) rise = second;
        while (!samples.isEmpty() && samples.getFirst().second < second - 60) samples.removeFirst();
        if (!samples.isEmpty() && samples.getLast().second == second) samples.removeLast();
        samples.addLast(new Sample(second, count));
        Sample first = samples.getFirst();
        long elapsed = second - first.second;
        if (elapsed >= 10 && second - rise < 20 && count > first.count) {
            rate = Math.round((count - first.count) * 60.0 / elapsed);
        }
    }

    Optional<Live> live(Instant now, String farming, String crops, long perHour) {
        if (start == null || now.isBefore(start) || now.getEpochSecond() >= end) return Optional.empty();
        String crop = sidebarCrop;
        boolean farmingContest = !farming.isEmpty() && (crop.isEmpty() || count <= 0) && Arrays.stream(crops.split(","))
                .map(ContestPace::crop).anyMatch(farming::equals);
        if (crop.isEmpty()) {
            if (farmingContest) crop = farming;
            else if (ranks.size() == 1) crop = ranks.keySet().iterator().next();
            else return Optional.empty();
        }
        double top = ranks.getOrDefault(crop, 0.0);
        boolean same = farming.equals(crop);
        if (count <= 0 && top <= 0 && !(same && farmingContest)) return Optional.empty();
        long pace = count < 0 ? (same ? perHour / 60 : 0) : rate;
        long seconds = (sidebarCrop.isEmpty() ? end : expires) - now.getEpochSecond();
        if (seconds <= 0) return Optional.empty();
        return Optional.of(new Live(crop, seconds, Math.max(0, count), word, top, pace,
                count >= 0 && now.getEpochSecond() - rise >= 20));
    }

    // Compare only actual scoreboard readings. A changed estimate cannot itself signal a crossing.
    List<Crossing> crossings(Map<Bracket, ContestMedalBook.Estimate> estimates) {
        if (sidebarCrop.isEmpty() || count < 0) return List.of();
        Long before = previous.put(sidebarCrop, count);
        var result = new ArrayList<Crossing>();
        for (Bracket b : List.of(Bracket.values()).reversed()) {
            var estimate = estimates.get(b);
            long threshold = estimate == null ? 0 : estimate.score();
            boolean confirmed = word != null && word.compareTo(b) <= 0;
            boolean passed = threshold > 0 && count >= threshold;
            if (!(confirmed || passed) || !reached.add(b) || before == null) continue;
            if (word == b || (!confirmed && before < threshold)) {
                result.add(new Crossing(b, threshold, word != b));
            }
        }
        return result;
    }
}
