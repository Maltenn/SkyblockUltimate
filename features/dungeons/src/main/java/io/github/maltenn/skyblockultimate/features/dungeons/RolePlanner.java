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

    /** What {@link DungeonMap} knows now. {@code own} is -1 between rooms. */
    record View(MapDecoder grid, List<MapMarks.Player> mates, int own, Map<Integer, String> names) {
        static final ValueKey<View> KEY = ValueKey.of("dungeons.map_view", View.class);
    }

    /**
     * @param key the team can open the next door
     * @param doorman a living teammate who opens the doors, empty for none
     * @param camping milliseconds since Blood opened, -1 before
     * @param cleared the Watcher let everyone go
     * @param secrets more secrets still raise the score
     * @param enough the score is reached
     */
    record Need(SpeedrunRole role, boolean key, String doorman, long camping, boolean cleared, boolean secrets, boolean enough) {}

    private record Link(int edge, int to, boolean open) {}
    private record Ways(Map<Integer, Integer> steps, Map<Integer, Link> from, Map<Integer, Integer> back) {}

    private final Set<Integer> given = new HashSet<>();
    private final Map<Integer, Long> leaving = new HashMap<>();
    private int branch = -1, target = -1, here = -1;
    /** The room whose secrets the player was last asked to take while standing in it. */
    private int asked = -1;
    private View view;
    private Map<Integer, List<Link>> links;
    private Ways ways;

    void reset() {
        given.clear();
        leaving.clear();
        branch = target = here = asked = -1;
    }

    /** Null when the role asks for nothing the map can show. */
    RoleStep next(View now, Need need, long time) {
        view = now;
        int own = room(now.own);
        if (own < 0) return null;
        links = links();
        ways = walk(own, false);
        watch(own, time);
        var step = choose(own, need);
        // Nobody else may be at Blood, and it opens the boss.
        if (step == null && need.camping >= 0 && !need.cleared) step = toBlood(own);
        asked = step != null && step.id().equals("role_secrets") && step.tile() == own ? own : -1;
        return step;
    }

    private RoleStep choose(int own, Need need) {
        if (need.enough && !need.cleared && need.role != SpeedrunRole.CAMP) return toBlood(own);
        if (need.enough) return null;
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
        var out = new Ways(new HashMap<>(), new HashMap<>(), new HashMap<>());
        out.steps.put(from, 0);
        var queue = new ArrayDeque<Integer>(List.of(from));
        while (!queue.isEmpty()) {
            int at = queue.remove();
            for (var link : links.getOrDefault(at, List.of())) {
                if (!link.open && !locked || out.steps.containsKey(link.to)) continue;
                out.steps.put(link.to, out.steps.get(at) + 1);
                out.from.put(link.to, link);
                out.back.put(link.to, at);
                queue.add(link.to);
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
        given.remove(own);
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
        if (need.camping < BEFORE_CAMP && need.secrets) {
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
        String name = name(room, "");
        return RoomCatalog.CORES.values().stream().noneMatch(r -> r.secrets() == 0 && r.name().equals(name));
    }

    private boolean free(int id) {
        return id == here || view.mates.stream().noneMatch(m -> room(m.tile()) == id);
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
            if (ways.steps.containsKey(first.first()) && first.discovered() && need.secrets
                    && (uncleared(first) && first.first() == own || wanted(first))) return go(own, first, uncleared(first));
        }
        var groups = branches(main);
        Set<Integer> mine = groups.stream().filter(g -> g.contains(room(branch)) && busy(g, need)).findFirst().orElse(null);
        if (mine == null) mine = pick(groups, own, need);
        if (mine != null) {
            var group = mine;
            branch = group.stream().filter(ways.steps::containsKey).min(Comparator.comparingInt(ways.steps::get)).orElse(-1);
            // First to its end, then the secrets on the way back.
            int next = keep(id -> group.contains(id) && uncleared(at(id)) && free(id));
            if (next >= 0) return go(own, at(next), true);
            if (need.secrets) {
                next = wanted(at(own)) && group.contains(own) ? own : group.stream()
                        .filter(id -> ways.steps.containsKey(id) && wanted(at(id)) && free(id))
                        .max(Comparator.<Integer>comparingInt(id -> depth(id, main)).thenComparing(Comparator.reverseOrder())).orElse(-1);
                if (next >= 0) return go(own, at(next), false);
            }
        }
        branch = -1;
        int next = keep(id -> uncleared(at(id)) && free(id));
        if (next >= 0) return go(own, at(next), true);
        if (!need.secrets) return null;
        next = nearest(id -> wanted(at(id)) && free(id));
        return next < 0 ? null : go(own, at(next), false);
    }

    /** Whether there is anything left here for us. */
    private boolean busy(Set<Integer> group, Need need) {
        return group.stream().anyMatch(id -> ways.steps.containsKey(id) && free(id)
                && (uncleared(at(id)) || need.secrets && wanted(at(id))));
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

    /** Doors between this room and the main path. */
    private int depth(int id, List<Integer> main) {
        var from = walk(id, true);
        return main.stream().mapToInt(m -> from.steps.getOrDefault(m, 0)).min().orElse(0);
    }

    /** The room chosen last while it still fits, so the line does not jump between two that are as near. */
    private int keep(Predicate<Integer> fits) {
        if (fits.test(here)) return target = here;
        int last = room(target);
        if (last < 0 || !ways.steps.containsKey(last) || !fits.test(last)) last = quizFirst(fits);
        return target = last;
    }

    /** The questions of a Quiz take longest to come, so it is opened first. */
    private int quizFirst(Predicate<Integer> fits) {
        int quiz = nearest(id -> fits.test(id) && name(at(id), "").equals("Quiz"));
        return quiz >= 0 ? quiz : nearest(fits);
    }

    // ---- Words

    private RoleStep go(int own, MapRoom room, boolean clear) {
        int id = room.first();
        String step = clear ? "role_clear" : "role_secrets";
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
