package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.PartyInfo;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyRole;
import java.util.*;
import java.util.function.Function;

import static io.github.maltenn.skyblockultimate.api.skyblock.PartyRole.*;

/** Packet identities survive name loss. Chat-only names are tentative until the next answer. */
final class PartyBook {
    record Entry(Optional<String> uuid, Optional<String> name, PartyRole role, boolean self) {
        String label() { return name.orElse(self ? "You" : "Member"); }
        String key() { return uuid.orElseGet(this::label); }
        Entry role(PartyRole next) { return new Entry(uuid, name, next, self); }
        boolean matches(Entry other) {
            if (self && other.self) return true;
            if (uuid.isPresent() && other.uuid.isPresent()) return uuid.equals(other.uuid);
            return name.isPresent() && name.get().equalsIgnoreCase(other.name.orElse(""));
        }
    }

    record Change(List<String> joined, List<String> left, String reason, String previous,
                  String leader, boolean ended) {}

    private final Map<String, String> memory;
    /** Members who lost the connection, by name, and when. Hypixel takes them out after five minutes. */
    private final Map<String, Long> offline;
    private final List<Entry> roster = new ArrayList<>();
    private final Set<String> listed = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private final Set<String> knownOthers = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private boolean listing;
    private long deadline;
    private int listSize;
    private Entry me = new Entry(Optional.empty(), Optional.empty(), MEMBER, true);
    private boolean official;
    /** The book before the last warp, until the first word about the party in this lobby. */
    private PartyBook before;

    PartyBook() { this(null); }

    /** A warp does not leave the party: names stay, and who was in it is what the next answer is compared with. */
    PartyBook(PartyBook previous) {
        memory = previous == null ? new HashMap<>() : previous.memory;
        offline = previous == null ? new TreeMap<>(String.CASE_INSENSITIVE_ORDER) : previous.offline;
        // Two warps in a row can pass without an answer.
        before = previous != null && previous.before != null ? previous.before : previous;
    }

    /** Lines alone can be from long ago, so only an official roster is taken over. */
    private void resume() {
        if (before == null) return;
        if (roster.isEmpty() && before.official) {
            roster.addAll(before.roster);
            official = true;
            self().ifPresent(e -> me = e);
        }
        before = null;
    }

    int size() { return roster.size(); }
    List<Entry> others() { return roster.stream().filter(e -> !e.self()).toList(); }
    Optional<String> leader() { return leader(roster); }
    boolean youLead() { return selfRole() == LEADER; }
    PartyRole selfRole() { return self().map(Entry::role).orElse(MEMBER); }
    Optional<Entry> self() { return roster.stream().filter(Entry::self).findFirst(); }
    String source() { return official ? "mod_api" : "chat"; }

    private static Optional<String> leader(List<Entry> entries) {
        return entries.stream().filter(e -> e.role() == LEADER).findFirst().flatMap(Entry::name);
    }

    private static List<String> difference(List<Entry> entries, List<Entry> other) {
        return entries.stream().filter(e -> !e.self() && other.stream().noneMatch(e::matches))
                .flatMap(e -> e.name().stream()).toList();
    }

    private Change diff(List<Entry> old, String reason) {
        self().ifPresent(e -> me = e);
        if (old.size() == roster.size() && new HashSet<>(old).containsAll(roster)) return null;
        boolean ended = roster.isEmpty() && !old.isEmpty();
        return new Change(difference(roster, old), ended ? List.of() : difference(old, roster),
                reason, leader(old).orElse(""), leader().orElse(""), ended);
    }

    Change packet(PartyInfo info, Function<String, Optional<String>> names) {
        resume();
        var old = List.copyOf(roster);
        listing = false;
        official = true;
        roster.clear();
        for (var member : info.members()) {
            String id = member.uuid();
            names.apply(id).ifPresent(name -> memory.put(id, name));
            roster.add(new Entry(Optional.of(id), Optional.ofNullable(memory.get(id)), member.role(), member.self()));
        }
        var unknown = others().stream().filter(e -> e.name().isEmpty()).toList();
        var candidates = old.stream().filter(e -> !e.self() && e.uuid().isEmpty() && e.name().isPresent()
                && roster.stream().noneMatch(e::matches)).toList();
        if (unknown.size() == 1 && candidates.size() == 1) {
            var entry = unknown.getFirst();
            var name = candidates.getFirst().name();
            memory.put(entry.key(), name.orElseThrow());
            roster.set(roster.indexOf(entry), new Entry(entry.uuid(), name, entry.role(), false));
        }
        return diff(old, info.inParty() ? "left" : "mod_api");
    }

