package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Where a faction quest is done or claimed, at foot height on a known path: the end of a way, not the exact spot of a
 * boss or a fish. {@link CrimsonBoss#seed} is the spot the miniboss timers look around, so it stays apart.
 *
 * @param reach how near the player is there
 */
record QuestPlace(String name, Vec3 point, double reach) {
    /** Where a fish or an item comes from, in words, and its chance in percent or 0. */
    record Source(String where, int chance) {}

    /** More places than this are everywhere: no name for the nearest one beside the guided place. */
    static final int FEW = 14;
    private static final double SPOT = 10, AREA = 16;
    private static final Map<String, QuestPlace> ALL = load();
    private static final Map<String, Source> SOURCES = new HashMap<>();
    private static final Map<String, List<QuestPlace>> SPOTS = spots();

    /** Every place where this quest can be done; none where nobody can say. */
    static List<QuestPlace> of(FactionQuest quest, KeyFaction side) {
        String kind = quest.category().name();
        var one = switch (quest.category()) {
            case Dojo, Kuudra -> ALL.get(kind + ",");
            case Miniboss, Fishing -> ALL.get(kind + "," + quest.name());
            case Fetch -> null;
            case Rescue -> side == null ? null : recruiter(side);
        };
        return one != null ? List.of(one) : SPOTS.getOrDefault(quest.name(), List.of());
    }

    static Source source(FactionQuest quest) {
        return SOURCES.get(quest.name());
    }

    static QuestPlace of(CrimsonBoss boss) {
        return ALL.get("Miniboss," + boss.displayName());
    }

    static QuestPlace board(KeyFaction faction) {
        return ALL.get("Board," + (faction == KeyFaction.MAGE ? "Mage" : "Barbarian"));
    }

    private static QuestPlace recruiter(KeyFaction side) {
        return RescuePlaces.ALL.stream().filter(p -> p.kind().equals("recruiter") && p.faction().equalsIgnoreCase(side.name()))
                .findFirst().map(p -> new QuestPlace("Rescue Recruiter", p.point(), 5)).orElse(null);
    }

    private static Map<String, List<QuestPlace>> spots() {
        var groups = new HashMap<String, List<Vec3>>();
        var places = new HashMap<String, List<QuestPlace>>();
        for (String[] row : RescuePlaces.rows("quest_spots")) {
            if (row[0].equals("spots")) {
                groups.put(row[1], Arrays.stream(row[2].split(";")).map(p -> p.split(" ")).map(QuestPlace::point).toList());
                continue;
            }
            SOURCES.put(row[1], new Source(row[3], Integer.parseInt(row[4])));
            double reach = row[2].endsWith("lava") ? SPOT : AREA;
            places.put(row[1], groups.getOrDefault(row[2], List.of()).stream()
                    .map(p -> new QuestPlace(row[1], p, reach)).toList());
        }
        return Map.copyOf(places);
    }

    private static Vec3 point(String... numbers) {
        return new Vec3(Integer.parseInt(numbers[0]) + .5, Integer.parseInt(numbers[1]), Integer.parseInt(numbers[2]) + .5);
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
                case "Miniboss", "Fishing" -> SPOT;
                default -> 5;
            };
            places.put(row[0] + "," + row[1], new QuestPlace(name, point(row[2], row[3], row[4]), reach));
        }
        return Map.copyOf(places);
    }
}
