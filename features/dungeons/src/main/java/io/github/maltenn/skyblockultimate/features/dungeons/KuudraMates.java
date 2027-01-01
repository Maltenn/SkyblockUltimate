package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.*;

/** Private companion labels for the unchanged T1..T5 rows. Only a matching finish can give a name meaning. */
final class KuudraMates {
    private final Map<Integer, List<Finish>> tiers = new HashMap<>();

    private record Shared(int count, KuudraRecordRun last) {
        Shared combine(Shared other) {
            return new Shared(count + other.count, last.end() >= other.last.end() ? last : other.last);
        }
    }

    private final Map<String, Shared> players = new HashMap<>();

    private record Finish(KuudraRecordRun run, List<String> names) {
        @Override public String toString() { return run.toString(); }
    }

    /** The official packet identifies party accounts. The reverse lookup requires a listed player here, now. */
    static List<String> present(Party party, Optional<PartyInfo> packet) {
        String self = party.localName().orElse("");
        if (self.isBlank() || packet.isEmpty() || !packet.get().inParty()) return List.of();
        var names = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        for (var member : packet.get().others()) {
            party.name(member.uuid()).filter(name -> !self.equalsIgnoreCase(name) && valid(name))
                    .filter(name -> party.uuid(name).filter(member.uuid()::equals).isPresent())
                    .ifPresent(names::add);
        }
        return names.size() <= 3 ? List.copyOf(names) : List.of();
    }

    private static boolean valid(String name) {
        return name.matches("[A-Za-z0-9_]{1,16}");
    }

    void add(KuudraRecordRun run, List<String> names) {
        players.clear();
        var tier = tiers.computeIfAbsent(run.tier(), ignored -> new ArrayList<>());
        tier.addFirst(new Finish(run, names));
        if (tier.size() > KuudraRecordBook.KEPT) tier.removeLast();
    }

    /** Either listener can see the first profile id first. Merge any early finishes just once. */
    void load(Tracker tracker) {
        players.clear();
        for (int tier = 1; tier <= 5; tier++) {
            String label = tracker.label("mates" + tier).orElse("");
            if (label.isEmpty()) {
                if (tiers.containsKey(tier)) save(tracker, tier);
                continue;
            }
            var early = tiers.computeIfAbsent(tier, ignored -> new ArrayList<>());
            var saved = KuudraRecordBook.read(tier, tracker.label("T" + tier).orElse(""));
            var names = new HashMap<String, List<String>>();
            label.lines().forEach(line -> {
                var fields = line.split(" ", -1);
                if (fields.length != 2) return;
                var team = List.of(fields[1].split(",", -1));
                if (team.size() <= 3 && team.stream().allMatch(KuudraMates::valid))
                    names.put(fields[0], team);
            });
            boolean buffered = !early.isEmpty();
            var ends = new HashSet<Long>();
            early.forEach(f -> ends.add(f.run.end()));
            for (var run : saved.newest(KuudraRecordBook.KEPT)) {
                if (early.size() == KuudraRecordBook.KEPT) break;
                if (ends.add(run.end()))
                    early.add(new Finish(run, names.getOrDefault(Long.toString(run.end()), List.of())));
            }
            if (buffered) save(tracker, tier);
        }
    }

    void save(Tracker tracker, int tier) {
        var rows = new StringJoiner("\n");
        for (var finish : tiers.get(tier)) {
            if (!finish.names.isEmpty()) rows.add(finish.run.end() + " " + String.join(",", finish.names));
        }
        if (rows.length() == 0) tracker.removeLabel("mates" + tier);
        else tracker.setLabel("mates" + tier, rows.toString());
    }

    void forget(Tracker tracker) {
        tiers.clear();
        players.clear();
        for (int tier = 1; tier <= 5; tier++) tracker.removeLabel("mates" + tier);
    }

    List<String> names(KuudraRecordRun run) {
        for (var finish : tiers.getOrDefault(run.tier(), List.of())) {
            if (finish.run.end() == run.end()) return finish.names;
        }
        return List.of();
    }

    String summary(String player) {
        if (players.isEmpty()) {
            for (var tier : tiers.values()) {
                for (var finish : tier) {
                    for (String name : finish.names)
                        players.merge(name.toLowerCase(Locale.ROOT), new Shared(1, finish.run), Shared::combine);
                }
            }
        }
        var shared = players.get(player.toLowerCase(Locale.ROOT));
        if (shared == null) return "";
        var last = shared.last;
        String text = shared.count + " Kuudra · last T" + last.tier();
        if (last.millis() < 0) return text;
        long seconds = last.millis() / 1000;
        String timed = text + " " + seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
        return timed.length() <= PlayedBefore.ROOM ? timed : text;
    }
}
