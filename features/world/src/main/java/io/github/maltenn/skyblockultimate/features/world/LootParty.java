package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyInfo;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyMember;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Who of the party said that their loot share is safe, or dug the mob up. Read from their party lines only. */
final class LootParty {
    /** A call or a report this long before the mob came into view still counts for it. */
    private static final long LEAD_MILLIS = 30_000;

    /** @param missing names of members who have not said so. Those the game has no name for are counted in {@code size} only. */
    record Status(int safe, int size, List<String> missing) {
        boolean everyone() {
            return safe == size;
        }
    }

    private record Dug(String name, long at) {}

    private final Map<String, Long> said = new HashMap<>();
    private final Map<RareKind, Dug> dug = new HashMap<>();

    void line(String sender, String message, long now) {
        String name = sender.toLowerCase(Locale.ROOT);
        if (DianaSharePatterns.LOOT_SAFE.compiled().matcher(message).matches()) {
            said.put(name, now);
            return;
        }
        if (new CoordinateParser(false).parse(message).isEmpty()) return;
        var note = DianaSharePatterns.NOTE.compiled().matcher(message);
        var kind = note.matches() ? DianaSharePatterns.kind(note.group("kind")) : null;
        if (kind != null) dug.put(kind, new Dug(name, now));
    }

    /** A mob is dead or gone: what was said was about it. */
    void over(RareKind kind) {
        said.clear();
        dug.remove(kind);
    }

    void clear() {
        said.clear();
        dug.clear();
    }

    /**
     * Null when there is no party, or when nobody has said anything yet: then nobody may be using a mod that does.
     *
     * @param since when the mob was first seen
     * @param own whether the player is safe, by their own mob or by damage
     */
    Status status(PartyInfo party, Party names, RareKind kind, long since, boolean mine, boolean own) {
        if (party == null || !party.inParty() || party.others().isEmpty()) return null;
        int safe = mine || own ? 1 : 0;
        boolean heard = false;
        var missing = new ArrayList<String>();
        var digger = mine ? null : dug.get(kind);
        for (PartyMember member : party.others()) {
            String name = names.name(member.uuid()).orElse(null);
            String key = name == null ? "" : name.toLowerCase(Locale.ROOT);
            boolean told = said.getOrDefault(key, Long.MIN_VALUE) >= since - LEAD_MILLIS;
            heard |= told;
            if (told || digger != null && digger.name.equals(key) && digger.at >= since - LEAD_MILLIS) safe++;
            else if (name != null) missing.add(name);
        }
        return heard ? new Status(safe, party.others().size() + 1, List.copyOf(missing)) : null;
    }
}
