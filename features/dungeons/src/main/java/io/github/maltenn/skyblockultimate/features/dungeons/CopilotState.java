package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.List;

record CopilotState(boolean dungeon, String stage, boolean bloodDone, String floor, boolean started,
        String key, Long witherKeys, Boolean bloodKey, String door, Double distance,
        String phase, Long left, Long puzzles, String names, Long score, String rank,
        Long secrets, Long crypts, String mimic, Boolean prince, String role, Long dead, boolean ghost,
        String p3, String task, Double taskDistance, String gate, String dragon, String relic,
        String livid, String chest, Long profit, Long unopened, Boolean mapBlood, String room,
        String roomState, boolean countdown, boolean ready,
        SpeedrunRole job, RoleStep step, Long summons, String bossJob, BossJobs.Open mine, Options options) {

    record Options(boolean readyUp, boolean keys, boolean puzzles, boolean everyone, boolean scoreCheck,
                   long target, boolean boss, boolean chests, boolean distances) {}

    static final List<ValueKey<?>> INPUTS = List.of(
            SkyblockValues.ISLAND,
            DungeonCard.STAGE,
            DungeonCard.BLOOD_DONE,
            DungeonRun.FLOOR,
            DungeonRun.SECONDS,
            DoorKeys.KEY_STEP,
            DoorKeys.WITHER_KEYS,
            DoorKeys.BLOOD_KEY,
            DoorKeys.NEAREST_DOOR,
            DoorKeys.NEAREST_DOOR_DISTANCE,
            BloodCamp.PHASE,
            BloodCamp.LEFT,
            PuzzleStatus.OPEN,
            PuzzleStatus.NAMES,
            DungeonRun.SCORE,
            DungeonRun.RANK,
            DungeonRun.SECRETS_NEEDED,
            DungeonRun.CRYPTS,
            DungeonSpecial.MIMIC_STATE,
            DungeonSpecial.PRINCE_KILLED,
            Teammates.MY_CLASS,
            Teammates.DEAD,
            MapMarks.ROSTER,
            GoldorTasks.STATE,
            GoldorTasks.NEAREST,
            GoldorTasks.NEAREST_DISTANCE,
            GoldorTasks.GATE,
            M7Dragons.PRIORITY,
            Relics.CURRENT,
            LividFinder.LIVID_COLOR,
            LividFinder.HIT_IN,
            LividFinder.STATE,
            ChestProfit.BEST,
            ChestProfit.BEST_PROFIT,
            DungeonMap.HIDDEN,
            DungeonMap.BLOOD_OPEN,
            DungeonMap.ROOM,
            DungeonMap.ROOM_STATE,
            SpeedrunRoles.CURRENT,
            RoleStep.KEY,
            BloodCamp.SUMMONS,
            SpeedrunRoles.JOB,
            SpeedrunRoles.TASK);

    static CopilotState read(ValueReader v, Options options, boolean countdown, java.util.Set<String> ready,
                             boolean started, String stage, String blood) {
        var me = v.get(MapMarks.ROSTER).stream().flatMap(r -> r.mates().stream())
                .filter(TeamBook.Mate::self).findFirst();
        String phase = v.get(BloodCamp.PHASE).orElse(blood);
        return new CopilotState(
            Islands.id(v.get(SkyblockValues.ISLAND).orElse("")).equals("dungeon"),
            v.get(DungeonCard.STAGE).orElse(stage),
            v.get(DungeonCard.BLOOD_DONE).orElse(phase.equals("done")),
            v.get(DungeonRun.FLOOR).orElse(""),
            started || v.get(DungeonRun.SECONDS).orElse(0L) > 0,
            v.get(DoorKeys.KEY_STEP).orElse(""),
            v.get(DoorKeys.WITHER_KEYS).orElse(null),
            v.get(DoorKeys.BLOOD_KEY).orElse(null),
            v.get(DoorKeys.NEAREST_DOOR).orElse(""),
            v.get(DoorKeys.NEAREST_DOOR_DISTANCE).orElse(null),
            phase,
            v.get(BloodCamp.LEFT).orElse(null),
            v.get(PuzzleStatus.OPEN).orElse(null),
            v.get(PuzzleStatus.NAMES).orElse(""),
            v.get(DungeonRun.SCORE).orElse(null),
            v.get(DungeonRun.RANK).orElse(""),
            v.get(DungeonRun.SECRETS_NEEDED).orElse(null),
            v.get(DungeonRun.CRYPTS).orElse(null),
            v.get(DungeonSpecial.MIMIC_STATE).orElse(""),
            v.get(DungeonSpecial.PRINCE_KILLED).orElse(null),
            v.get(Teammates.MY_CLASS).orElse(""),
            v.get(Teammates.DEAD).orElse(null),
            me.map(m -> m.state() == TeamBook.State.DEAD).orElse(false),
            v.get(GoldorTasks.STATE).orElse(""),
            v.get(GoldorTasks.NEAREST).orElse(""),
            v.get(GoldorTasks.NEAREST_DISTANCE).orElse(null),
            v.get(GoldorTasks.GATE).orElse(""),
            v.get(M7Dragons.PRIORITY).orElse(""),
            v.get(Relics.CURRENT).orElse(""),
            // No target while he cannot be hurt yet (the Livid card counts that down) or once he is dead.
            v.get(LividFinder.HIT_IN).isPresent() || v.get(LividFinder.STATE).orElse("").equals("done") ? "" : v.get(LividFinder.LIVID_COLOR).orElse(""),
            v.get(ChestProfit.BEST).orElse(""),
            v.get(ChestProfit.BEST_PROFIT).orElse(null),
            v.get(DungeonMap.HIDDEN).orElse(null),
            v.get(DungeonMap.BLOOD_OPEN).orElse(null),
            v.get(DungeonMap.ROOM).orElse(""),
            v.get(DungeonMap.ROOM_STATE).orElse(""),
            countdown, me.map(m -> ready.contains(m.name())).orElse(false),
            SpeedrunRole.of(v.get(SpeedrunRoles.CURRENT).orElse("")),
            v.get(RoleStep.KEY).orElse(null),
            v.get(BloodCamp.SUMMONS).orElse(0L),
            v.get(SpeedrunRoles.JOB).orElse(""),
            v.get(SpeedrunRoles.TASK).orElse(null), options);
    }
}
