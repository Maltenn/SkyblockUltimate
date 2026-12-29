package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import java.util.*;

/**
 * Five players clear a made-up dungeon, second by second. Rooms, puzzles and secrets are drawn at random in the shares of a
 * real floor. Everybody sees only what the map shows: closed rooms, checks, where the others stand.
 */
final class TeamSim {
    /** Where a player goes next, null for nowhere. */
    interface Way {
        RoleStep next(RolePlanner.View view, RolePlanner.Need need, long millis);
    }

    record Result(int cleared, int done) {}

    private static final class Place {
        List<Integer> squares;
        Kind kind;
        double work, search;
        int secrets, found;
        boolean seen, cleared, named;
    }

    private static final class Player {
        Way way;
        SpeedrunRole role;
        int at, next = -1;
        double left;
        final Map<Integer, String> names = new HashMap<>();
        final Map<Integer, MapSecrets.Count> counts = new HashMap<>();
    }

    private final Random random;
    private final Map<Integer, Place> places = new TreeMap<>();
    private final Map<Integer, Edge> edges = new TreeMap<>();
    private final Map<Integer, List<Integer>> doors = new HashMap<>();
    private final List<Player> team = new ArrayList<>();
    private int need;

    TeamSim(long seed, List<Way> ways) {
        random = new Random(seed);
        build();
        var roles = List.of(SpeedrunRole.NEAR, SpeedrunRole.BIG, SpeedrunRole.SMALL, SpeedrunRole.NEAR, SpeedrunRole.NEAR);
        int start = places.values().stream().filter(p -> p.kind == Kind.ENTRANCE).findFirst().orElseThrow().squares.getFirst();
        for (int i = 0; i < ways.size(); i++) {
            var player = new Player();
            player.way = ways.get(i);
            player.role = roles.get(i);
            player.at = start;
            team.add(player);
        }
    }

    private void build() {
        var free = new TreeSet<Integer>();
        for (int i = 0; i < 36; i++) free.add(i);
        int start = random.nextInt(6);
        var order = new ArrayList<>(free);
        Collections.shuffle(order, random);
        order.remove((Integer) start);
        order.addFirst(start);
        var catalog = new ArrayList<>(new HashSet<>(RoomCatalog.CORES.values()));
        catalog.removeIf(r -> !r.type().equals("normal"));
        catalog.sort(Comparator.comparing(RoomCatalog.Room::name));
        for (int at : order) {
            if (!free.remove(at)) continue;
            var place = new Place();
            var squares = new ArrayList<>(List.of(at));
            int size = at == start || random.nextInt(100) < 55 ? 1 : 2 + random.nextInt(3);
            while (squares.size() < size) {
                var next = squares.stream().flatMap(s -> beside(s).stream()).filter(free::contains).sorted().toList();
                if (next.isEmpty()) break;
                int pick = next.get(random.nextInt(next.size()));
                free.remove(pick);
                squares.add(pick);
            }
            Collections.sort(squares);
            place.squares = squares;
            place.kind = at == start ? Kind.ENTRANCE : Kind.NORMAL;
            for (int s : squares) places.put(s, place);
            for (int s : squares) for (int b : beside(s)) if (b > s && squares.contains(b)) edges.put(edge(s, b), Edge.JOIN);
        }
        // Doors make a tree, with a few more as in the game.
        var joined = new HashSet<Place>(List.of(places.get(start)));
        var walls = new ArrayList<int[]>();
        for (int s = 0; s < 36; s++) for (int b : beside(s)) if (b > s && places.get(s) != places.get(b)) walls.add(new int[] {s, b});
        Collections.shuffle(walls, random);
        for (boolean more = true; more;) {
            more = false;
            for (var wall : walls) {
                if (joined.contains(places.get(wall[0])) == joined.contains(places.get(wall[1]))) continue;
                door(wall);
                joined.add(places.get(wall[0]));
                joined.add(places.get(wall[1]));
                more = true;
            }
        }
        for (var wall : walls) if (random.nextInt(100) < 6) door(wall);
        var ends = new ArrayList<Place>();
        for (var p : new LinkedHashSet<>(places.values())) {
            if (p.kind == Kind.NORMAL && p.squares.size() == 1 && doors.get(p.squares.getFirst()).size() == 1) ends.add(p);
        }
        Collections.shuffle(ends, random);
        var special = List.of(Kind.PUZZLE, Kind.PUZZLE, Kind.PUZZLE, Kind.TRAP, Kind.MINIBOSS);
        for (int i = 0; i < Math.min(ends.size(), special.size()); i++) ends.get(i).kind = special.get(i);
        for (var p : new LinkedHashSet<>(places.values())) {
            double luck = .6 + random.nextDouble() * .8;
            p.work = luck * switch (p.kind) {
                case PUZZLE -> 30;
                case TRAP -> 20;
                default -> 5 + 5 * p.squares.size();
            };
            if (p.kind == Kind.NORMAL) {
                var like = catalog.stream().filter(r -> r.size() == p.squares.size()).toList();
                p.secrets = like.get(random.nextInt(like.size())).secrets();
                need += p.secrets;
            }
        }
        var first = places.get(start);
        first.seen = first.cleared = true;
        first.work = 0;
    }

