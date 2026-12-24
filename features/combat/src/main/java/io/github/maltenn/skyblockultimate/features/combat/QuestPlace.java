package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashMap;
import java.util.Map;

/**
 * Where a faction quest is done or claimed, at foot height on a known path: the end of a way, not the exact spot of a
 * boss or a fish. {@link CrimsonBoss#seed} is the spot the miniboss timers look around, so it stays apart.
 *
 * @param reach how near the player is there
 */
record QuestPlace(String name, Vec3 point, double reach) {
    private static final Map<String, QuestPlace> ALL = load();

    /** Null where no place is known: Fetch, Rescue (it has its own guide) and most fish. */
    static QuestPlace of(FactionQuest quest) {
        String kind = quest.category().name();
        return switch (quest.category()) {
            case Dojo, Kuudra -> ALL.get(kind + ",");
            case Miniboss, Fishing -> ALL.get(kind + "," + quest.name());
            case Fetch, Rescue -> null;
        };
    }

    static QuestPlace of(CrimsonBoss boss) {
        return ALL.get("Miniboss," + boss.displayName());
    }

    static QuestPlace board(KeyFaction faction) {
        return ALL.get("Board," + (faction == KeyFaction.MAGE ? "Mage" : "Barbarian"));
    }

    private static Map<String, QuestPlace> load() {
        var places = new HashMap<String, QuestPlace>();
        for (String[] row : RescuePlaces.rows("quest_places")) {
            String name = switch (row[0]) {
                case "Board" -> "Town Board";
                case "Miniboss", "Fishing" -> row[1];
                default -> row[0];
            };
            double reach = switch (row[0]) {
                case "Miniboss", "Fishing" -> 10;
                default -> 5;
            };
            places.put(row[0] + "," + row[1], new QuestPlace(name, new Vec3(Integer.parseInt(row[2]) + .5,
                    Integer.parseInt(row[3]), Integer.parseInt(row[4]) + .5), reach));
        }
        return Map.copyOf(places);
    }
}
