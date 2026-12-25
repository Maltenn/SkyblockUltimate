package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShaftWaypointsTest {
    private final ClientThread thread = new ClientThread();
    private Path file;
    private WaypointStore store;
    private ValuePublisher<String> layout;

    @BeforeEach
    void open(@TempDir Path dir) {
        thread.bindToCurrentThread();
        file = dir.resolve("w.json");
        store = new WaypointStore(thread, file, Runnable::run, problem -> fail(problem));
        var values = new ValueRegistry(thread);
        store.follow(values);
        layout = values.publish(SkyblockValues.MINESHAFT_LAYOUT);
    }

    private void enter(String code) {
        layout.clear();
        layout.set(code);
    }

    private static Waypoint at(String name, int x) {
        return new Waypoint(name, x, 5, 0, -1);
    }

    private List<Waypoint> here() {
        return store.savedOn("mineshaft");
    }

    @Test
    void eachLayoutHasItsOwnPlacesAndTheySurviveARestart() {
        enter("JASP_1");
        store.put("mineshaft", at("gem 1", 1));
        assertTrue(store.append("mineshaft", List.of(at("gem 2", 2))));
        store.put("hub", at("Bank", 9));
        enter("PERI_C");
        assertEquals(List.of(), here());
        assertEquals(List.of(at("Bank", 9)), store.savedOn("hub"));
        store.put("mineshaft", at("gem 1", 7));
        int[] told = {0};
        store.onChange(() -> told[0]++);
        enter("JASP_1");
        assertEquals(1, told[0]);
        assertEquals(List.of(at("gem 1", 1), at("gem 2", 2)), here());
        assertEquals(List.of(at("gem 1", 7)), store.savedOn("mineshaft/PERI_C"));
        assertFalse(store.append("mineshaft", List.of(at("GEM 2", 3))));
        assertTrue(store.replace("mineshaft", "gem 2", at("gem 3", 3)));
        assertFalse(store.replace("mineshaft", "gem 3", at("gem 1", 3)));
        assertTrue(store.remove("mineshaft", "gem 1"));
        assertFalse(store.remove("mineshaft", "gem 1"));
        layout.clear();
        assertEquals(List.of(), here());
        store.flush();
        var again = new WaypointStore(thread, file, Runnable::run, problem -> fail(problem));
        again.load();
        assertEquals(store.toJson(), again.toJson());
        assertEquals(List.of(at("gem 3", 3)), again.savedOn("mineshaft/JASP_1"));
    }

    @Test
    void placesFromBeforeStayInEveryShaft() {
        store.put("mineshaft", at("gem 1", 1));
        enter("JASP_1");
        var red = new Waypoint("gem 1", 1, 5, 0, 0xFFFF0000);
        store.put("mineshaft", red);
        store.put("mineshaft", at("gem 1", 20));
        assertEquals(List.of(at("gem 1", 20)), here(), "set again, it is this layout's");
        enter("OPAL_1");
        assertEquals(List.of(red), here(), "a new colour stays with the shared place");
    }

    @Test
    void aNameWithAKindStaysWhereEveryKindFindsIt() {
        enter("RUBY_C");
        store.put("mineshaft", at("TOPA_1 1", 1));
        assertTrue(store.append("mineshaft", List.of(at("topa_1 left 2", 2), at("ruby", 3))));
        enter("TOPA_1");
        assertEquals(List.of(at("TOPA_1 1", 1), at("topa_1 left 2", 2)), here());
    }

    @Test
    void theListOfALayoutCanBeCopiedAndReadAgain() {
        var groups = RouteNames.groupsOf(List.of(at("gem", 1)), "mineshaft/TOPA_1");
        var islands = IslandNames.none();
        var own = WaypointCodec.read(WaypointCodec.write(WaypointFormat.SBU, groups, islands), java.util.Optional.empty(), islands);
        var read = assertInstanceOf(WaypointCodec.Read.Ok.class, own, own::toString);
        assertEquals(java.util.Optional.of("mineshaft/TOPA_1"), read.groups().getFirst().island());
        assertEquals("mineshaft", islands.foreign("mineshaft/TOPA_1"), "other mods know the island, not our layouts");
    }
}
