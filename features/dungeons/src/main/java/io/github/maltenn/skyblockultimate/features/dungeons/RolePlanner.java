package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;

/**
 * The next room for a role, from the redrawn Magical Map alone: nothing that the map does not show is guessed. Rooms are
 * told apart by their first square.
 */
final class RolePlanner {
    /** Long enough away from a cleared room to say the player will not look for its other secrets. */
    static final long GIVEN_UP = 8_000;
    /** The Watcher needs this long before the first mobs can be killed (ADG Mage guide: 10 to 15 seconds). */
    static final long BEFORE_CAMP = 10_000;

    /** Seconds on foot through one square, a guess that only the comparison of rooms rests on. */
    private static final double SQUARE = 3;
    /** Points of the score that all rooms bring together, and what one secret is worth against them, tried out in TeamSim. */
    private static final double ROOMS = 140, SECRET = 1.5;
    private static final double SEARCH = 5, MINE = 1.5, STAY = 2, KEEP = 2, TAKEN = 0.5;
    /** As long as this a teammate may cross the room the player is heading for. */
    private static final long CROSSING = 2_000;
    /** After this long a teammate in a cleared room is not looking for its secrets, and one in an open room needs help. */
    private static final long LOOKING = 45_000, STUCK = 90_000;

    /** What {@link DungeonMap} knows now. {@code own} is -1 between rooms. */
    record View(MapDecoder grid, List<MapMarks.Player> mates, int own, Map<Integer, String> names,
                Map<Integer, MapSecrets.Count> secrets, String self) {
        View(MapDecoder grid, List<MapMarks.Player> mates, int own, Map<Integer, String> names) {
            this(grid, mates, own, names, Map.of(), "");
        }

        static final ValueKey<View> KEY = ValueKey.of("dungeons.map_view", View.class);
    }

    /**
     * @param key the team can open the next door
     * @param doorman a living teammate who opens the doors, empty for none
     * @param camping milliseconds since Blood opened, -1 before
     * @param cleared the Watcher let everyone go
     * @param secrets how many more still raise the score
     * @param enough the score is reached
     * @param waiting the Watcher is done and his mobs stand in Blood
     * @param alone nobody else is in the run
     */
    record Need(SpeedrunRole role, boolean key, String doorman, long camping, boolean cleared, long secrets, boolean enough,
                boolean waiting, boolean alone) {
        Need(SpeedrunRole role, boolean key, String doorman, long camping, boolean cleared, long secrets, boolean enough) {
            this(role, key, doorman, camping, cleared, secrets, enough, false, false);
        }

        /** The same but for the clock. */
        boolean same(Need other) {
            return other != null && role == other.role && key == other.key && doorman.equals(other.doorman)
                    && camping < 0 == other.camping < 0 && cleared == other.cleared && secrets == other.secrets
                    && enough == other.enough && waiting == other.waiting && alone == other.alone;
        }
    }

    private record Link(int edge, int to, boolean open) {}
    /** @param seconds on foot, about: only the comparison counts */
    private record Ways(Map<Integer, Integer> steps, Map<Integer, Link> from, Map<Integer, Integer> back, Map<Integer, Double> seconds) {}

    private final Set<Integer> given = new HashSet<>();
    private final Map<Integer, Long> leaving = new HashMap<>();
    private int branch = -1, target = -1, here = -1;
    /** The room whose secrets the player was last asked to take while standing in it. */
    private int asked = -1;
    private int searched = -1, searchedLeft;
    private long searching, watched;
    /** This long without a find in one room is enough. */
    private static final long SEARCHING = 60_000;
    private record Stay(int room, long since) {}
    /** Where each teammate is and since when. */
    private final Map<String, Stay> stays = new HashMap<>();
    /** Rooms that a teammate who is done reaches first. */
    private final Set<Integer> theirs = new HashSet<>();
    private long now;
    private View view;
    private Map<Integer, List<Link>> links;
    private Ways ways, roots;
    /** Ways of the grid the doors were read from: it stays the same while people walk about. */
    private MapDecoder read;
    private final Map<Integer, Ways> walked = new HashMap<>();

