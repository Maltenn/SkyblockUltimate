package io.github.maltenn.skyblockultimate.features.combat;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Names from SkyHanni SlayerType.kt, tiers from Skyblocker SlayerType.java. First tiers still need a recording. */
final class MinibossRoster {
    private static final List<String> TIERS = List.of("I", "II", "III", "IV", "V");

    enum SlayerKind {
        REVENANT("Revenant Horror", Set.of("Revenant Sycophant"),
                Set.of("Revenant Champion", "Deformed Revenant"), Set.of("Atoned Champion", "Atoned Revenant")),
        TARANTULA("Tarantula Broodfather", Set.of("Tarantula Vermin"),
                Set.of("Tarantula Beast", "Mutant Tarantula"), Set.of("Primordial Jockey", "Primordial Viscount")),
        SVEN("Sven Packmaster", Set.of("Pack Enforcer"),
                Set.of("Sven Follower", "Sven Alpha", "Follower Soul", "Primal Soul"), Set.of()),
        VOIDGLOOM("Voidgloom Seraph", Set.of("Voidling Devotee"),
                Set.of("Voidling Radical", "Voidcrazed Maniac"), Set.of()),
        INFERNO("Inferno Demonlord", Set.of("Flare Demon"),
                Set.of("Kindleheart Demon", "Burningsoul Demon"), Set.of()),
        RIFTSTALKER("Riftstalker Bloodfiend", Set.of(), Set.of(), Set.of());

        private final String boss;
        private final List<Set<String>> roster;

        SlayerKind(String boss, Set<String> third, Set<String> fourth, Set<String> fifth) {
            this.boss = boss;
            var cumulative = new HashSet<>(third);
            cumulative.addAll(fourth);
            var throughFourth = Set.copyOf(cumulative);
            cumulative.addAll(fifth);
            roster = List.of(third, throughFourth, Set.copyOf(cumulative));
        }
    }

    record Quest(SlayerKind kind, int tier) {}

    private MinibossRoster() {}

    static Optional<Quest> quest(String sidebarBoss) {
        if (sidebarBoss == null) {
            return Optional.empty();
        }
        String line = sidebarBoss.strip();
        int split = line.lastIndexOf(' ');
        int tier = TIERS.indexOf(line.substring(split + 1)) + 1;
        if (split > 0 && tier > 0) {
            String boss = line.substring(0, split);
            for (SlayerKind kind : SlayerKind.values()) {
                if (kind.boss.equals(boss)) {
                    return Optional.of(new Quest(kind, tier));
                }
            }
        }
        return Optional.empty();
    }

    static Set<String> names(SlayerKind kind, int tier) {
        return tier < 3 || tier > 5 ? Set.of() : kind.roster.get(tier - 3);
    }

    /** Whatever the running quest: a name on any roster. */
    static boolean known(String mobName) {
        for (SlayerKind kind : SlayerKind.values()) {
            if (names(kind, 5).contains(mobName)) return true;
        }
        return false;
    }

    static boolean isMiniboss(String mobName, Quest quest) {
        String stripped = mobName.strip();
        for (String name : names(quest.kind(), quest.tier())) {
            if (name.equalsIgnoreCase(stripped)) {
                return true;
            }
        }
        return false;
    }
}
