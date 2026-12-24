package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Who does what before the boss. Sources and reasons: docs/research/dungeon-speedrun-roles.md. */
enum SpeedrunRole {
    CAMP("Blood rush and camp", "Clear the key rooms, then hold Blood", true),
    RUSH("Blood rush", "Clear the key rooms, then take a branch", true),
    DOOR("Doors", "Wait at each Wither door and open it", true),
    BIG("Big branch", "Clear the biggest branch, secrets on the way back", false),
    SMALL("Small branch", "Secrets in the first room, then the smallest branch", false),
    NEAR("Nearest branch", "Clear a free branch, secrets on the way back", false);

    final String title;
    final String job;
    final boolean rushes;
    final String id = name().toLowerCase(Locale.ROOT);

    SpeedrunRole(String title, String job, boolean rushes) {
        this.title = title;
        this.job = job;
        this.rushes = rushes;
    }

    static SpeedrunRole of(String id) {
        for (var role : values()) if (role.id.equals(id)) return role;
        return null;
    }

    /**
     * Everybody's role by floor and class. It depends only on what all five see alike, so two players with the mod get
     * roles that fit together. Players without a known class get none.
     */
    static Map<String, SpeedrunRole> assign(String floor, List<TeamBook.Mate> team) {
        var roles = new HashMap<String, SpeedrunRole>();
        var known = team.stream().filter(m -> m.cls().isPresent()).sorted(Comparator.comparing(TeamBook.Mate::name)).toList();
        if (floor.isEmpty()) return roles;
        if (team.size() == 1) {
            known.forEach(m -> roles.put(m.name(), RUSH));
            return roles;
        }
        boolean trio = floor.equals("F7") || floor.startsWith("M");
        boolean early = !trio && "E123".indexOf(floor.charAt(floor.length() - 1)) >= 0;
        var order = new ArrayList<DungeonClass>(early
                ? List.of(DungeonClass.BERSERK, DungeonClass.MAGE, DungeonClass.ARCHER)
                : List.of(DungeonClass.MAGE, DungeonClass.ARCHER, DungeonClass.BERSERK));
        order.addAll(List.of(DungeonClass.TANK, DungeonClass.HEALER));
        first(known, roles, order, trio ? CAMP : RUSH);
        if (trio) {
            first(known, roles, List.of(DungeonClass.ARCHER), RUSH);
            first(known, roles, List.of(DungeonClass.HEALER), DOOR);
        }
        first(known, roles, List.of(DungeonClass.BERSERK), BIG);
        first(known, roles, List.of(DungeonClass.TANK), SMALL);
        known.forEach(m -> roles.putIfAbsent(m.name(), NEAR));
        return roles;
    }

    private static void first(List<TeamBook.Mate> team, Map<String, SpeedrunRole> roles, List<DungeonClass> order, SpeedrunRole role) {
        for (var cls : order) {
            for (var mate : team) {
                if (mate.cls().orElseThrow() == cls && !roles.containsKey(mate.name())) {
                    roles.put(mate.name(), role);
                    return;
                }
            }
        }
    }
}
