package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

/**
 * Who of the party said that their loot share is safe, for the rare mobs that are open now. Silence only means that
 * nobody told: a member without a mod never does. All times in milliseconds.
 */
final class PartyLoot {
    /** A report or the shared place often comes before the mob is in sight. */
    static final long LEAD = 30_000;

    /**
     * @param silent members without a report, "you" for the player
     * @param total 0 while the roster is unknown
     */
    record View(int ready, int total, List<String> silent) {
        void rows(List<Element> rows) {
            boolean all = total > 0 && silent.isEmpty();
            String count = total == 0 ? ready + " reported" : ready + "/" + total;
            // The card is short until it is held open: the last one missing belongs on the row itself.
            rows.add(Ui.row("Party loot", silent.size() == 1 ? count + " · " + silent.getFirst() + "?" : count,
                    all ? Tone.SUCCESS : Tone.NEUTRAL));
            if (!silent.isEmpty()) rows.add(Ui.hint("No report: " + String.join(", ", silent)));
        }
    }

    private final SkyblockState state;
    private final Party party;
    /** Lower case name to the time of the last report. */
    private final Map<String, Long> reports = new HashMap<>();
    /** Names by uuid. Somebody who left the lobby has no name there any more. */
    private final Map<String, String> names = new HashMap<>();
    private final Set<Integer> open = new HashSet<>(), known = new HashSet<>();
    private long killed = Long.MIN_VALUE;

    PartyLoot(SkyblockState state, Party party) {
        this.state = state;
        this.party = party;
    }

    /** One line of party chat. Whoever shares the place of the mob dug it up and always gets the loot. */
    boolean chat(String sender, String message, long now) {
        if (!DianaSharePatterns.LOOT.compiled().matcher(message).matches()
                && !DianaSharePatterns.SPAWN.compiled().matcher(message).matches()) return false;
        reports.put(sender.toLowerCase(Locale.ROOT), now);
        if (state.party().filter(PartyInfo::inParty).isEmpty()) party.refresh();
        return true;
    }

    /** A rare mob came into sight. Reports for an earlier one do not count for it. */
    void seen(int id, long now) {
        boolean back = !known.add(id);
        if (open.isEmpty() && !back) reports.values().removeIf(at -> at <= killed || at < now - LEAD);
        open.add(id);
    }

    void ended(int id, boolean dead, long now) {
        if (open.remove(id) && dead && open.isEmpty()) killed = now;
    }

    void clear() {
        reports.clear();
        open.clear();
        known.clear();
        killed = Long.MIN_VALUE;
    }

    /** Empty until somebody else reported or the player has the share: before that there is nothing to tell. */
    Optional<View> view(boolean own) {
        if (open.isEmpty()) return Optional.empty();
        String self = party.localName().orElse("").toLowerCase(Locale.ROOT);
        long told = reports.keySet().stream().filter(name -> !name.equals(self)).count();
        var roster = state.party().orElse(null);
        if (roster == null || !roster.inParty()) {
            // Without a party there is nobody to wait for. A report proves one whose roster is on its way.
            return told == 0 ? Optional.empty() : Optional.of(new View((int) told + (own ? 1 : 0), 0, List.of()));
        }
        if (told == 0 && !own) return Optional.empty();
        int ready = 0;
        var silent = new ArrayList<String>();
        for (var member : roster.members()) {
            if (!member.self()) party.name(member.uuid()).ifPresent(name -> names.put(member.uuid(), name));
            String name = member.self() ? "you" : names.get(member.uuid());
            // In another lobby: no name, and no part in this fight.
            if (name == null) continue;
            if (member.self() ? own || reports.containsKey(self) : reports.containsKey(name.toLowerCase(Locale.ROOT))) ready++;
            else silent.add(name);
        }
        return ready + silent.size() < 2 ? Optional.empty() : Optional.of(new View(ready, ready + silent.size(), List.copyOf(silent)));
    }
}
