package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonClass.*;

import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.features.dungeons.GoldorBoard.Kind;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Who does what on Floor VII, as parties have played it since the Minister Update (patch 0.27.2, 2026-10-06): the ADG guide
 * on the Minecraft Wiki for F7, the class videos for M7. Sources: docs/research/dungeon-speedrun-roles.md. UNVERIFIED.
 */
final class BossJobs {
    /** @param number a terminal's usual number, 0 for a lever or device */
    record Task(Kind kind, int number) {}

    /** An open task of the section being worked on, or an early one of a later section. */
    record Open(int section, Kind kind, int number, String name, double distance) {}

    record Tasks(List<Open> open) {
        static final ValueKey<Tasks> KEY = ValueKey.of("dungeons.p3_open", Tasks.class);
    }

    private static final Map<DungeonClass, String> MAXOR = Map.of(
            MAGE, "Pull Maxor to the laser", BERSERK, "Right crystal, twice", ARCHER, "Left crystal, twice",
            HEALER, "Hold the right pad", TANK, "Hold the left pad");
    private static final Map<DungeonClass, String> STORM_F7 = Map.of(
            MAGE, "Clear mid, then hit Storm", BERSERK, "Prepare the lights", ARCHER, "Crush on yellow",
            HEALER, "Prepare the arrows", TANK, "Crush on purple");
    private static final Map<DungeonClass, String> STORM_M7 = Map.of(
            MAGE, "Set purple, then hit Storm", BERSERK, "Clear mobs, then arrows", HEALER, "Simon Says, then purple",
            TANK, "Crush on yellow");
    private static final Map<DungeonClass, String> RELICS = Map.of(
            MAGE, "Take the Blue relic", BERSERK, "Take the Orange relic", ARCHER, "Take the Red relic",
            HEALER, "Take the Purple relic", TANK, "Take the Green relic");

    private static final Task LEVER = new Task(Kind.LEVER, 0), DEVICE = new Task(Kind.DEVICE, 0);

    /** Sections 1 to 4. The Mage waits at the core from section 3 on. */
    private static final Map<DungeonClass, List<List<Task>>> TASKS = Map.of(
            ARCHER, List.of(terminals(4, 3), List.of(terminal(4), LEVER), List.of(terminal(4), LEVER), terminals(2)),
            BERSERK, List.of(List.of(), terminals(5, 3), List.of(terminal(3), DEVICE), List.of(terminal(3), LEVER)),
            HEALER, List.of(List.of(DEVICE), terminals(1), List.of(terminal(2), DEVICE), List.of(terminal(4), LEVER)),
            MAGE, List.of(List.of(LEVER), terminals(2), List.of(), List.of()),
            TANK, List.of(terminals(2, 1), List.of(LEVER), List.of(terminal(1), LEVER), terminals(1)));

    private BossJobs() {}

    private static Task terminal(int number) { return new Task(Kind.TERMINAL, number); }

    private static List<Task> terminals(int... numbers) {
        return Arrays.stream(numbers).mapToObj(BossJobs::terminal).toList();
    }

    /** @param phase a segment name of {@link DungeonSplits} */
    static String job(String floor, DungeonClass cls, String phase) {
        if (cls == null || !floor.equals("F7") && !floor.equals("M7")) return "";
        return switch (phase) {
            case "Maxor" -> MAXOR.get(cls);
            case "Storm" -> (floor.equals("F7") ? STORM_F7 : STORM_M7).getOrDefault(cls, "");
            case "Dragons" -> floor.equals("M7") ? RELICS.get(cls) : "";
            default -> "";
        };
    }

    /** The first of this class's tasks that is still open, in the order they are done. Null when none is known. */
    static Open mine(DungeonClass cls, int section, List<Open> open) {
        if (cls == null || section < 1 || section > 4) return null;
        // The Berserk shoots the arrows of section 4 while the others do the first.
        if (cls == BERSERK && section == 1) return nearest(open, 4, DEVICE);
        for (var task : TASKS.get(cls).get(section - 1)) {
            var found = nearest(open, section, task);
            if (found != null) return found;
        }
        return null;
    }

    private static Open nearest(List<Open> open, int section, Task task) {
        return open.stream().filter(o -> o.section == section && o.kind == task.kind && o.number == task.number)
                .min(Comparator.comparingDouble(Open::distance)).orElse(null);
    }
}
