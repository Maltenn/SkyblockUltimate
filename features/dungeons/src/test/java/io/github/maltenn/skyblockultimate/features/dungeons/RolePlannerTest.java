package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

/**
 * <pre>
 *  0 start - 1 hall - 2 fairy W 3 gate R 4 blood
 *            |        |         |
 *            7 a      8 side    9 deep
 *            |                  |
 *           13 puzzle          15 trap - 16 end (1x2 with 17)
 * </pre>
 */
class RolePlannerTest {
    private final Map<Integer, MapRoom> tiles = new HashMap<>();
    private final Map<Integer, Edge> edges = new HashMap<>();
    private final Map<Integer, String> names = new HashMap<>();
    private final List<MapMarks.Player> mates = new ArrayList<>();
    private final Map<Integer, MapSecrets.Count> found = new HashMap<>();
    private final RolePlanner planner = new RolePlanner();
    private boolean waiting, alone, key, cleared, secrets = true, enough;
    private String doorman = "";
    private long camping = -1, now;

    RolePlannerTest() {
        room(Kind.ENTRANCE, State.DISCOVERED, 0);
        room(Kind.NORMAL, State.DISCOVERED, 1);
        room(Kind.FAIRY, State.DISCOVERED, 2);
        room(Kind.UNOPENED, State.UNOPENED, 3);
        room(Kind.UNOPENED, State.UNOPENED, 7);
        room(Kind.UNOPENED, State.UNOPENED, 8);
        edges.put(0, Edge.NORMAL);
        edges.put(2, Edge.NORMAL);
        edges.put(4, Edge.WITHER);
        edges.put(3, Edge.NORMAL);
        edges.put(5, Edge.NORMAL);
    }

    private void room(Kind kind, State state, int... squares) {
        var room = new MapRoom(Arrays.stream(squares).boxed().toList(), kind, state, "");
        for (int tile : squares) tiles.put(tile, room);
    }

    private void open() {
        room(Kind.NORMAL, State.DISCOVERED, 3);
        room(Kind.BLOOD, State.DISCOVERED, 4);
        room(Kind.NORMAL, State.DISCOVERED, 7);
        room(Kind.PUZZLE, State.DISCOVERED, 13);
        room(Kind.NORMAL, State.DISCOVERED, 9);
        room(Kind.TRAP, State.DISCOVERED, 15);
        room(Kind.NORMAL, State.DISCOVERED, 16, 17);
        edges.put(6, Edge.BLOOD);
        edges.put(7, Edge.NORMAL);
        edges.put(15, Edge.NORMAL);
        edges.put(19, Edge.NORMAL);
        edges.put(30, Edge.NORMAL);
        edges.put(32, Edge.JOIN);
        camping = 60_000;
    }

    private String at(SpeedrunRole role, int own) {
        now += 1000;
        var step = step(role, own);
        return step == null ? "" : step.text();
    }

    private RoleStep step(SpeedrunRole role, int own) {
        var rooms = new ArrayList<>(new LinkedHashSet<>(new TreeMap<>(tiles).values()));
        var grid = new MapDecoder(rooms, Map.copyOf(tiles), Map.copyOf(edges));
        return planner.next(new RolePlanner.View(grid, List.copyOf(mates), own, Map.copyOf(names), Map.copyOf(found), "Me"),
                new RolePlanner.Need(role, key, doorman, camping, cleared, secrets ? 99 : 0, enough, waiting, alone), now);
    }

    private void done(State state, int... squares) {
        for (int tile : squares) {
            var old = tiles.get(tile);
            var next = new MapRoom(old.tiles(), old.kind(), state, old.puzzle());
            for (int t : old.tiles()) tiles.put(t, next);
        }
    }

    @Test void rushesFromKeyRoomToKeyRoom() {
        // The fairy room at the door drops no key, so nothing is said about it.
        assertEquals("", at(SpeedrunRole.RUSH, 0));
        key = true;
        var step = step(SpeedrunRole.RUSH, 0);
        assertEquals("Open the Wither door", step.text());
        assertEquals(List.of(0, 2, 4), step.route());

        room(Kind.NORMAL, State.DISCOVERED, 3);
        room(Kind.UNOPENED, State.UNOPENED, 4);
        edges.put(6, Edge.BLOOD);
        key = false;
        assertEquals("Go to the key room · 3 doors", at(SpeedrunRole.RUSH, 0));
        assertEquals("Clear this room for the key", at(SpeedrunRole.RUSH, 3));
        names.put(3, "Market");
        assertEquals("Clear Market for the key", at(SpeedrunRole.RUSH, 3));
        done(State.WHITE, 3);
        assertEquals("", at(SpeedrunRole.RUSH, 3));
        key = true;
        assertEquals("Open the Blood door", at(SpeedrunRole.RUSH, 3));
    }

