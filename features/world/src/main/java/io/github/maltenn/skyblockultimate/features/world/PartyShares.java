package io.github.maltenn.skyblockultimate.features.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Who of the party said in party chat that their loot share is safe. Quiet until somebody does. */
final class PartyShares {
    /** The message can come before the mob is in sight. Source: SBO LootshareParty.kt. */
    private static final long LEAD = 30_000;

    record View(int safe, int all, List<String> missing) {}

    private final Map<String, Long> said = new HashMap<>();

    void said(String name, long now) { said.put(name.toLowerCase(Locale.ROOT), now); }

    void clear() { said.clear(); }

    /**
     * @param others the party without the player, by name
     * @param since when the mob was first seen
     * @return null while nobody said anything about this mob
     */
    View view(List<String> others, boolean own, long since) {
        said.values().removeIf(at -> at < since - LEAD);
        if (said.isEmpty() || others.isEmpty()) return null;
        var missing = new ArrayList<String>();
        for (String name : others) if (!said.containsKey(name.toLowerCase(Locale.ROOT))) missing.add(name);
        if (missing.size() == others.size()) return null;
        return new View(others.size() - missing.size() + (own ? 1 : 0), others.size() + 1, List.copyOf(missing));
    }
}
