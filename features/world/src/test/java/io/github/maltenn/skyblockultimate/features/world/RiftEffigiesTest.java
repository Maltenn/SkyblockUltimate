package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.RiftEffigies.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.core.ui.ElementText;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RiftEffigiesTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final List<String> lines = new ArrayList<>();
    private final List<Alerts.Sound> sounds = new ArrayList<>();
    private long now = 1000;

    @BeforeEach
    void boot(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        game.services().setOutput(new ClientOutput() {
            @Override public void chat(String text) {
                // The settings check after each test pastes nonsense into the imports, and they answer.
                if (!text.contains("in that text")) fail(text);
            }
            @Override public void sound(Alerts.Sound sound) { sounds.add(sound); }
        });
        values.observe(ValueKey.of("sbu.alert.line", String.class), text -> text.ifPresent(lines::add));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1A", RiftTime.ISLAND);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("⏣ Stillgore Château"), GameText.of("Effigies: ⧯⧯⧯⧯⧯⧯"))));
    }

    private void location(String server, String island) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
    }

    private void tag(String text) {
        game.accept(new Facts.Entities("Me", 146, 73, 95, List.of(
                new SeenEntity(1, SeenEntity.NAME_TAG, text, 150.5, 75, 95.5, .5, 2))));
    }

    private List<Map<String, Object>> listen(Id id) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(id, events::add);
        return events;
    }

    private void advance(long seconds) {
        now += seconds * 1000;
        game.ticks(20);
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    @Test
    void firstVisitNamesNothingItHasNotSeen() {
        assertEquals(6L, values.get(KNOWN).orElseThrow());
        assertEquals(0L, values.get(STANDING).orElseThrow());
        var shapes = game.services().worldShapes().shapes();
        assertEquals(12, shapes.size());
        for (var shape : shapes) {
            if (shape instanceof Shape.Label label) assertTrue(label.text().endsWith(" not seen") && !label.throughWalls());
            else assertFalse(((Shape.Outline) shape).throughWalls());
        }
        assertTrue(lines.isEmpty());
        assertEquals("", settings.get(LEARNED));
    }

    @Test
    void countsDownOutOfSight() {
        game.kernel().settings().set(RiftEffigies.SOON_SECONDS, 60L);
        var learned = listen(LEARN);
        var broken = listen(BREAK);
        var back = listen(BACK);
        assertTrue(values.get(LINE).orElseThrow());
        tag("Respawn 1m 5s (or click!)");
        tag("Respawn 1m 5s (or click!)");
        assertEquals(List.of(), learned);
        assertEquals(List.of(Map.of("index", 1L, "respawn_seconds", 65L)), broken);
        for (var key : List.of(BROKEN, NEXT_INDEX)) assertEquals(1L, values.get(key).orElseThrow());
        assertEquals(65L, values.get(NEXT_SECONDS).orElseThrow());
        var shapes = game.services().worldShapes().shapes();
        assertTrue(game.services().worldShapes().tagged().stream().anyMatch(group -> "helpers".equals(group.category())));
        assertEquals(12, shapes.size());
        assertTrue(shapes.getFirst() instanceof Shape.Outline o && !o.throughWalls() && !o.filled());
        assertTrue(shapes.get(1) instanceof Shape.Label l && !l.throughWalls() && l.showDistance()
                && l.text().equals("Effigy 1 01:05"));
        game.accept(new Facts.Entities("Me", 146, 73, 95, List.of()));
        advance(5);
        advance(1);
        assertEquals(List.of("Effigy 1 in 1m"), lines);
        advance(60);
        advance(5);
        tag("Break it!");
        assertEquals(List.of(Map.of("index", 1L, "seen", false)), back);
        assertEquals(List.of("Effigy 1 in 1m", "Effigy 1 is back"), lines);
        assertEquals(1L, values.get(STANDING).orElseThrow());
        assertTrue(values.get(NEXT_INDEX).isEmpty());
        assertTrue(sounds.isEmpty());
    }

    @Test
    void sidebarOnlySignalsPresenceAndScansStayLocal() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("⏣ Dreadfarm"), GameText.of("Effigies: ❤❤❤❤❤❤"))));
        assertTrue(values.get(LINE).orElseThrow());
        settings.set(LEARNED, "151,74,95");
        game.accept(new Facts.Entities("Me", 80, 64, 0, List.of(
                new SeenEntity(2, SeenEntity.NAME_TAG, "Break it!", 80, 66, 0, .5, 2))));
        assertEquals(6L, values.get(KNOWN).orElseThrow());
        assertEquals(0L, values.get(STANDING).orElseThrow());
        tag("Break it!");
        assertEquals(1L, values.get(STANDING).orElseThrow());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Stillgore Chateau"))));
        assertFalse(values.get(LINE).orElseThrow());
        assertEquals(12, game.services().worldShapes().shapes().size());
    }

    private void colors(String codes) {
        var line = new StringBuilder("Effigies: ");
        for (char code : codes.toCharArray()) line.append('§').append(code).append('⧯');
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("⏣ Stillgore Château"), GameText.of(line.toString()))));
    }

    private String label(int index) {
        return game.services().worldShapes().shapes().stream().filter(Shape.Label.class::isInstance)
                .map(shape -> ((Shape.Label) shape).text()).filter(text -> text.startsWith("Effigy " + index)).findFirst().orElseThrow();
    }

    @Test
    void theSidebarTellsAllSixFromFarAway() {
        var back = listen(BACK);
        var broken = listen(BREAK);
        colors("7c777c");
        assertEquals(4L, values.get(STANDING).orElseThrow());
        assertEquals(2L, values.get(BROKEN).orElseThrow());
        assertEquals("Effigy 1 break", label(1));
        assertEquals("Effigy 2 within 20:00", label(2), "nobody saw when it broke");
        assertTrue(back.isEmpty() && broken.isEmpty() && lines.isEmpty());
        // Seen to break: now the time is known.
        advance(60);
        colors("cc777c");
        assertEquals(List.of(Map.of("index", 1L, "respawn_seconds", 1200L)), broken);
        assertEquals("Effigy 1 20:00", label(1));
        // Its tag is more exact, and the sidebar that has not changed does not undo it.
        tag("Respawn 3m0s (or click!)");
        colors("cc777c");
        assertEquals("Effigy 1 03:00", label(1));
        // The estimate ran out, but the sidebar still shows it broken.
        advance(200);
        assertEquals("Effigy 1 soon", label(1));
        assertTrue(back.isEmpty());
        colors("7c777c");
        assertEquals(List.of(Map.of("index", 1L, "seen", true)), back);
        assertEquals(List.of("Effigy 1 is back"), lines);
        // Another colour, or another number of them, is no reading.
        colors("aaaaaa");
        colors("ccc");
        assertEquals(4L, values.get(STANDING).orElseThrow());
        location("mini2B", RiftTime.ISLAND);
        assertEquals(0L, values.get(STANDING).orElseThrow());
        colors("777777");
        assertEquals(6L, values.get(STANDING).orElseThrow());
        assertEquals(1, lines.size());
    }

    @Test
    void confirmedBackAndLiveSettings() {
        var back = listen(BACK);
        settings.set(SOUND, true);
        tag("Respawn 3s (or click!)");
        settings.set(HIDE_BROKEN, true);
        assertEquals(10, game.services().worldShapes().shapes().size());
        tag("Break it!");
        tag("Break it!");
        advance(4);
        assertEquals(List.of(Map.of("index", 1L, "seen", true)), back);
        assertEquals(List.of(Alerts.Sound.PING), sounds);
        settings.set(BEAM, true);
        assertEquals(13, game.services().worldShapes().shapes().size());
        settings.set(MARKERS, false);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        settings.set(FORGET, true);
        assertFalse(settings.get(FORGET));
        assertEquals("", settings.get(LEARNED));
        assertEquals(6L, values.get(KNOWN).orElseThrow());
    }

    @Test
    void newServerKeepsOnlyGeometry() {
        var back = listen(BACK);
        tag("Respawn 3s (or click!)");
        location("mini2B", RiftTime.ISLAND);
        advance(5);
        assertTrue(back.isEmpty());
        assertEquals(6L, values.get(KNOWN).orElseThrow());
        assertEquals(0L, values.get(BROKEN).orElseThrow());
        assertTrue(values.get(NEXT_SECONDS).isEmpty());
        tag("Respawn 3s (or click!)");
        assertEquals(1L, values.get(BROKEN).orElseThrow());
        location("mini3C", "hub");
        assertInactive();
        assertTrue(back.isEmpty());
    }

    @Test
    void switchOff() {
        tag("Respawn 3s (or click!)");
        settings.set(Setting.toggle("world.rift_effigies.enabled", true), false);
        game.kernel().features().refresh();
        assertInactive();
    }

    private void assertInactive() {
        advance(5);
        assertTrue(lines.isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertFalse(offered());
        for (var key : List.of(KNOWN, BROKEN, STANDING, LINE, NEXT_INDEX, NEXT_SECONDS))
            assertTrue(values.get(key).isEmpty());
    }

    private String card() {
        return ElementText.of(game.hud().widget(Id.of("world.rift_effigies")).content().apply(values));
    }

    private boolean offered() {
        Id card = Id.of("world.rift_effigies"); // its place stays while another card takes turns there
        return game.hud().widgets().contains(card) && game.hud().turns(card).contains(card);
    }

    @Test
    void theCardNamesEachEffigyOnlyAsFarAsSeen() {
        String rest = " | #2  Not seen | #3  Not seen | #4  Not seen | #5  Not seen | #6  Not seen";
        assertEquals("Effigies  none seen yet | #1  Not seen" + rest, card());
        tag("Break it!");
        assertEquals("Effigies  1/6 standing | #1  Break" + rest, card());
        tag("Respawn 1m 5s (or click!)");
        assertEquals("Effigies  0/6 standing | #1  back in 01:05" + rest, card());
        game.accept(new Facts.Entities("Me", 146, 73, 95, List.of()));
        advance(66);
        assertEquals("Effigies  0/6 standing | #1  May be back" + rest, card());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Dreadfarm"))));
        assertEquals("", card(), "elsewhere in the Rift nothing is left to count");
        location("mini2B", RiftTime.ISLAND);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Stillgore Château"))));
        assertEquals("Effigies  none seen yet | #1  Not seen" + rest + " | New server: look at them again", card());
        settings.set(HUD, false);
        assertFalse(offered());
        settings.set(HUD, true);
        assertTrue(offered());
    }

    @Test
    void theAlertCanBeSwitchedOffAndABadColourFallsBack() {
        settings.set(ALERT, false);
        settings.set(COLOR_STANDING, "red");
        tag("Respawn 3s (or click!)");
        tag("Break it!");
        assertTrue(lines.isEmpty());
        int fallback = ((Shape.Outline) game.services().worldShapes().shapes().getFirst()).argb();
        settings.set(COLOR_STANDING, COLOR_STANDING.defaultValue());
        assertEquals(fallback, ((Shape.Outline) game.services().worldShapes().shapes().getFirst()).argb());
        settings.set(COLOR_STANDING, "FF112233");
        assertEquals(0xFF112233, ((Shape.Outline) game.services().worldShapes().shapes().getFirst()).argb());
    }
}