    void reset() {
        given.clear();
        leaving.clear();
        stays.clear();
        branch = target = here = asked = searched = -1;
        searching = watched = 0;
    }

    /** Null when the role asks for nothing the map can show. */
    RoleStep next(View seen, Need need, long time) {
        view = seen;
        now = time;
        if (read != seen.grid) {
            read = seen.grid;
            links = links();
            walked.clear();
        }
        for (var mate : seen.mates) {
            int in = room(mate.tile());
            if (!mate.name().isEmpty() && (!stays.containsKey(mate.name()) || stays.get(mate.name()).room != in)) {
                stays.put(mate.name(), new Stay(in, time));
            }
        }
        int own = room(seen.own);
        if (own < 0) return null;
        ways = walk(own, false);
        int start = own;
        for (var room : seen.grid.rooms()) if (room.kind() == Kind.ENTRANCE) start = room.first();
        roots = walk(start, true);
        watch(own, time);
        expect(own);
        var step = choose(own, need);
        // Nobody else may be at Blood, and it opens the boss.
        if (step == null && need.camping >= 0 && !need.cleared) step = toBlood(own);
        asked = step != null && step.id().equals("role_secrets") && step.tile() == own ? own : -1;
        return step;
    }

    private RoleStep choose(int own, Need need) {
        if (need.waiting && !need.cleared && (need.alone || need.role.rushes) && free(blood())) {
            var back = toBlood(own);
            return back == null ? null : new RoleStep(back.id(), "Kill the mobs in Blood", back.tile(), back.route());
        }
        if (need.enough && !need.cleared && need.role != SpeedrunRole.CAMP) return toBlood(own);
        if (need.enough) return null;
        // Alone every way back is your own: what this room still holds is taken before the next door.
        if (need.alone && need.secrets > 0 && need.camping < 0 && known(at(own)) && wanted(at(own))) return go(own, at(own), false);
        if (need.role.rushes && need.camping < 0) return rush(own, need);
        if (need.role == SpeedrunRole.CAMP && !need.cleared) return camp(own, need);
        return work(own, need);
    }

    private int room(int tile) {
        var room = view.grid.tiles().get(tile);
        return room == null ? -1 : room.first();
    }

    private MapRoom at(int first) { return view.grid.tiles().get(first); }

    private Map<Integer, List<Link>> links() {
        var out = new HashMap<Integer, List<Link>>();
        view.grid.edges().forEach((edge, type) -> {
            if (type == Edge.JOIN) return;
            var a = view.grid.tiles().get(edge / 2);
            var b = view.grid.tiles().get(edge / 2 + (edge % 2 == 1 ? 6 : 1));
            if (a == null || b == null || a == b) return;
            // Somebody has been behind it, so it is open whatever colour the map still has there.
            boolean open = type != Edge.WITHER && type != Edge.BLOOD || a.discovered() && b.discovered();
            out.computeIfAbsent(a.first(), k -> new ArrayList<>()).add(new Link(edge, b.first(), open));
            out.computeIfAbsent(b.first(), k -> new ArrayList<>()).add(new Link(edge, a.first(), open));
        });
        out.values().forEach(l -> l.sort(Comparator.comparingInt(Link::edge)));
        return out;
    }

    private Ways walk(int from, boolean locked) {
        return walked.computeIfAbsent(locked ? ~from : from, _ -> search(from, locked));
    }

    private Ways search(int from, boolean locked) {
        var out = new Ways(new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>());
        out.steps.put(from, 0);
        out.seconds.put(from, 0.0);
        var done = new HashSet<Integer>();
        var open = new TreeSet<>(Set.of(from));
        while (!open.isEmpty()) {
            int at = open.stream().min(Comparator.comparingDouble(out.seconds::get)).orElseThrow();
            open.remove(at);
            done.add(at);
            for (var link : links.getOrDefault(at, List.of())) {
                if (!link.open && !locked || done.contains(link.to)) continue;
                double seconds = out.seconds.get(at) + SQUARE * (at(at).tiles().size() + at(link.to).tiles().size()) / 2;
                if (seconds >= out.seconds.getOrDefault(link.to, Double.MAX_VALUE)) continue;
                out.seconds.put(link.to, seconds);
                out.steps.put(link.to, out.steps.get(at) + 1);
                out.from.put(link.to, link);
                out.back.put(link.to, at);
                open.add(link.to);
            }
        }
        return out;
    }

