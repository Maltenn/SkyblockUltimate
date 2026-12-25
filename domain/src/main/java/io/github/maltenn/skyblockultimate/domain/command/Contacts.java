package io.github.maltenn.skyblockultimate.domain.command;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Everybody an Abiphone can call, with the names {@code /call} takes: Captain Ahone answers to {@code ahone}, not to
 * the name on the menu. Bundled as {@code contacts.tsv}, so the names are there before the menu was ever opened.
 */
final class Contacts {
    /** Lower-case NPC name to its call names, the plainest first. */
    private static final Map<String, List<String>> CALLS = new LinkedHashMap<>();
    /** Call name to the NPC as the game writes it. */
    private static final Map<String, String> NPCS = new LinkedHashMap<>();

    static {
        try (InputStream in = Contacts.class.getResourceAsStream("/skyblockultimate/contacts.tsv")) {
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                if (line.startsWith("#")) continue;
                String[] cells = line.split("\t");
                var names = List.of(cells[1].split("\\|"));
                CALLS.put(cells[0].toLowerCase(Locale.ROOT), names);
                for (String name : names) NPCS.putIfAbsent(name, cells[0]);
            }
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private Contacts() {}

    /** Everybody's call names. Those on the player's own menu, and those called before, come first. */
    static List<SkyblockCompletions.Candidate> candidates(Set<String> menu, List<String> called) {
        Map<String, Boolean> names = new LinkedHashMap<>();
        for (String npc : menu) for (String name : CALLS.getOrDefault(npc, List.of(npc))) names.put(name, true);
        for (String name : called) names.put(name, true);
        for (String name : NPCS.keySet()) names.putIfAbsent(name, false);
        var rows = new ArrayList<SkyblockCompletions.Candidate>(names.size());
        names.forEach((name, own) -> {
            String npc = NPCS.getOrDefault(name, "");
            boolean same = npc.isEmpty() || npc.equalsIgnoreCase(name.replace('_', ' '));
            rows.add(new SkyblockCompletions.Candidate(name, same ? "Abiphone" : npc, own ? 1 : 0, false));
        });
        return rows;
    }
}