    @Test void looksForADoorNobodyHasSeen() {
        edges.remove(4);
        assertEquals("Look for the Wither door", at(SpeedrunRole.RUSH, 0));
    }

    @Test void leapsToWhoeverOpensTheDoors() {
        doorman = "Friend1";
        key = true;
        mates.add(new MapMarks.Player(2, "Friend1", DungeonClass.HEALER));
        assertEquals("Leap to Friend1", at(SpeedrunRole.CAMP, 1));
        assertEquals("", at(SpeedrunRole.CAMP, 2));
        // Nobody knows which arrow is whose: no leap to somebody who may stand beside us.
        mates.set(0, new MapMarks.Player(2, "", null));
        assertEquals("", at(SpeedrunRole.CAMP, 2));
        key = false;
        assertEquals("Wait at the Wither door", at(SpeedrunRole.DOOR, 1));
        key = true;
        assertEquals("Open the Wither door", at(SpeedrunRole.DOOR, 1));
    }

    @Test void holdsBloodAfterAFewSecrets() {
        open();
        done(State.WHITE, 3);
        camping = 2000;
        assertEquals("Secrets here · 8s", at(SpeedrunRole.CAMP, 3));
        camping = RolePlanner.BEFORE_CAMP;
        var step = step(SpeedrunRole.CAMP, 3);
        assertEquals("Hold Blood", step.text());
        assertEquals(List.of(6), step.route());
        assertEquals("", at(SpeedrunRole.CAMP, 4));
        cleared = true;
        assertEquals("Go to the marked room · 2 doors", at(SpeedrunRole.CAMP, 4), "takes a branch then");
    }

    @Test void takesTheBiggestOrTheSmallestBranch() {
        open();
        done(State.GREEN, 1, 3);
        assertEquals("Go to the marked room · 2 doors", at(SpeedrunRole.BIG, 2));
        assertEquals(9, step(SpeedrunRole.BIG, 2).tile());
        planner.reset();
        assertEquals("Go to the next room", at(SpeedrunRole.SMALL, 2));
        assertEquals(8, step(SpeedrunRole.SMALL, 2).tile());
    }

    @Test void clearsToTheEndAndTakesSecretsBack() {
        open();
        done(State.GREEN, 1, 3);
        assertEquals("Clear this room", at(SpeedrunRole.BIG, 9));
        done(State.WHITE, 9);
        assertEquals("Go to the trap", at(SpeedrunRole.BIG, 9));
        assertEquals("Get through the trap", at(SpeedrunRole.BIG, 15));
        done(State.WHITE, 15);
        assertEquals(16, step(SpeedrunRole.BIG, 15).tile());
        done(State.WHITE, 16);
        assertEquals("Secrets in this room", at(SpeedrunRole.BIG, 17));
        done(State.GREEN, 16);
        assertEquals("Secrets in the marked room · 2 doors", at(SpeedrunRole.BIG, 17));
        assertEquals(List.of(30, 19), step(SpeedrunRole.BIG, 17).route());
        done(State.GREEN, 9);
        assertEquals("Go to the marked room · 6 doors", at(SpeedrunRole.BIG, 17), "the bigger of the two left");
    }

    @Test void staysOutOfABranchThatIsTaken() {
        open();
        done(State.GREEN, 1, 3);
        mates.add(new MapMarks.Player(15, "Friend1", DungeonClass.ARCHER));
        assertEquals(7, step(SpeedrunRole.BIG, 2).tile());
    }

    @Test void aSkippedRoomIsLeftAlone() {
        open();
        done(State.GREEN, 1, 3, 7, 13, 15, 16);
        tiles.remove(8);
        edges.remove(5);
        done(State.WHITE, 9);
        assertEquals("Secrets in this room", at(SpeedrunRole.NEAR, 9));
        assertEquals("Secrets in the marked room", at(SpeedrunRole.NEAR, 3));
        now += RolePlanner.GIVEN_UP;
        assertEquals("Go to Blood", at(SpeedrunRole.NEAR, 3));
        assertEquals("Secrets in this room", at(SpeedrunRole.NEAR, 9), "until the player comes back");
    }

    /** Clearing a branch takes minutes. Its first rooms are not skipped, they come later. */
    @Test void aLongBranchStillGetsItsSecrets() {
        open();
        done(State.GREEN, 1, 3);
        assertEquals("Clear this room", at(SpeedrunRole.BIG, 9));
        done(State.WHITE, 9);
        assertEquals("Get through the trap", at(SpeedrunRole.BIG, 15));
        now += 60_000;
        done(State.WHITE, 15);
        assertEquals("Clear this room", at(SpeedrunRole.BIG, 16));
        now += 60_000;
        done(State.GREEN, 16);
        assertEquals("Secrets in the marked room · 2 doors", at(SpeedrunRole.BIG, 16));
        assertEquals(9, step(SpeedrunRole.BIG, 16).tile());
    }

