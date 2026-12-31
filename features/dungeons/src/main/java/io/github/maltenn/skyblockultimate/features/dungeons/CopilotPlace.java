package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Comparator;

/**
 * Where the next step is. Only places the player can know: a door that was seen or is on the map in the hand, a room of
 * that map, a task whose tag stands open, the relic they carry. Nothing about secrets and nothing about a key, which
 * may lie behind a wall.
 *
 * @param mark no other feature marks it, so the Next step does
 * @param walls the mark shows through walls: the place comes from the held map
 */
record CopilotPlace(Vec3 at, boolean mark, boolean walls) {
    static CopilotPlace find(String step, CopilotState s, ValueReader v, Settings settings, Vec3 feet) {
        if (step.startsWith("role_")) {
            if (s.step() == null || s.step().route().isEmpty() || !agree(v, feet)) return null;
            return new CopilotPlace(SpeedrunRoles.door(s.step().route().getFirst()).add(0, 2.5, 0), true, true);
        }
        return switch (step) {
            case "open_wither_door", "open_blood_door" -> !step.contains(s.door()) || s.door().isEmpty() ? null
                    : v.get(DoorKeys.DOOR_AT).map(at -> new CopilotPlace(at.add(0, 2.5, 0),
                    !settings.get(DoorKeys.DOORS) || !MarkStyle.named(settings.get(DoorKeys.MARK)), true)).orElse(null);
            case "solve_puzzle" -> room(v, feet, MapColors.Kind.PUZZLE, CopilotRules.named(s));
            case "back_fairy" -> room(v, feet, MapColors.Kind.FAIRY, "");
            case "your_terminal" -> GoldorPlaces.ALL.stream().filter(p -> p.section() == s.mine().section()
                            && p.kind() == s.mine().kind() && p.number() == s.mine().number()).findFirst()
                    .map(p -> new CopilotPlace(p.middle(), !settings.get(GoldorTasks.MARKS), false)).orElse(null);
            case "f7_terminal" -> !s.p3().equals("working") ? null : v.get(GoldorTasks.NEAREST_AT)
                    .map(at -> new CopilotPlace(at, !settings.get(GoldorTasks.MARKS), false)).orElse(null);
            case "relic" -> {
                for (var kind : RelicKind.values()) {
                    if (kind.id.equalsIgnoreCase(s.relic())) yield new CopilotPlace(kind.block.center(), false, false);
                }
                yield null;
            }
            default -> null;
        };
    }

    /** The map and the ground say the same about the room the player is in. */
    private static boolean agree(ValueReader v, Vec3 feet) {
        var view = v.get(RolePlanner.View.KEY).orElse(null);
        if (view == null || view.own() < 0) return false;
        var here = view.grid().tiles().get(view.own());
        return here != null && here.tiles().contains(MapMarks.feet(feet));
    }

    /** The nearest open room of a kind, none while the player is in it. */
    private static CopilotPlace room(ValueReader v, Vec3 feet, MapColors.Kind kind, String name) {
        if (!agree(v, feet)) return null;
        var view = v.get(RolePlanner.View.KEY).orElseThrow();
        var rooms = view.grid().rooms().stream().filter(r -> r.kind() == kind && r.discovered()
                && r.state() != MapColors.State.GREEN && r.state() != MapColors.State.FAILED).toList();
        if (kind == MapColors.Kind.PUZZLE) {
            var called = rooms.stream().filter(r -> r.puzzle().equalsIgnoreCase(name)
                    || name.equalsIgnoreCase(RoomDone.name(r, view.names()))).toList();
            // One open puzzle can only be this one.
            if (!called.isEmpty()) rooms = called;
            else if (rooms.size() != 1 || !rooms.getFirst().puzzle().isEmpty()) return null;
        }
        if (rooms.stream().anyMatch(r -> r.tiles().contains(view.own()))) return null;
        return rooms.stream().flatMap(r -> r.tiles().stream()).map(tile -> RoomGrid.centre(tile, 72))
                .min(Comparator.comparingDouble(feet::distanceTo)).map(at -> new CopilotPlace(at, true, true)).orElse(null);
    }
}
