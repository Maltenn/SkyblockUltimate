package io.github.maltenn.skyblockultimate.features.world.lobby;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.world.GeneratedModule;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LobbyHuntTest {
    private static final String FOUND = "You found a present! (1/40)", AGAIN = "You have already found this present!";

    @TempDir Path folder;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now = Instant.parse("2026-12-24T18:00:00Z").toEpochMilli();
    private Vec3 feet = beside("lobby", 1);
    private int server;
    private final List<Map<String, Object>> finds = new ArrayList<>();

    @BeforeEach
    void boot() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        // Everything the marks can say. The defaults are in SettingsWordsTest.
        game.kernel().settings().set(LobbyHunt.MARK, "both");
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        game.kernel().services().get(Triggers.class).listen(LobbyHunt.FOUND, finds::add);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        lobby("lobby7");
    }

    @AfterEach
    void clean() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private static Vec3 beside(String lobby, int index) {
        return LobbyPlaces.BUNDLED.in(lobby).get(index - 1).center().add(2, -1, 0);
    }
    /** As Hypixel does it: a new connection each time. */
    private void lobby(String name) {
        game.accept(new Facts.Connection(true)).accept(new Facts.HypixelHello("PRODUCTION"))
                .accept(new Facts.Location("dynamiclobby" + ++server, "MAIN", name, null, null));
        game.ticks(20);
    }
    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }
    private void walk(Vec3 to) {
        feet = to;
        now += 1000;
        game.ticks(20);
    }
    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }
    private <T extends Shape> List<T> all(Class<T> type) { return shapes().stream().filter(type::isInstance).map(type::cast).toList(); }
    private Optional<LobbyCard> card() { return values.get(LobbyCard.CARD); }
    private void silent() {
        assertTrue(shapes().isEmpty(), shapes().toString());
        assertTrue(card().isEmpty());
        assertTrue(values.get(LobbyHunt.LEFT).isEmpty());
    }

    @Test
    void silentUntilTheFirstPresent() {
        walk(beside("lobby", 2));
        chat("[MVP+] Someone: You found a present! (1/40)");
        silent();
        chat(FOUND);
        assertEquals(new LobbyCard(39, card().orElseThrow().nearest(), "", 0), card().orElseThrow());
        assertEquals(3, all(Shape.Outline.class).size());
        assertTrue(all(Shape.Outline.class).stream().allMatch(Shape.Outline::throughWalls), "at any distance");
        assertEquals(1, all(Shape.Beam.class).size());
        assertEquals(1, all(Shape.Guide.class).size());
        var place = LobbyPlaces.BUNDLED.in("lobby").get(1);
        assertEquals(List.of(Map.of("lobby", "Main lobby", "found", 1L, "total", 40L, "left", 39L, "x", (long) place.x(),
                "y", (long) place.y(), "z", (long) place.z())), finds);
        assertTrue(game.said().isEmpty(), game.said().toString());
    }

    @Test
    void leadsToTheNearestAndOnFromAnEmptyPlace() {
        chat(FOUND);
        walk(beside("lobby", 24));
        assertEquals(LobbyPlaces.BUNDLED.in("lobby").get(23).center(), all(Shape.Guide.class).getFirst().to());
        assertTrue(values.get(LobbyHunt.DISTANCE).orElseThrow() < 3);
        walk(feet.add(16, 0, 0));
        assertNotEquals(LobbyPlaces.BUNDLED.in("lobby").get(23).center(), all(Shape.Guide.class).getFirst().to(),
                "nothing was there");
        assertEquals(39L, values.get(LobbyHunt.LEFT).orElseThrow(), "but it is not found");
        chat(AGAIN);
        assertEquals(1, finds.size(), "no news");
    }

    @Test
    void theWayIn() {
        chat(FOUND);
        // Over the well: 12 lies thirty blocks below.
        walk(new Vec3(15.5, 65, 14.5));
        var others = LobbyPlaces.BUNDLED.in("lobby").stream().filter(p -> p.index() != 12 && p.index() != 14).toList();
        for (var other : others) {
            Vec3 back = feet;
            feet = other.center();
            chat(AGAIN);
            feet = back;
        }
        game.ticks(20);
        Vec3 well = new Vec3(10.5, 65, .5), inner = new Vec3(54.5, 24, 59.5);
        assertEquals(well, all(Shape.Guide.class).getFirst().to());
        assertTrue(all(Shape.Label.class).stream().anyMatch(l -> l.text().equals("Way in")));
        walk(well);
        assertEquals(LobbyPlaces.BUNDLED.in("lobby").get(11).center(), all(Shape.Guide.class).getFirst().to());
        walk(beside("lobby", 12));
        chat(FOUND);
        assertEquals(inner, all(Shape.Guide.class).getFirst().to(), "the well was passed for both");
        walk(inner);
        assertEquals(LobbyPlaces.BUNDLED.in("lobby").get(13).center(), all(Shape.Guide.class).getFirst().to());
    }

    @Test
    void theOtherLobbies() {
        lobby("prototypelobby2");
        walk(beside("prototypelobby", 1));
        silent();
        for (int i = 1; i <= 3; i++) {
            walk(beside("prototypelobby", i));
            chat(FOUND);
        }
        assertEquals(new LobbyCard(0, null, "Main lobby", 40), card().orElseThrow());
        assertTrue(shapes().isEmpty());
        lobby("lobby3");
        assertEquals(40, card().orElseThrow().left(), "the hunt goes on in the next lobby");
        lobby("skyclashlobby1");
        assertEquals("Main lobby", card().orElseThrow().lobby());
        game.accept(new Facts.Location("mini12", "BEDWARS", null, "eight_two", "Lighthouse"));
        game.ticks(20);
        silent();
        chat(FOUND);
        silent();
        game.warp("mini1A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(20);
        silent();
    }

    @Test
    void leavesAfterHalfAnHour() {
        chat(FOUND);
        now += LobbyHunt.GUIDES + 1;
        game.ticks(20);
        silent();
        lobby("lobby8");
        silent();
        chat(AGAIN);
        assertTrue(card().isPresent());
    }

    @Test
    void keepsFindsPerAccountOverProfilesAndRestarts() {
        chat(FOUND);
        game.warp("mini1A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        lobby("lobby8");
        walk(beside("lobby", 2));
        chat(FOUND);
        assertEquals(38, card().orElseThrow().left());
        game.services().flush();
        boot();
        silent();
        walk(beside("lobby", 3));
        chat(FOUND);
        assertEquals(37, card().orElseThrow().left());
    }

    @Test
    void allFound() {
        chat(FOUND);
        chat("Congratulations! You found all the presents in every lobby!");
        silent();
        chat(AGAIN);
        silent();
    }

    @Test
    void silentInAnotherWinterAndOnAlpha() {
        game.accept(new Facts.HypixelHello("TEST"));
        assertTrue(values.get(SkyblockValues.ALPHA).orElseThrow());
        chat(FOUND);
        silent();
        now = Instant.parse("2027-12-10T00:00:00Z").toEpochMilli();
        boot();
        chat(FOUND);
        silent();
    }

    @Test
    void settings() {
        chat(FOUND);
        settings.set(LobbyHunt.LINE, false);
        assertTrue(all(Shape.Guide.class).isEmpty());
        settings.set(LobbyHunt.LINE, true);
        settings.set(LobbyHunt.BEAM, false);
        assertTrue(all(Shape.Beam.class).isEmpty());
        settings.set(LobbyHunt.MARKERS, false);
        assertTrue(shapes().isEmpty());
        assertTrue(card().isPresent());
        settings.set(Setting.toggle("world.lobby_hunt.enabled", true), false);
        game.kernel().features().refresh();
        silent();
        settings.set(Setting.toggle("world.lobby_hunt.enabled", true), true);
        game.kernel().features().refresh();
        silent();
    }
}
