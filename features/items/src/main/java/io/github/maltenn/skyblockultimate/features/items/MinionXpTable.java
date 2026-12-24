package io.github.maltenn.skyblockultimate.features.items;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Skill XP per collected item before any boost, from SkyHanni-REPO (MIT). Items are missing. */
final class MinionXpTable {
    private static final Map<String, XpRates.Rate> BY_ID = new HashMap<>();

    static {
        var stream = MinionXpTable.class.getResourceAsStream("/data/items/minion_xp.tsv");
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.startsWith("#") || line.isBlank()) continue;
                String[] f = line.split("\t");
                BY_ID.put(f[0], new XpRates.Rate(f[1], Double.parseDouble(f[2]), XpRates.BASE));
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private MinionXpTable() {}

    /** Present with 0 XP for an item that gives none, empty for one the table lacks. */
    static Optional<XpRates.Rate> find(String id) { return Optional.ofNullable(BY_ID.get(id)); }

    /** Whether the table says that this item gives no XP in a skill. */
    static boolean silent(String id, String skill) {
        var rate = BY_ID.get(id);
        return rate != null && (rate.xpPerItem() == 0 || !rate.skill().equals(skill));
    }

    static int size() { return BY_ID.size(); }
}