    /** Alone, the rooms on the way to Blood are nobody else's. */
    @Test void aRushSkipsNoSecrets() {
        room(Kind.NORMAL, State.WHITE, 1);
        room(Kind.NORMAL, State.WHITE, 3);
        at(SpeedrunRole.RUSH, 1);
        at(SpeedrunRole.RUSH, 3);
        now += 60_000;
        at(SpeedrunRole.RUSH, 3);
        open();
        for (int tile : List.of(3, 7, 8, 9, 13, 15, 16)) done(State.GREEN, tile);
        assertEquals("Secrets in the marked room · 2 doors", at(SpeedrunRole.RUSH, 3));
        assertEquals(1, step(SpeedrunRole.RUSH, 3).tile());
    }

    @Test void whoHasNothingLeftGoesToBlood() {
        open();
        for (int tile : List.of(1, 3, 7, 8, 9, 13, 15, 16)) done(State.GREEN, tile);
        done(State.FAILED, 13);
        assertEquals("Go to Blood", at(SpeedrunRole.RUSH, 1));
        assertEquals("", at(SpeedrunRole.RUSH, 4), "already there");
        cleared = true;
        assertEquals("", at(SpeedrunRole.RUSH, 1));
        cleared = false;
        camping = -1;
        assertEquals("", at(SpeedrunRole.BIG, 1), "Blood is still shut");
    }

    @Test void secretsEndWithTheScore() {
        open();
        for (int tile : List.of(1, 3, 7, 8, 9, 13, 15, 16)) done(State.WHITE, tile);
        assertNotEquals("", at(SpeedrunRole.NEAR, 2));
        secrets = false;
        assertEquals("Go to Blood", at(SpeedrunRole.NEAR, 2), "nothing else is left");
        enough = true;
        assertEquals("Go to Blood", at(SpeedrunRole.NEAR, 2));
        cleared = true;
        assertEquals("", at(SpeedrunRole.NEAR, 2));
    }

    @Test void quizComesFirst() {
        open();
        done(State.GREEN, 1, 3);
        names.put(13, "Quiz");
        assertEquals("Go to Quiz · 2 doors", at(SpeedrunRole.NEAR, 1));
    }

    @Test void firstRoomThenTheSmallBranch() {
        open();
        done(State.WHITE, 1);
        assertEquals("Secrets in this room", at(SpeedrunRole.SMALL, 1));
        done(State.GREEN, 1);
        assertEquals(8, step(SpeedrunRole.SMALL, 1).tile());
    }

    @Test void nothingBetweenRooms() {
        assertNull(step(SpeedrunRole.RUSH, -1));
    }

    @Test void everythingDoneIsNoStep() {
        open();
        cleared = true;
        for (int tile : List.of(1, 3, 7, 8, 9, 13, 15, 16)) done(State.GREEN, tile);
        for (var role : SpeedrunRole.values()) {
            if (role != SpeedrunRole.CAMP) assertEquals("", at(role, 2), role.id);
        }
    }

    @Test void aFailedPuzzleIsNotTriedAgain() {
        open();
        cleared = true;
        for (int tile : List.of(1, 3, 7, 8, 9, 15, 16)) done(State.GREEN, tile);
        assertEquals("Go to the puzzle · 2 doors", at(SpeedrunRole.NEAR, 1));
        assertEquals("Solve this puzzle", at(SpeedrunRole.NEAR, 13));
        done(State.FAILED, 13);
        assertEquals("", at(SpeedrunRole.NEAR, 13));
    }

    @Test void theLastRoomIsLeftToWhoeverIsInIt() {
        open();
        for (int tile : List.of(1, 3, 7, 9, 13, 15, 16)) done(State.GREEN, tile);
        mates.add(new MapMarks.Player(8, "Friend1", DungeonClass.TANK));
        assertEquals("Go to Blood", at(SpeedrunRole.NEAR, 2));
        cleared = true;
        assertEquals("", at(SpeedrunRole.NEAR, 2));
        // Beside each other in it, both clear it.
        done(State.DISCOVERED, 8);
        room(Kind.NORMAL, State.DISCOVERED, 8);
        assertEquals("Clear this room", at(SpeedrunRole.NEAR, 8));
        mates.set(0, new MapMarks.Player(-1, "Friend1", DungeonClass.TANK));
        assertEquals(8, step(SpeedrunRole.NEAR, 2).tile(), "a teammate between two rooms is in neither");
    }

    @Test void theChosenRoomStaysWhileWalkingToIt() {
        open();
        done(State.GREEN, 1, 3);
        assertEquals(9, step(SpeedrunRole.BIG, 2).tile());
        // From the hall the puzzle side is nearer, but the way was already chosen.
        assertEquals(9, step(SpeedrunRole.BIG, 1).tile());
        planner.reset();
        mates.add(new MapMarks.Player(9, "Friend1", DungeonClass.ARCHER));
        assertEquals(7, step(SpeedrunRole.BIG, 1).tile(), "a new run chooses again");
    }

