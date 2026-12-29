package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What every teammate is doing, from the map in the player's hand and the party list: the room they are in, whether it
 * is still open, and for how long. Nothing the map does not show is guessed.
 */
final class TeamJobs {
    /** @param seconds in steps of five, 0 while it is not worth a word */
    record Job(String name, DungeonClass cls, String text, Tone tone, long seconds) {}
    /** Present while the map says what the team does, so that no other card has to. */
    static final ValueKey<Boolean> SHOWN = ValueKey.of("dungeons.team_jobs", Boolean.class);
    /** Rooms that got their check while a teammate was in them. */
    record Cleared(Map<String, Integer> rooms) {
        static final ValueKey<Cleared> KEY = ValueKey.of("dungeons.team_rooms", Cleared.class);
    }

    /** Whoever stays this long in a cleared room is looking for something. */
    private static final long LOOKING = 6_000;
    private record Stay(int room, long since) {}

    private final Map<String, Stay> stays = new HashMap<>();
    private final Map<Integer, State> states = new HashMap<>();
    private final Map<String, Integer> rooms = new HashMap<>();
    private Cleared cleared = new Cleared(Map.of());

    /** The same object until somebody clears another room. */
    Cleared cleared() { return cleared; }

    List<Job> read(MapMarks marks, MapDecoder grid, List<TeamBook.Mate> team, Map<Integer, String> names, long now) {
        var out = new ArrayList<Job>(4);
        for (var player : marks.players()) {
            if (player.name().isEmpty()) continue;
            int room = grid.tiles().get(player.tile()).first();
            var stay = stays.get(player.name());
            if (stay == null || stay.room != room) stays.put(player.name(), new Stay(room, now));
        }
        for (var room : grid.rooms()) {
            var before = states.put(room.first(), room.state());
            if (before != State.DISCOVERED || room.state() != State.WHITE && room.state() != State.GREEN) continue;
            for (var player : marks.players()) {
                if (!player.name().isEmpty() && room.tiles().contains(player.tile())) rooms.merge(player.name(), 1, Integer::sum);
            }
            if (!rooms.equals(cleared.rooms)) cleared = new Cleared(Map.copyOf(rooms));
        }
        for (var mate : team) {
            if (mate.self()) continue;
            var cls = mate.cls().orElse(null);
            if (mate.state() == TeamBook.State.DEAD) {
                stays.remove(mate.name());
                out.add(new Job(mate.name(), cls, "Dead", Tone.DANGER, mate.deadSince().isPresent() ? steps(now - mate.deadSince().getAsLong()) : 0));
                continue;
            }
            if (mate.state() == TeamBook.State.OFFLINE) {
                out.add(new Job(mate.name(), cls, "Offline", Tone.NEUTRAL, 0));
                continue;
            }
            var stay = stays.get(mate.name());
            var room = stay == null ? null : grid.tiles().get(stay.room);
            String text = room == null ? "" : text(room, names, now - stay.since);
            if (mate.state() == TeamBook.State.LOW && mate.percent().isPresent()) {
                out.add(new Job(mate.name(), cls, mate.percent().getAsInt() + "% health", Tone.WARNING, 0));
            } else if (!text.isEmpty()) {
                out.add(new Job(mate.name(), cls, text, Tone.NEUTRAL, open(room) ? steps(now - stay.since) : 0));
            }
        }
        return List.copyOf(out);
    }

    private static boolean open(MapRoom room) {
        return room.state() == State.DISCOVERED && room.kind() != Kind.ENTRANCE && room.kind() != Kind.FAIRY;
    }

    private static long steps(long millis) {
        long seconds = millis / 5000 * 5;
        return seconds < 10 ? 0 : seconds;
    }

    private static String text(MapRoom room, Map<Integer, String> names, long stayed) {
        String name = RoomDone.name(room, names);
        return switch (room.kind()) {
            case BLOOD -> "Blood";
            case ENTRANCE -> stayed < LOOKING ? "On the way" : "At the start";
            case FAIRY -> stayed < LOOKING ? "On the way" : "Fairy room";
            case PUZZLE -> room.state() == State.DISCOVERED ? name.isEmpty() ? "Puzzle" : name : stayed < LOOKING ? "On the way" : "Waiting";
            case TRAP -> room.state() == State.DISCOVERED ? "Trap" : "On the way";
            default -> room.state() == State.DISCOVERED ? name.isEmpty() ? "Clearing" : "Clears " + name
                    : stayed < LOOKING ? "On the way" : room.state() == State.WHITE ? "Secrets" : "Waiting";
        };
    }

    /** What {@code job} is worth to somebody who knows the class. */
    static String time(long seconds) {
        return seconds == 0 ? "" : seconds < 60 ? seconds + "s" : seconds / 60 + "m " + seconds % 60 + "s";
    }
}
