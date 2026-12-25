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
    private ValuePublisher<String> server, layout;

    @BeforeEach
    void open(@TempDir Path dir) {
        thread.bindToCurrentThread();
        file = dir.resolve("w.json");
        store = new WaypointStore(thread, file, Runnable::run, problem -> fail(problem));
        var values = new ValueRegistry(thread);
        store.follow(values);
        values.publish(SkyblockValues.ISLAND).set("mineshaft");
        server = values.publish(SkyblockValues.SERVER);
        layout = values.publish(SkyblockValues.MINESHAFT_LAYOUT);
    }

    private void enter(String id, String code) {
        layout.clear();
        server.set(id);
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
        enter("m1A", "JASP_1");
        store.put("mineshaft", at("gem 1", 1));
        assertTrue(store.append("mineshaft", List.of(at("gem 2", 2))));
        store.put("hub", at("Bank", 9));
        enter("m2B", "PERI_C");
        assertEquals(List.of(), here());
        assertEquals(List.of(at("Bank", 9)), store.savedOn("hub"));
        store.put("mineshaft", at("gem 1", 7));
        int[] told = {0};
        store.onChange(() -> told[0]++);
        enter("m3C", "JASP_1");
        assertEquals(1, told[0]);
        assertEquals(List.of(at("gem 1", 1), at("gem 2", 2)), here());
        assertFalse(store.append("mineshaft", List.of(at("GEM 2", 3))));
        assertTrue(store.remove("mineshaft", "gem 1"));
        assertFalse(store.remove("mineshaft", "gem 1"));
        store.flush();
        var again = new WaypointStore(thread, file, Runnable::run, problem -> fail(problem));
        again.load();
        assertEquals(store.toJson(), again.toJson());
    }

    @Test
    void placesFromBeforeLayoutsStayUntilTheyAreSetAgain() {
        store.put("mineshaft", at("gem 1", 1));
        store.put("mineshaft", at("gem 2", 2));
        enter("m1A", "JASP_1");
        var red = new Waypoint("gem 1", 1, 5, 0, 0xFFFF0000);
        store.put("mineshaft", red);
        assertEquals(List.of(red, at("gem 2", 2)), here());
        store.put("mineshaft", at("gem 2", 20));
        assertEquals(List.of(at("gem 2", 20), red), here());
        enter("m2B", "OPAL_1");
        assertEquals(List.of(red), here());
        assertTrue(store.remove("mineshaft", "gem 1"));
        assertEquals(List.of(), here());
    }
}
