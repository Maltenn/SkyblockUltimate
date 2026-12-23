package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.features.dungeons.LividColors.Signal;
import io.github.maltenn.skyblockultimate.features.dungeons.LividPick.Candidate;
import io.github.maltenn.skyblockultimate.features.dungeons.LividPick.State;
import java.util.*;

/**
 * Livids as Hypixel names their bodies, such as {@code Doctor Livid}. Only NPC bodies have such a name
 * and no account name holds a space, so a party member can never be among them.
 */
final class LividBodies {
    private record Known(String name, LividColors color) {}

    private final Map<Integer, Known> known = new HashMap<>();
    private final Map<Integer, LividColors> now = new LinkedHashMap<>();
    /** Bodies whose name tag has a readable colour. */
    private final Set<Integer> tagged = new HashSet<>();
    private int sure = -1;

    /** Adds the named bodies to those found by their tags. */
    void read(Mobs mobs, List<Candidate> candidates) {
        now.clear();
        tagged.clear();
        for (var body : mobs.bodies()) {
            String name = "npc".equals(body.variant()) ? mobs.npcName(body.id()).orElse(null) : null;
            if (name == null) continue;
            var entry = known.get(body.id());
            if (entry == null || !entry.name.equals(name)) {
                entry = new Known(name, LividColors.ofBody(name).orElse(null));
                known.put(body.id(), entry);
            }
            if (entry.color == null) continue;
            now.put(body.id(), entry.color);
            int at = -1;
            for (int i = 0; i < candidates.size(); i++) if (candidates.get(i).id() == body.id()) at = i;
            if (at >= 0 && candidates.get(at).tagColour().isPresent()) {
                tagged.add(body.id());
                continue;
            }
            var named = new Candidate(body.id(), OptionalInt.of(entry.color.rgb), body.position(),
                    Optional.of(body.box()), false);
            if (at >= 0) candidates.set(at, named);
            else candidates.add(named);
        }
        // A tag read without its body would count the same Livid twice.
        if (!now.isEmpty()) candidates.removeIf(c -> c.box().isEmpty() && !c.enderman()
                && c.tagColour().isPresent() && now.containsValue(c.color()));
    }

    boolean any() { return !now.isEmpty(); }

    /**
     * Every other Livid body, once the picked one is certain: its own name has the ceiling's colour, and
     * after a Master mode change it is either still the same body or its tag agrees too. The certain body
     * stays the same one while it is there, because names and ceiling need not change at the same moment.
     *
     * @param changes colours read from the ceiling itself, zero when the colour came from another block
     */
    Set<Integer> wrong(LividPick pick, Signal signal, long changes) {
        var picked = pick.picked();
        if (picked == null || signal == null || changes == 0) return Set.of();
        int id = picked.id();
        if (id != sure && now.containsKey(sure)) return Set.of();
        var color = now.get(id);
        boolean certain = pick.state() == State.HELD ? id == sure
                : pick.state() == State.FOUND && color != null && signal.accepted().contains(color)
                        && (changes <= 1 || id == sure || tagged.contains(id));
        if (!certain) return Set.of();
        sure = id;
        var others = new HashSet<>(now.keySet());
        others.remove(id);
        others.removeIf(other -> signal.accepted().contains(now.get(other)));
        return others;
    }

    void reset() {
        known.clear();
        now.clear();
        tagged.clear();
        sure = -1;
    }
}
