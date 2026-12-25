package io.github.maltenn.skyblockultimate.features.world.fairy;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.features.world.fairy.FairySoulData.Pos;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** One tracker label. Partial server counts never identify individual locations. */
final class SoulBook {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private final Map<String, Progress> islands = new TreeMap<>();
    private long tab;
    /** Found souls that belong to no island. Null before the whole guide was read once. */
    private Integer other;
    /** Souls Tia has. Null before the level task was read once. */
    private Integer handed;

    /** Fold in observations made while the server was still supplying the profile ID. */
    void adopt(SoulBook provisional) {
        tab = Math.max(tab, provisional.tab);
        if (provisional.other != null) other = provisional.other;
        if (provisional.handed != null) handed = provisional.handed;
        provisional.islands.forEach((id, other) -> {
            var p = at(id);
            p.known.addAll(other.known);
            if (other.reported != null) {
                p.reported = other.reported;
                p.sinceReport = other.sinceReport;
            }
        });
    }

    private record Report(int found, int total, long seenAt) {}
    private record Saved(List<String> keys, Report reported, int sinceReport) {}
    private record Snapshot(long tab, Map<String, Saved> islands, Integer other, Integer handed) {}

    private static final class Progress {
        final Set<Pos> known = new HashSet<>();
        /** Their keys, written out once: every find saves them all. */
        final Map<Pos, String> keys = new HashMap<>();
        Report reported;
        int sinceReport;

        List<String> sorted() {
            String[] all = new String[known.size()];
            int n = 0;
            for (Pos pos : known) all[n++] = keys.computeIfAbsent(pos, Pos::key);
            Arrays.sort(all);
            return Arrays.asList(all);
        }

        int count() {
            return reported == null ? known.size() : Math.max(known.size(), reported.found + sinceReport);
        }
    }

    private Progress at(String id) { return islands.computeIfAbsent(id, ignored -> new Progress()); }
    Set<Pos> known(String id) { return at(id).known; }
    int found(String id) { return at(id).count(); }
    int total(String id, FairySoulData data) {
        Report report = at(id).reported;
        return report == null ? data.on(id).size() : report.total;
    }
    /** How many more souls Hypixel counts on this island than our list holds. Zero before the guide was opened. */
    int unlisted(String id, FairySoulData data) {
        Report report = at(id).reported;
        return report == null ? 0 : Math.max(0, report.total - data.on(id).size());
    }
    /** Souls the list has no place for: Hypixel's total against ours, or more where the guide counts more. */
    int unlisted(FairySoulData data) {
        int here = 0;
        for (String id : islands.keySet()) here += unlisted(id, data);
        return Math.max(here, data.max() - data.size());
    }
    List<String> reported() {
        return islands.entrySet().stream().filter(e -> e.getValue().reported != null).map(Map.Entry::getKey).toList();
    }
    int before(String id) { return found(id) - known(id).size(); }
    long overall() { return Math.max(tab, counted()); }

    private int counted() {
        int sum = other == null ? 0 : other;
        for (var p : islands.values()) sum += p.count();
        return sum;
    }

    /** What the whole guide counts beside the islands. */
    void other(int found) { other = found; }
    void handed(int souls) { handed = souls; }

    /** Tia took some. Before the level task was read nobody knows how many she had. */
    void handedMore(long souls) {
        if (handed != null && souls > 0 && souls < 1000) handed += (int) souls;
    }

    /** What waits for Tia, once both the whole guide and the level task were read on this profile. */
    Tia tia() {
        return other == null || handed == null ? Tia.UNKNOWN : new Tia(Math.max(0, counted() - handed), handed);
    }
    /** The tab list's count for the island the player is on. */
    boolean here(String id, int found, int total, long now, FairySoulData data) {
        var p = at(id);
        if (found > total || p.reported != null && p.reported.total == total && p.reported.found + p.sinceReport == found)
            return false;
        p.reported = new Report(found, total, now);
        p.sinceReport = 0;
        if (found == total) p.known.addAll(data.on(id));
        return true;
    }
    void reset(String id) { islands.remove(id); }

    void mark(String id, Pos point, boolean fresh) {
        var p = at(id);
        if (p.known.add(point) && fresh && p.reported != null
                && p.reported.found + p.sinceReport < p.reported.total) p.sinceReport++;
    }

    /** A new soul without a place on our list. It counts here only while the guide knows of such souls here. */
    boolean markUnlisted(String id, FairySoulData data) {
        var p = at(id);
        if (unlisted(id, data) == 0 || p.count() >= p.reported.total) return false;
        p.sinceReport = p.count() + 1 - p.reported.found;
        return true;
    }

    void report(String id, GuideMenuRead.Count count, long now, FairySoulData data) {
        var p = at(id);
        p.reported = new Report(count.found(), count.total(), now);
        p.sinceReport = 0;
        if (count.found() == count.total()) p.known.addAll(data.on(id));
    }

    boolean importProfile(String text, String profile, FairySoulData data) {
        try {
            var profiles = JsonParser.parseString(text).getAsJsonObject();
            var selected = profiles.get(profile);
            if (selected == null && !profile.startsWith("alpha-")) selected = profiles.get(profile.replace("-", ""));
            if (selected == null || !selected.isJsonObject()) return false;
            Map<String, Set<Pos>> additions = new TreeMap<>();
            for (var entry : selected.getAsJsonObject().entrySet()) {
                String id = Islands.id(entry.getKey());
                if (data.on(id).isEmpty() || !entry.getValue().isJsonArray()) continue;
                Set<String> keys = new HashSet<>();
                for (var key : entry.getValue().getAsJsonArray())
                    if (key.isJsonPrimitive()) keys.add(key.getAsString());
                for (Pos pos : data.on(id))
                    if (keys.contains(pos.key())) additions.computeIfAbsent(id, k -> new HashSet<>()).add(pos);
            }
            additions.forEach((id, points) -> known(id).addAll(points));
            return !additions.isEmpty();
        } catch (RuntimeException malformed) {
            return false;
        }
    }

    String encode() {
        Map<String, Saved> saved = new TreeMap<>();
        islands.forEach((id, p) -> {
            if (p.reported != null || !p.known.isEmpty())
                saved.put(id, new Saved(p.sorted(), p.reported, p.sinceReport));
        });
        return JSON.toJson(new Snapshot(tab, saved, other, handed));
    }

    static SoulBook decode(String text, FairySoulData data) {
        var book = new SoulBook();
        if (text.isEmpty()) return book;
        try {
            Snapshot snapshot = JSON.fromJson(text, Snapshot.class);
            book.tab = snapshot.tab;
            book.other = snapshot.other;
            book.handed = snapshot.handed;
            snapshot.islands.forEach((id, saved) -> {
                Progress p = book.at(id);
                p.reported = saved.reported;
                p.sinceReport = saved.sinceReport;
                Set<String> keys = Set.copyOf(saved.keys);
                for (Pos pos : data.on(id))
                    if (keys.contains(pos.key()) || p.reported != null && p.reported.found == p.reported.total)
                        p.known.add(pos);
            });
            return book;
        } catch (RuntimeException malformed) {
            return new SoulBook();
        }
    }
}