    private List<Integer> route(int to) {
        var doors = new ArrayList<Integer>();
        for (Integer at = to; at != null && ways.from.containsKey(at); at = ways.back.get(at)) {
            doors.addFirst(ways.from.get(at).edge);
        }
        return List.copyOf(doors);
    }

    /**
     * Leaving a room for a while although its secrets were asked for says that they are not wanted. Leaving it because
     * the way led on, as in a rush or to the end of a branch, says nothing.
     */
    private void watch(int own, long time) {
        if (own != here) {
            var left = here < 0 ? null : at(here);
            if (left != null && left.state() == State.WHITE && asked >= 0 && room(asked) == left.first()) leaving.put(left.first(), time);
            here = own;
        }
        leaving.remove(own);
        // Looked for long enough: whoever has not found it by now goes on.
        int left = known(at(own)) ? (int) left(at(own)) : -1;
        if (own != searched || left != searchedLeft) {
            if (own != searched) given.remove(own);
            searched = own;
            searchedLeft = left;
            searching = 0;
        } else if (asked == own) {
            searching += Math.clamp(time - watched, 0, 1000);
            if (searching >= SEARCHING) given.add(own);
        }
        watched = time;
        leaving.entrySet().removeIf(e -> time - e.getValue() >= GIVEN_UP && given.add(e.getKey()));
    }

    // ---- Blood rush

    private RoleStep rush(int own, Need need) {
        Link door = null;
        int side = -1;
        for (var entry : links.entrySet()) {
            if (!ways.steps.containsKey(entry.getKey()) || !at(entry.getKey()).discovered()) continue;
            for (var link : entry.getValue()) {
                if (link.open) continue;
                if (door == null || ways.steps.get(entry.getKey()) < ways.steps.get(side)) {
                    door = link;
                    side = entry.getKey();
                }
            }
        }
        if (door == null) {
            int next = nearest(id -> !at(id).discovered());
            return next < 0 ? null : new RoleStep("role_rush", "Look for the Wither door", next, route(next));
        }
        var to = new ArrayList<>(route(side));
        String name = view.grid.edges().get(door.edge) == Edge.BLOOD ? "Blood door" : "Wither door";
        if (need.role == SpeedrunRole.DOOR || need.key && need.doorman.isEmpty()) {
            to.add(door.edge);
            return new RoleStep("role_door", (need.key ? "Open the " : "Wait at the ") + name, side, to);
        }
        if (need.key) {
            boolean together = view.mates.stream().anyMatch(m -> (m.name().isEmpty() || m.name().equals(need.doorman)) && room(m.tile()) == own);
            return together ? null : RoleStep.here("role_leap", "Leap to " + need.doorman);
        }
        var room = at(side);
        if (!uncleared(room)) return null;
        return side == own ? new RoleStep("role_rush", "Clear " + name(room, "this room") + " for the key", side, List.of())
                : new RoleStep("role_rush", (name(room, "").isEmpty() ? "Go to the key room" : "Key room: " + name(room, "")) + far(side), side, to);
    }

    // ---- Blood camp

    private RoleStep camp(int own, Need need) {
        int blood = blood();
        if (blood < 0) return null;
        if (need.camping < BEFORE_CAMP && need.secrets > 0) {
            for (var link : links.getOrDefault(blood, List.of())) {
                var room = at(link.to);
                if (link.to == own && wanted(room)) {
                    return new RoleStep("role_secrets", "Secrets here · " + (BEFORE_CAMP - need.camping + 999) / 1000 + "s", own, List.of());
                }
            }
        }
        if (own != blood) return new RoleStep("role_camp", "Hold Blood", blood, route(blood));
        return null;
    }

    private int blood() {
        for (var room : view.grid.rooms()) if (room.kind() == Kind.BLOOD) return room.first();
        for (var entry : view.grid.edges().entrySet()) {
            if (entry.getValue() != Edge.BLOOD) continue;
            int a = room(entry.getKey() / 2), b = room(entry.getKey() / 2 + (entry.getKey() % 2 == 1 ? 6 : 1));
            return !at(a).discovered() ? a : b;
        }
        return -1;
    }