    private void door(int[] wall) {
        edges.put(edge(wall[0], wall[1]), Edge.NORMAL);
        int a = places.get(wall[0]).squares.getFirst(), b = places.get(wall[1]).squares.getFirst();
        doors.computeIfAbsent(a, k -> new ArrayList<>()).add(b);
        doors.computeIfAbsent(b, k -> new ArrayList<>()).add(a);
    }

    private static List<Integer> beside(int s) {
        var out = new ArrayList<Integer>();
        if (s % 6 > 0) out.add(s - 1);
        if (s % 6 < 5) out.add(s + 1);
        if (s > 5) out.add(s - 6);
        if (s < 30) out.add(s + 6);
        return out;
    }

    private static int edge(int a, int b) { return Math.min(a, b) * 2 + (Math.abs(a - b) == 1 ? 0 : 1); }

    private MapDecoder map() {
        var tiles = new HashMap<Integer, MapRoom>();
        var rooms = new ArrayList<MapRoom>();
        for (var entry : places.entrySet()) {
            var p = entry.getValue();
            if (tiles.containsKey(entry.getKey())) continue;
            if (p.seen) {
                var state = !p.cleared ? State.DISCOVERED : p.kind == Kind.ENTRANCE ? State.DISCOVERED
                        : p.found >= p.secrets ? State.GREEN : State.WHITE;
                var room = new MapRoom(p.squares, p.kind, state, "");
                rooms.add(room);
                for (int s : p.squares) tiles.put(s, room);
            }
        }
        var shown = new HashMap<Integer, Edge>();
        for (var e : edges.entrySet()) {
            int a = e.getKey() / 2, b = a + (e.getKey() % 2 == 1 ? 6 : 1);
            var pa = places.get(a);
            var pb = places.get(b);
            if (!pa.seen && !pb.seen) continue;
            shown.put(e.getKey(), e.getValue());
            for (int s : List.of(a, b)) {
                if (places.get(s).seen || tiles.containsKey(s)) continue;
                var room = new MapRoom(List.of(s), Kind.UNOPENED, State.UNOPENED, "");
                rooms.add(room);
                tiles.put(s, room);
            }
        }
        return new MapDecoder(rooms, tiles, shown);
    }