    /** Resolve late arrivals once per sample and return the UUIDs currently listed here. */
    Set<String> resolve(Function<String, Optional<String>> ids, Function<String, Optional<String>> names) {
        var lobby = new HashSet<String>();
        roster.replaceAll(e -> {
            var id = e.uuid().or(() -> e.name().flatMap(ids));
            if (id.isEmpty()) return e;
            var listedName = names.apply(id.get());
            if (listedName.isPresent()) lobby.add(id.get());
            var name = listedName.or(e::name);
            if (id.equals(e.uuid()) && name.equals(e.name())) return e;
            name.ifPresent(n -> memory.put(id.get(), n));
            return new Entry(id, name, e.role(), e.self());
        });
        // A chat name and a previously unnamed packet member can resolve to the same player.
        var known = new HashSet<String>();
        roster.removeIf(e -> e.uuid().isPresent() && !known.add(e.uuid().get()));
        self().ifPresent(e -> me = e);
        return lobby;
    }

    private void put(String name, PartyRole role) {
        Entry entry = new Entry(Optional.empty(), Optional.of(name), MEMBER, false);
        for (var existing : roster) {
            if (existing.matches(entry)) {
                if (role == null || existing.role() == role) return;
                entry = existing;
                break;
            }
        }
        if (me.matches(entry) && !entry.self()) entry = me;
        roster.remove(entry);
        if (entry.self()) roster.removeIf(Entry::self);
        if (role == LEADER) roster.replaceAll(e -> e.role() == LEADER ? e.role(MEMBER) : e);
        roster.add(role == null ? entry : entry.role(role));
    }

    private Change chat(Runnable edit, String reason) {
        resume();
        var old = List.copyOf(roster);
        listing = false;
        if (old.isEmpty()) official = false;
        edit.run();
        return diff(old, reason);
    }

    Change youJoined(String leader) {
        return chat(() -> {
            roster.clear();
            roster.add(me.role(MEMBER));
            put(leader, LEADER);
        }, "left");
    }

    Change joined(String name) { return partyingWith(List.of(name)); }

    Change partyingWith(List<String> names) {
        return chat(() -> {
            if (roster.isEmpty()) roster.add(me.role(MEMBER));
            names.forEach(offline::remove);
            names.forEach(name -> put(name, null));
        }, "left");
    }

    void disconnected(String name, long millis) { offline.put(name, millis); }
    void rejoined(String name) { offline.remove(name); }
    boolean offline(Entry entry, long millis) {
        var since = entry.name().map(offline::get).orElse(null);
        return since != null && millis - since < 300_000;
    }

    Change left(String name, String reason) {
        return chat(() -> remove(name), reason);
    }

    private void remove(String name) {
        offline.remove(name);
        roster.removeIf(e -> name.equalsIgnoreCase(e.name().orElse("")));
    }

    Change transferred(String leader, String left, String by) {
        return chat(() -> {
            if (left != null) remove(left);
            if (by != null) put(by, MEMBER);
            put(leader, LEADER);
        }, "transfer");
    }

    Change promoted(String leader) { return transferred(leader, null, null); }

    Change roleChanged(String name, PartyRole role) {
        return chat(() -> put(name, role), "left");
    }

    void listHeader(int count, long millis) {
        resume();
        deadline = millis + 2000;
        listed.clear();
        knownOthers.clear();
        others().forEach(e -> e.name().ifPresent(knownOthers::add));
        listing = true;
        listSize = count;
    }

    Change listRow(String kind, List<String> names, long millis) {
        if (!listing || millis > deadline) return null;
        var old = List.copyOf(roster);
        if (roster.isEmpty()) roster.add(me.role(MEMBER));
        var role = switch (kind) {
            case "Leader" -> LEADER;
            case "Moderators" -> MODERATOR;
            default -> MEMBER;
        };
        for (String name : names) {
            listed.add(name);
            put(name, role);
        }
        // Keep existing members until the final row so repeated lists cannot simulate exits and joins.
        if (listed.size() >= listSize) {
            if (me.name().isEmpty() && knownOthers.size() == listed.size() - 1 && listed.containsAll(knownOthers)) {
                // Only the remaining name can be us if every other member was already known.
                roster.replaceAll(e -> e.name().isPresent() && listed.contains(e.label())
                        && !knownOthers.contains(e.label())
                        ? new Entry(me.uuid().or(e::uuid), e.name(), e.role(), true) : e);
            }
            roster.removeIf(e -> e.name().isEmpty() || !listed.contains(e.name().get()));
            listing = false;
        }
        return diff(old, "left");
    }

    Change ended(String reason) {
        offline.clear();
        var change = chat(roster::clear, reason);
        official = false;
        return change;
    }
}