    private RoleStep toBlood(int own) {
        int blood = blood();
        return blood < 0 || blood == own ? null : new RoleStep("role_blood", "Go to Blood", blood, route(blood));
    }

    // ---- Branches

    private static boolean uncleared(MapRoom room) {
        return (room.state() == State.UNOPENED || room.state() == State.DISCOVERED)
                && room.kind() != Kind.ENTRANCE && room.kind() != Kind.BLOOD && room.kind() != Kind.FAIRY;
    }

    /** A cleared room that may hold more secrets. The map only says when all are found. */
    private boolean wanted(MapRoom room) {
        if (room.state() != State.WHITE || room.kind() != Kind.NORMAL || given.contains(room.first())) return false;
        return left(room) > 0;
    }

    private boolean known(MapRoom room) {
        return view.secrets.containsKey(room.first());
    }

    /** Secrets left in a room, usual ones for a room nobody has named yet. */
    private double left(MapRoom room) {
        var count = view.secrets.get(room.first());
        if (count != null) return count.total() - count.found();
        var known = RoomCatalog.named(name(room, ""));
        return known == null ? RoomCatalog.usualSecrets(room.tiles().size()) : known.secrets();
    }

    /**
     * Nobody else is at it. Somebody who only runs through does not take the player's target away, and somebody who has
     * stood there for long is not at it any more.
     */
    private boolean free(int id) {
        if (id == here) return true;
        for (var mate : view.mates) {
            if (room(mate.tile()) != id) continue;
            var stay = stays.get(mate.name());
            if (stay == null) return false;
            long time = now - stay.since;
            if ((id != room(target) || time >= CROSSING) && time < (uncleared(at(id)) ? STUCK : LOOKING)) return false;
        }
        return true;
    }

    private int nearest(Predicate<Integer> fits) {
        return ways.steps.keySet().stream().filter(fits)
                .min(Comparator.<Integer>comparingInt(ways.steps::get).thenComparing(Comparator.naturalOrder())).orElse(-1);
    }

    /** From the entrance to Blood, or to the last door known on the way there. */
    private List<Integer> mainPath() {
        int start = -1;
        for (var room : view.grid.rooms()) if (room.kind() == Kind.ENTRANCE) start = room.first();
        if (start < 0) return List.of();
        var all = walk(start, true);
        int end = blood();
        if (end < 0) {
            int most = 0;
            for (var entry : view.grid.edges().entrySet()) {
                if (entry.getValue() != Edge.WITHER) continue;
                for (int id : List.of(room(entry.getKey() / 2), room(entry.getKey() / 2 + (entry.getKey() % 2 == 1 ? 6 : 1)))) {
                    int steps = all.steps.getOrDefault(id, 0);
                    if (steps > most) {
                        most = steps;
                        end = id;
                    }
                }
            }
        }
        var path = new ArrayList<Integer>();
        for (Integer at = end; at != null && all.steps.containsKey(at); at = all.back.get(at)) path.addFirst(at);
        return path;
    }

    private List<Set<Integer>> branches(List<Integer> main) {
        var out = new ArrayList<Set<Integer>>();
        var seen = new HashSet<>(main);
        for (var room : view.grid.rooms()) if (room.kind() == Kind.FAIRY || room.kind() == Kind.ENTRANCE || room.kind() == Kind.BLOOD) seen.add(room.first());
        for (var room : view.grid.rooms()) {
            if (!seen.add(room.first())) continue;
            var group = new ArrayList<>(List.of(room.first()));
            for (int i = 0; i < group.size(); i++) {
                for (var link : links.getOrDefault(group.get(i), List.of())) if (seen.add(link.to)) group.add(link.to);
            }
            out.add(new HashSet<>(group));
        }
        return out;
    }

