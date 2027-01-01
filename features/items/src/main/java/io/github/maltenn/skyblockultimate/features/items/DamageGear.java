package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import io.github.maltenn.skyblockultimate.features.items.DamageModel.Style;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What the damage page may recommend in place of a player's gear, and what weapons do to one kind of mob. */
final class DamageGear {
    /** @param item the id, or that of a set with a {@code *} in place of the piece */
    record Candidate(String item, String style, String where) {
        boolean set() {
            return item.endsWith("*");
        }

        boolean fits(Style want, DamageTarget target) {
            boolean kind = style.equals("both") ? want != Style.ABILITY : style.equals(want.name().toLowerCase(java.util.Locale.ROOT));
            return kind && (where.equals("-") || where.equals(target.id())
                    || where.startsWith("!") && !where.substring(1).equals(target.id()));
        }

        List<String> pieces() {
            if (!set()) return List.of(item);
            String set = item.substring(0, item.length() - 1);
            return List.of(set + "HELMET", set + "CHESTPLATE", set + "LEGGINGS", set + "BOOTS");
        }
    }

    private static final class Data {
        static final List<Candidate> GEAR = new ArrayList<>();
        static final Map<String, Map<String, Double>> TIMES = new HashMap<>();

        static {
            for (String line : UpgradeTable.resource("damage_gear.tsv")) {
                String[] c = line.split("\t", -1);
                GEAR.add(new Candidate(c[0], c[1], c[2]));
            }
            for (String line : UpgradeTable.resource("damage_weapons.tsv")) {
                String[] c = line.split("\t", -1);
                TIMES.computeIfAbsent(c[0], id -> new HashMap<>()).put(c[1], Double.parseDouble(c[2]));
            }
        }
    }

    private DamageGear() {
    }

    static List<Candidate> all() {
        return Data.GEAR;
    }

    static Map<String, Map<String, Double>> weapons() {
        return Data.TIMES;
    }

    static String plain(String id) {
        return id.startsWith("STARRED_") ? id.substring("STARRED_".length()) : id;
    }

    /** How many times its plain damage a weapon does to the target. */
    static double times(String weapon, DamageTarget target) {
        double times = 1;
        for (var row : Data.TIMES.getOrDefault(plain(weapon), Map.of()).entrySet()) {
            times *= 1 + (row.getValue() - 1) * (row.getKey().equals("any") ? 1 : target.share(row.getKey()));
        }
        return times;
    }
}