    /** Seconds until every room was cleared, and until the secrets were enough too. */
    Result run(double share) {
        int goal = (int) Math.ceil(need * share), cleared = 0;
        for (int second = 1; second < 3000; second++) {
            var grid = map();
            int found = new HashSet<>(places.values()).stream().mapToInt(p -> p.found).sum();
            boolean all = places.values().stream().allMatch(p -> p.cleared);
            if (all && cleared == 0) cleared = second;
            if (all && found >= goal) return new Result(cleared, second);
            var marks = new ArrayList<MapMarks.Player>();
            for (int i = 0; i < team.size(); i++) marks.add(new MapMarks.Player(team.get(i).at, "Player" + i, null));
            for (int i = 0; i < team.size(); i++) {
                var me = team.get(i);
                var here = places.get(me.at);
                if (here.kind == Kind.NORMAL) me.counts.put(here.squares.getFirst(), new MapSecrets.Count(here.found, here.secrets));
                if (me.next >= 0) {
                    if (--me.left > 0) continue;
                    me.at = places.get(me.next).squares.getFirst();
                    places.get(me.at).seen = true;
                    me.next = -1;
                    continue;
                }
                var mates = new ArrayList<>(marks);
                mates.remove(i);
                var step = me.way.next(new RolePlanner.View(grid, mates, me.at, me.names, Map.copyOf(me.counts), "Player" + i),
                        new RolePlanner.Need(me.role, false, "", 60_000, true, Math.max(0, goal - found), false), second * 1000L);
                if (step == null) continue;
                if (!step.route().isEmpty()) {
                    int door = step.route().getFirst(), a = places.get(door / 2).squares.getFirst(),
                            b = places.get(door / 2 + (door % 2 == 1 ? 6 : 1)).squares.getFirst();
                    me.next = a == me.at ? b : a;
                    me.left = 1.5 * (here.squares.size() + places.get(me.next).squares.size());
                } else if (!here.cleared) {
                    here.work--;
                    if (here.work <= 0) here.cleared = true;
                } else if (here.found < here.secrets) {
                    here.search++;
                    if (here.search >= 5) {
                        here.search = 0;
                        here.found++;
                    }
                }
            }
        }
        return new Result(cleared == 0 ? 3000 : cleared, 3000);
    }

    /** Somebody without the mod: the nearest open room nobody is in, then its secrets most of the time. */
    static Way human(long seed) {
        var random = new Random(seed);
        return new Way() {
            private int target = -1, taking = -1;
            private final Set<Integer> looked = new HashSet<>();

            @Override public RoleStep next(RolePlanner.View view, RolePlanner.Need need, long millis) {
                var tiles = view.grid().tiles();
                int own = tiles.get(view.own()).first();
                var here = tiles.get(own);
                if (open(here)) return new RoleStep("", "", own, List.of());
                if (here.state() == State.WHITE && (taking == own || looked.add(own) && random.nextInt(100) < 65)) {
                    taking = own;
                    return new RoleStep("", "", own, List.of());
                }
                taking = -1;
                var from = new HashMap<Integer, Integer>();
                var back = new HashMap<Integer, Integer>();
                var queue = new ArrayDeque<Integer>(List.of(own));
                var order = new ArrayList<Integer>();
                back.put(own, -1);
                while (!queue.isEmpty()) {
                    int at = queue.remove();
                    order.add(at);
                    for (var e : new TreeMap<>(view.grid().edges()).entrySet()) {
                        if (e.getValue() == Edge.JOIN) continue;
                        int a = tiles.get(e.getKey() / 2).first(), b = tiles.get(e.getKey() / 2 + (e.getKey() % 2 == 1 ? 6 : 1)).first();
                        int to = a == at ? b : b == at ? a : -1;
                        if (to < 0 || back.containsKey(to)) continue;
                        back.put(to, at);
                        from.put(to, e.getKey());
                        queue.add(to);
                    }
                }
                int goal = -1;
                for (int pass = 0; pass < 2 && goal < 0; pass++) {
                    for (int id : order) {
                        var room = tiles.get(id);
                        boolean fits = pass == 0 ? open(room) : room.state() == State.WHITE;
                        if (id == own && pass == 0 || !fits || view.mates().stream().anyMatch(m -> tiles.containsKey(m.tile())
                                && tiles.get(m.tile()).first() == id)) continue;
                        if (goal < 0 || id == target) goal = id;
                    }
                }
                target = goal;
                if (goal < 0) return null;
                if (tiles.get(goal).state() == State.WHITE) looked.remove(goal);
                if (goal == own) return null;
                int at = goal;
                while (back.get(at) != own) at = back.get(at);
                return new RoleStep("", "", goal, List.of(from.get(at)));
            }

            private boolean open(MapRoom room) {
                return (room.state() == State.UNOPENED || room.state() == State.DISCOVERED) && room.kind() != Kind.ENTRANCE;
            }
        };
    }
}