    private RoleStep work(int own, Need need) {
        var main = mainPath();
        if (need.role == SpeedrunRole.SMALL && main.size() > 1) {
            var first = at(main.get(1));
            if (ways.steps.containsKey(first.first()) && first.discovered() && need.secrets > 0
                    && (uncleared(first) && first.first() == own || wanted(first))) return go(own, first, uncleared(first));
        }
        Set<Integer> mine = Set.of();
        if (need.role == SpeedrunRole.BIG || need.role == SpeedrunRole.SMALL) {
            var groups = branches(main);
            mine = groups.stream().filter(g -> g.contains(room(branch)) && busy(g, need)).findFirst().orElse(null);
            if (mine == null) mine = pick(groups, own, need);
            if (mine == null) mine = Set.of();
            branch = mine.stream().filter(ways.steps::containsKey).min(Comparator.comparingInt(ways.steps::get)).orElse(-1);
        }
        int best = -1;
        double most = 0;
        for (int id : new TreeSet<>(ways.steps.keySet())) {
            var room = at(id);
            boolean clear = uncleared(room);
            if (!clear && !(need.secrets > 0 && wanted(room)) || !free(id)) continue;
            double worth = worth(id, room, clear, need);
            if (mine.contains(id)) worth *= MINE;
            if (worth > most) {
                most = worth;
                best = id;
            }
        }
        if (best >= 0) best = underway(best, need);
        target = best;
        // Everything open is taken: two are faster than one in a large room. A puzzle is solved by one.
        if (best < 0 && need.cleared) {
            int help = nearest(id -> uncleared(at(id)) && at(id).discovered() && (at(id).kind() == Kind.NORMAL || at(id).kind() == Kind.MINIBOSS));
            if (help >= 0 && help != own) {
                return new RoleStep("role_clear", "Help in " + name(at(help), "the marked room") + far(help), help, route(help));
            }
        }
        return best < 0 ? null : go(own, at(best), uncleared(at(best)));
    }

    /** Points per second, the way included. */
    private double worth(int id, MapRoom room, boolean clear, Need need) {
        double way = ways.seconds.get(id), left = Math.min(left(room), need.secrets);
        double points = clear ? ROOMS / view.grid.rooms().size() : SECRET * left;
        double work = clear ? work(room) : SEARCH * left;
        double worth = points / (way + work);
        // The way back to a dead end is only for what was left there. The others are passed again.
        if (id == here && (clear || !passed(id))) worth *= STAY;
        if (id == room(target) && (clear || id != here)) worth *= KEEP;
        // The questions of a Quiz take longest to come, so it is opened first.
        if (clear && name(room, "").equals("Quiz")) worth *= 3;
        if (theirs.contains(id)) worth *= TAKEN;
        return worth;
    }

    /** Seconds to clear a room, about. */
    private static double work(MapRoom room) {
        return switch (room.kind()) {
            case PUZZLE -> 30;
            case TRAP -> 20;
            default -> 5 + 5 * room.tiles().size();
        };
    }

    /** Whether an open room lies behind this one, seen from the entrance. */
    private boolean passed(int id) {
        for (int to : ways.steps.keySet()) if (to != id && uncleared(at(to)) && behind(to, id)) return true;
        return false;
    }

    /** The way from the entrance to {@code id} leads through {@code through}. */
    private boolean behind(int id, int through) {
        for (Integer at = id; at != null; at = roots.back.get(at)) if (at == through) return true;
        return false;
    }

    /** What lies on the way comes first: an open room, and the secrets of one that this way leaves for good. */
    private int underway(int to, Need need) {
        if (name(at(to), "").equals("Quiz")) return to;
        var path = new ArrayList<Integer>();
        for (Integer at = ways.back.get(to); at != null; at = ways.back.get(at)) path.addFirst(at);
        for (int id : path) {
            if (!free(id)) continue;
            if (uncleared(at(id)) || need.secrets > 0 && wanted(at(id)) && !behind(to, id)) return id;
        }
        return to;
    }

