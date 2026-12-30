package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaInfo.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DianaInfoTest {
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private static final String KING = "[Lv300] ✿ Empyrean King Minos 42M/100M❤";
    private final List<String> lines = new ArrayList<>();
    private final Map<Id, List<Map<String, Object>>> fired = new HashMap<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("world.diana_info"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        values = game.session().values();
        settings = game.kernel().settings();
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 64, 0)); }
        });
        for (Id id : List.of(START, END, LOW, MISSING, ENDING)) {
            fired.put(id, new ArrayList<>());
            game.services().triggers().listen(id, fired.get(id)::add);
        }
        values.observe(LINE, ignored -> values.get(LINE).ifPresent(lines::add));
        DianaHunter.remember(values);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.showEveryCard();
        location("mini1A", "hub");
        read();
    }

    private void location(String server, String island) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/17/26 " + server))));
    }

    private void read(String... tags) {
        var rows = new ArrayList<SeenEntity>();
        for (int i = 0; i < tags.length; i++)
            rows.add(new SeenEntity(i + 1, SeenEntity.NAME_TAG, tags[i], i + 2, 66, 0, .5, 1));
        game.accept(new Facts.Entities("Me", 0, 64, 0, rows));
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private Shape.Label label() {
        assertEquals(1, shapes().size());
        Shape.Label label = assertInstanceOf(Shape.Label.class, shapes().getFirst());
        assertFalse(label.throughWalls());
        assertFalse(label.showDistance());
        return label;
    }

    private String hud() {
        var canvas = new TextCanvas(200, 100);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
        assertFalse(game.alerts().stream().anyMatch(s -> s.startsWith("chat ")));
    }

    @Test
    void kingCountersAndRecovery() {
        read(KING);
        assertEquals("King Minos", values.get(NAME).orElseThrow());
        assertEquals("king_minos", values.get(KIND).orElseThrow());
        assertEquals(42_000_000L, values.get(HEALTH).orElseThrow());
        assertEquals(100_000_000L, values.get(MAX_HEALTH).orElseThrow());
        assertEquals(42.0, values.get(PERCENT).orElseThrow());
        assertTrue(shapes().isEmpty());
        read("75 Hits");
        assertEquals("hits", values.get(PHASE).orElseThrow());
        assertEquals(75L, values.get(HITS).orElseThrow());
        assertEquals(1L, values.get(PHASE_NUMBER).orElseThrow());
        assertEquals("75 hits", label().text());
        assertEquals(66.75, label().position().y());
        assertTrue(hud().contains("last 42M/100M"));
        read("60 Hits");
        assertEquals(List.of("King Minos: 75 hits"), lines);
        assertEquals(List.of(Map.of("kind", "king_minos", "name", "King Minos", "phase", "hits",
                "hits", 75L, "number", 1L)), fired.get(START));
        now = 1200;
        read(KING);
        assertTrue(values.get(HITS).isEmpty());
        assertEquals("fight", values.get(PHASE).orElseThrow());
        assertEquals(List.of(Map.of("kind", "king_minos", "phase", "fight", "seconds", 1L)), fired.get(END));
        assertEquals("King Minos can be hurt again", values.get(LINE).orElseThrow());
        read("50 Hits");
        assertEquals("Phase 2 · 50 hits", label().text());
    }

    @Test
    void phaseAndLabelChangesDuringFight() {
        settings.set(ALERT_PHASE, false);
        read(KING);
        read("60 Hits");
        assertEquals(0xFF7DCFFF, label().argb());
        settings.set(COLOR_HITS, "ABCDEF");
        assertEquals(0xFFABCDEF, label().argb());
        settings.set(COLOR_HITS, "80123456");
        assertEquals(0x80123456, label().argb());
        settings.set(COLOR_HITS, "zzzzzz");
        assertEquals(0xFF7DCFFF, label().argb());
        assertEquals(1, fired.get(START).size());
        assertTrue(lines.isEmpty());
        settings.set(PHASES, false);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(HITS).isEmpty());
        read(KING);
        assertTrue(fired.get(END).isEmpty());
        assertEquals("fight", values.get(PHASE).orElseThrow());
        read();
        assertTrue(values.get(NAME).isEmpty());
        assertTrue(shapes().isEmpty());
    }

    @Test
    void markedTagStillReadable() {
        read(KING + " ★");
        System.out.println("King with trailing icon in Mobs.nearby(): " + game.session().mobs().nearby());
        assertTrue(values.get(MARK).orElseThrow());
        now = 2500;
        read(KING + " ★");
        assertTrue(fired.get(MISSING).isEmpty());
    }

    @Test
    void delayedWarningAndLowTitle() {
        settings.set(DianaInfo.SHURIKEN, true);
        String mob = "Manticore 50M/100M❤";
        read(mob);
        now = 1999;
        read(mob);
        assertTrue(lines.isEmpty());
        now = 2000;
        read(mob);
        read(mob);
        assertEquals(List.of("No shuriken on Manticore"), lines);
        assertEquals(1, fired.get(MISSING).size());
        assertEquals("No shuriken", label().text());
        settings.set(SHURIKEN, false);
        assertTrue(shapes().isEmpty());
        settings.set(LOW_PERCENT, 15L);
        settings.set(LOW_TITLE, true);
        settings.set(LOW_ALERT, true);
        settings.set(SOUND, true);
        read("Manticore 12M/100M❤");
        assertEquals("Low health", label().text());
        SafeMarks.check(game, 0xFF9E64, Tone.WARNING);
        assertEquals(1, fired.get(LOW).size());
        assertEquals(List.of("title Manticore low on health: 12%", "sound PING"), game.alerts());
    }

    @Test
    void staffFreezesSphinxOnly() {
        var staff = new SkyblockItem("FIRE_FREEZE_STAFF", Optional.empty(), "Fire Freeze Staff", List.of(), 1,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of());
        String[] mobs = {"Sphinx 10M/20M❤ ★", "Manticore 20M/30M❤ ★"};
        read(mobs);
        game.kernel().events().post(new ItemUsed(staff, new Vec3(0, 65.62, 0), new Vec3(0, 0, 1), now));
        assertEquals("Freeze in 5.0s", label().text());
        for (now = 250; now <= 5000; now += 250) read(mobs);
        assertEquals("Frozen 10.0s", label().text());
        assertEquals(10L, values.get(FROZEN_SECONDS).orElseThrow());
        assertEquals(2L, values.get(NEARBY).orElseThrow());
        now = 10000;
        game.ticks(2);
        assertEquals("Frozen 5.0s", label().text());
        read(mobs);
        game.ticks(2);
        assertEquals(List.of("Freeze again"), lines);
        assertEquals(List.of(Map.of("kind", "sphinx", "seconds_left", 5L)), fired.get(ENDING));
        now = 15000;
        game.ticks(2);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(FROZEN_SECONDS).isEmpty());
    }

    @Test
    void scopeSettingsAndReset() {
        read("Sphinx");
        assertEquals("Question", label().text());
        settings.set(LABELS, false);
        assertTrue(shapes().isEmpty());
        settings.set(LABELS, true);
        assertEquals("Question", label().text());
        location("mini2B", "hub");
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(NAME).isEmpty());
        read(KING);
        read("15 Hits");
        var ritual = values.publish(RITUAL);
        ritual.set(false);
        inactive();
        ritual.set(true);
        read("15 Hits");
        assertTrue(shapes().isEmpty());
        location("mini3C", "garden");
        inactive();
        location("mini4D", "hub");
        read("Sphinx");
        assertEquals("Question", label().text());
        settings.set(Setting.toggle("world.diana_info.enabled", true), false);
        game.kernel().features().refresh();
        inactive();
    }

    private void inactive() {
        assertFalse(game.session().mobs().wanted());
        read(KING);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(NAME).isEmpty());
        assertTrue(values.get(HITS).isEmpty());
        assertTrue(values.get(NEARBY).isEmpty());
    }

    @Test
    void catalogueAndCustomNames() {
        read("[Lv2] Zombie 20/30❤", "Jerry 10 Hits", "Ancient Gorgon 50/100❤");
        assertTrue(values.get(NAME).isEmpty());
        settings.set(DianaRare.EXTRA_NAMES, "Gorgon");
        assertEquals("other_rare", values.get(KIND).orElseThrow());
        settings.set(DianaRare.EXTRA_NAMES, "");
        assertTrue(values.get(NAME).isEmpty());
        read("Siamese Lynx 10/20❤");
        assertEquals("siamese_lynxes", values.get(KIND).orElseThrow());
        assertTrue(values.get(MARK).isEmpty());
        read("✿ New Beast 10/20❤");
        assertEquals("new_beast", values.get(KIND).orElseThrow());
    }

    private SeenEntity cat(int id, double x) {
        return new SeenEntity(id, SeenEntity.BODY, LynxMark.CAT, x, 64, 0, .6, .7);
    }

    private Set<RenderLimits.Spot> lynxSpots() {
        return game.services().renderLimits().current().local().particles();
    }

    private void angry(double x) {
        game.kernel().events().post(new ParticleSent(LynxMark.PARTICLE, new Vec3(x, 65.2, 0), new Vec3(0, 0, 0), 1, false, now));
    }

    private void cats(double first, double second) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(cat(1, first), cat(2, second))));
    }

    @Test
    void lynxThatCanBeHit() {
        cats(4, 7);
        assertTrue(shapes().isEmpty());
        angry(4);
        cats(4, 7);
        angry(4.1);
        assertEquals(4, assertInstanceOf(Shape.Outline.class, shapes().getFirst()).box().center().x(), .01);
        // The outline is enough: its particles go, those of anybody else stay.
        var spot = lynxSpots().iterator().next();
        assertEquals(4, spot.center().x(), .01);
        assertEquals(Set.of(LynxMark.PARTICLE), spot.types());
        settings.set(LYNX_PARTICLES, false);
        cats(4, 7);
        assertTrue(lynxSpots().isEmpty());
        assertEquals(1, shapes().size());
        settings.set(LYNX_PARTICLES, true);
        cats(4, 7);
        assertEquals(1, lynxSpots().size());
        now += 300;
        angry(7);
        cats(4, 7);
        assertEquals(1, shapes().size());
        assertEquals(7, ((Shape.Outline) shapes().getFirst()).box().center().x(), .01);
        // Side by side the particle does not say which one.
        now += 1100;
        cats(5, 5.2);
        assertTrue(shapes().isEmpty());
        assertTrue(lynxSpots().isEmpty());
        angry(5.1);
        cats(5, 5.2);
        assertTrue(shapes().isEmpty());
        settings.set(LYNX, false);
        angry(4);
        cats(4, 7);
        assertTrue(shapes().isEmpty());
        settings.set(LYNX, true);
    }
}