    @Test void aLockedDoorIsNeverWalkedThrough() {
        // Only rooms behind the Wither door are left.
        done(State.GREEN, 1);
        tiles.remove(7);
        tiles.remove(8);
        edges.remove(3);
        edges.remove(5);
        assertEquals("", at(SpeedrunRole.NEAR, 2));
        // Somebody went through: the map still has the old colour there.
        room(Kind.NORMAL, State.DISCOVERED, 3);
        assertEquals("Go to the marked room", at(SpeedrunRole.NEAR, 2));
    }

    @Test void anUnfinishedPictureOfTheMap() {
        tiles.clear();
        edges.clear();
        for (var role : SpeedrunRole.values()) assertEquals("", at(role, 0), role.id);
        // The entrance has scrolled in, nothing else.
        room(Kind.ENTRANCE, State.DISCOVERED, 0);
        for (var role : SpeedrunRole.values()) assertEquals("", at(role, 0), role.id);
        // A room without the entrance: joined late, or the first picture after a warp.
        tiles.clear();
        room(Kind.NORMAL, State.DISCOVERED, 7);
        room(Kind.PUZZLE, State.DISCOVERED, 13);
        edges.put(15, Edge.NORMAL);
        assertEquals("Clear this room", at(SpeedrunRole.SMALL, 7));
        camping = 0;
        assertEquals("", at(SpeedrunRole.CAMP, 7), "Blood is not on the map");
        enough = true;
        assertEquals("", at(SpeedrunRole.NEAR, 7));
    }

    @Test void aRoomWithoutSecretsIsNotSearched() {
        var none = RoomCatalog.CORES.values().stream().filter(r -> r.secrets() == 0).findFirst().orElseThrow().name();
        open();
        cleared = true;
        for (int tile : List.of(1, 3, 7, 8, 13, 15, 16)) done(State.GREEN, tile);
        done(State.WHITE, 9);
        names.put(9, none);
        assertEquals("", at(SpeedrunRole.NEAR, 3));
        names.clear();
        assertEquals("Secrets in the marked room", at(SpeedrunRole.NEAR, 3));
    }

    /** Marc's F5 run of 2026-12-29: nothing was said for 224 s while the mobs stood in Blood. */
    @Test void theMobsInBloodCallThePlayerBack() {
        open();
        alone = waiting = true;
        var step = step(SpeedrunRole.RUSH, 7);
        assertEquals("Kill the mobs in Blood", step.text());
        assertEquals(4, step.tile());
        assertEquals("", at(SpeedrunRole.RUSH, 4), "the Blood card counts them there");
        alone = false;
        assertEquals("Kill the mobs in Blood", at(SpeedrunRole.CAMP, 7));
        mates.add(new MapMarks.Player(4, "Friend1", DungeonClass.MAGE));
        assertNotEquals("Kill the mobs in Blood", at(SpeedrunRole.CAMP, 7), "somebody is there");
    }

    /** The same run: 208 s with the key in hand, looking for one more secret. */
    @Test void aloneARoomIsFinishedBeforeTheNextDoorButNotForever() {
        alone = key = true;
        done(State.WHITE, 1);
        found.put(1, new MapSecrets.Count(2, 3));
        assertEquals("1 secret in this room", at(SpeedrunRole.RUSH, 1));
        for (int i = 0; i < 61; i++) at(SpeedrunRole.RUSH, 1);
        assertEquals("Open the Wither door", at(SpeedrunRole.RUSH, 1));
        planner.reset();
        alone = false;
        assertEquals("Open the Wither door", at(SpeedrunRole.RUSH, 1), "a party waits for the door");
    }

    @Test void twoInOneRoomAreSentApart() {
        open();
        done(State.GREEN, 1, 3);
        mates.add(new MapMarks.Player(2, "Friend1", null));
        int mine = step(SpeedrunRole.NEAR, 2).tile();
        mates.set(0, new MapMarks.Player(2, "Zoe", null));
        planner.reset();
        assertNotEquals(mine, step(SpeedrunRole.NEAR, 2).tile(), "the names decide who takes which");
    }

    @Test void whoOnlyCrossesTheRoomDoesNotTakeIt() {
        open();
        done(State.GREEN, 1, 3);
        int mine = step(SpeedrunRole.NEAR, 2).tile();
        mates.add(new MapMarks.Player(mine, "Friend1", null));
        assertEquals(mine, step(SpeedrunRole.NEAR, 2).tile());
        now += 3000;
        assertNotEquals(mine, step(SpeedrunRole.NEAR, 2).tile(), "but whoever stays has it");
    }
}