    /**
     * Who is done goes on, most likely to the nearest open room. Shared out from the shortest way up, so that two players
     * with the mod in one room are not sent to the same one: then the names decide, which both see alike.
     */
    private void expect(int own) {
        theirs.clear();
        var idle = new TreeMap<String, Ways>();
        for (var mate : view.mates) {
            int in = room(mate.tile());
            if (in < 0 || uncleared(at(in)) || at(in).kind() == Kind.BLOOD) continue;
            idle.put(mate.name().isEmpty() ? "~" + idle.size() : mate.name(), in == own ? ways : walk(in, false));
        }
        if (idle.isEmpty()) return;
        if (!uncleared(at(own))) idle.put(view.self, ways);
        var open = new TreeSet<Integer>();
        for (var room : view.grid.rooms()) {
            if (uncleared(room) && view.mates.stream().noneMatch(m -> room(m.tile()) == room.first())) open.add(room.first());
        }
        while (!idle.isEmpty() && !open.isEmpty()) {
            String first = "";
            int to = -1;
            double least = Double.MAX_VALUE;
            for (var player : idle.entrySet()) {
                for (int id : open) {
                    double seconds = player.getValue().seconds.getOrDefault(id, Double.MAX_VALUE);
                    if (seconds >= least) continue;
                    least = seconds;
                    first = player.getKey();
                    to = id;
                }
            }
            if (to < 0) return;
            if (!first.equals(view.self)) theirs.add(to);
            idle.remove(first);
            open.remove(to);
        }
    }

    /** Whether there is anything left here for us. */
    private boolean busy(Set<Integer> group, Need need) {
        return group.stream().anyMatch(id -> ways.steps.containsKey(id) && free(id)
                && (uncleared(at(id)) || need.secrets > 0 && wanted(at(id))));
    }

    private Set<Integer> pick(List<Set<Integer>> groups, int own, Need need) {
        Comparator<Set<Integer>> order = Comparator.comparing(g -> g.contains(own) ? 0 : 1);
        // A branch that somebody is in already is the last choice.
        order = order.thenComparing(g -> view.mates.stream().anyMatch(m -> g.contains(room(m.tile()))));
        Comparator<Set<Integer>> size = Comparator.comparingInt(this::squares);
        if (need.role == SpeedrunRole.BIG) order = order.thenComparing(size.reversed());
        if (need.role == SpeedrunRole.SMALL) order = order.thenComparing(size);
        order = order.thenComparing(g -> g.stream().mapToInt(id -> ways.steps.getOrDefault(id, 99)).min().orElse(99))
                .thenComparing(g -> g.stream().mapToInt(id -> id).min().orElse(99));
        return groups.stream().filter(g -> g.stream().anyMatch(id -> ways.steps.containsKey(id) && uncleared(at(id)) && free(id)))
                .min(order).orElse(null);
    }

    private int squares(Set<Integer> group) {
        return group.stream().map(this::at).filter(RolePlanner::uncleared).mapToInt(r -> r.tiles().size()).sum();
    }

    // ---- Words

    private RoleStep go(int own, MapRoom room, boolean clear) {
        int id = room.first();
        String step = clear ? "role_clear" : "role_secrets";
        if (!clear && known(room)) {
            int left = (int) left(room);
            return new RoleStep(step, left + (left == 1 ? " secret in " : " secrets in ")
                    + name(room, id == own ? "this room" : "the marked room") + far(id), id, route(id));
        }
        if (!clear) return new RoleStep(step, "Secrets in " + name(room, id == own ? "this room" : "the marked room") + far(id), id, route(id));
        if (id != own) return new RoleStep(step, "Go to " + name(room, switch (room.kind()) {
            case PUZZLE -> "the puzzle";
            case TRAP -> "the trap";
            case MINIBOSS -> "the miniboss";
            default -> room.discovered() ? "the marked room" : "the next room";
        }) + far(id), id, route(id));
        return new RoleStep(step, switch (room.kind()) {
            case PUZZLE -> "Solve " + name(room, "this puzzle");
            case TRAP -> "Get through the trap";
            default -> "Clear " + name(room, "this room");
        }, id, List.of());
    }

    private String far(int id) {
        int steps = ways.steps.getOrDefault(id, 0);
        return steps < 2 ? "" : " · " + steps + " doors";
    }

    private String name(MapRoom room, String otherwise) {
        String name = RoomDone.name(room, view.names);
        return name.isEmpty() ? otherwise : name;
    }
}
