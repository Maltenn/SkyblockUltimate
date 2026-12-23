package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.Arachne.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ArachneTest {
    private static final String CRYSTAL = "Alex placed an Arachne Crystal! Something is awakening!";
    private static final String START = "[BOSS] Arachne: With your sacrifice.";
    private static final String BOSS = "﴾ [Lv500] Arachne 100k/100k ﴿";
    private static final String DOWN = "ARACHNE DOWN!";
    private final Map<String, List<Map<String, Object>>> events = new HashMap<>();
    private long now;
    private int watches;
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    private List<String> lines;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setParticles(new Particles() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> types) {
                if (!types.contains("minecraft:dust")) return () -> {};
                watches++;
                return () -> watches--;
            }
        });
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        settings.set(RECAP, true);
        lines = Lines.of(game);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("combat_1");
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b11");
        settings.set(AreaBosses.ARACHNE, false);
        game.services().triggers().listenAll((id, data) ->
                events.computeIfAbsent(id.value(), ignored -> new ArrayList<>()).add(data));
        read();
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void read(String... names) {
        var rows = new ArrayList<SeenEntity>();
        int id = 0;
        for (String tag : names) {
            int x = -280 + id;
            rows.add(new SeenEntity(++id, SeenEntity.MOB, null, x, 51, -179, 1, 1));
            rows.add(new SeenEntity(++id, SeenEntity.NAME_TAG, tag, x, 52.5, -179, .5, 1.975));
        }
        game.accept(new Facts.Entities("Me", -283, 51, -179, rows));
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    @Test
    void crystalToRecap() {
        chat(CRYSTAL);
        assertEquals(37L, events.get("arachne.summoning").getFirst().get("seconds"));
        assertTrue(shapes().contains(new Shape.Label(ArachneCountdown.ALTAR,
                "Arachne 0:21–0:37", 0xffffffff, false, false)));
        now = 3000;
        game.kernel().events().post(new ParticleSeen("minecraft:dust", ArachneCountdown.ALTAR, now));
        now = 4000;
        game.ticks(20);
        assertEquals(17L, values.get(COUNTDOWN_SECONDS).orElseThrow());
        assertEquals(0, watches);
        now = 21000;
        chat(START);
        assertEquals(1, events.get("arachne.started").size());
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
        read(BOSS);
        assertTrue(content(values).toString().contains("Health"));
        assertTrue(content(values).toString().contains("Despawn"));
        assertTrue(shapes().stream().noneMatch(Shape.Line.class::isInstance));
        read(BOSS.replace("100k/", "49k/"));
        read(BOSS.replace("100k/", "49k/"));
        assertEquals(1, Collections.frequency(game.alerts(), "title Brood!"));
        assertEquals(List.of(Map.of("threshold", 50L)), events.get("arachne.brood"));
        read("Arachne's Brood 12❤", "Arachne's Brood 9❤");
        assertEquals(2L, values.get(BROOD_LEFT).orElseThrow());
        read();
        assertTrue(lines.contains("Arachne returns"));
        now += 102000;
        chat(DOWN);
        chat("                 Your Damage: 1,155,000 (Position #1)");
        assertEquals(true, events.get("arachne.down").getFirst().get("new_best"));
        assertTrue(game.alerts().contains("chat [SBU] Arachne (Crystal) 1:42 · new best! · #1 · 1,155,000 damage"),
                game.alerts().toString());
        for (long duration : List.of(90000L, 110000L)) {
            chat(START);
            now += duration;
            chat(DOWN);
            assertEquals(90L, values.get(BEST_SECONDS).orElseThrow());
            assertEquals(duration == 90000, events.get("arachne.down").getLast().get("new_best"));
        }
        now += 16000;
        game.ticks(20);
        assertTrue(game.alerts().contains("chat [SBU] Arachne (Crystal) 1:50 · best 1:30"));
        now += 14000;
        game.ticks(20);
        assertEquals(Element.EMPTY, content(values));
    }

    @Test
    void keepersAndTracer() {
        String keeper = "Arachne's Keeper 123❤";
        read(keeper, keeper);
        assertEquals(2L, values.get(KEEPERS_NEAR).orElseThrow());
        assertEquals(3L, values.get(KEEPER_DISTANCE).orElseThrow());
        assertTrue(content(values).toString().contains("Keepers"));
        assertEquals(2, shapes().stream().filter(Shape.Outline.class::isInstance).count());
        assertTrue(shapes().stream().noneMatch(s -> s instanceof Shape.Outline o && o.throughWalls()));
        settings.set(OUTLINE_KEEPERS, false);
        read(keeper);
        assertTrue(shapes().isEmpty());
        for (boolean hit : List.of(false, true)) {
            game.kernel().events().post(new MobDied(1, "Arachne's Keeper", OptionalLong.empty(), List.of(), hit));
        }
        assertEquals(1L, values.get(KEEPER_KILLS).orElseThrow());
        assertEquals(1, events.get("arachne.keeper_killed").size());
        settings.set(TRACER, true);
        read(keeper, BOSS);
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Line l && !l.throughWalls()));
        assertTrue(content(values).toString().contains("+"));
        settings.set(THROUGH_WALLS, true);
        read(BOSS);
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Line l && l.throughWalls()));
        chat(DOWN);
        assertTrue(values.get(BEST_SECONDS).isEmpty());
    }

    @Test
    void venomAndReset() {
        String line = ArachnePatterns.VENOM.examples().getFirst();
        chat(START);
        var filter = game.services().chatFilter();
        assertTrue(filter.decide(line).keeps());
        settings.set(COMPACT_VENOM, true);
        var decision = filter.decide(line);
        assertEquals("Venom · Keeper · 87.7", decision.replacement().orElseThrow());
        assertEquals(line, decision.hover().orElseThrow());
        assertTrue(filter.decide(DOWN).keeps());
        chat(line);
        assertEquals(1L, values.get(VENOM).orElseThrow());
        assertEquals(1, events.get("arachne.venom").size());
        settings.set(COMPACT_VENOM, false);
        assertTrue(filter.decide(line).keeps());
        location("hub");
        chat(CRYSTAL);
        chat(START);
        assertTrue(values.get(STATE).isEmpty());
        assertEquals(1, events.get("arachne.started").size());
        assertFalse(events.containsKey("arachne.summoning"));
    }

    @Test
    void awakeningInEitherOrderAndBored() {
        String awakening = ArachnePatterns.AWAKENING.examples().getFirst();
        chat(awakening);
        assertEquals("summoning", values.get(STATE).orElseThrow());
        assertTrue(values.get(KIND).isEmpty());
        chat(START);
        chat(awakening);
        assertEquals("alive", values.get(STATE).orElseThrow());
        chat("[BOSS] Arachne: Arachne is bored with your feeble attempt!");
        assertEquals("bored", values.get(STATE).orElseThrow());
        assertTrue(values.get(LAST_SECONDS).isEmpty());
    }

    @Test
    void forgottenFightExpiresWithoutDespawnLine() {
        chat(START);
        now += 659_000;
        read();
        assertEquals("alive", values.get(STATE).orElseThrow());
        now += 2_000;
        read();
        assertTrue(values.get(STATE).isEmpty());
        assertTrue(values.get(LAST_SECONDS).isEmpty());
    }

    @Test
    void arrivalAfterTagConfirmsClockOnce() {
        chat(CRYSTAL);
        now = 20750;
        read(BOSS);
        assertEquals(0, watches);
        assertTrue(values.get(COUNTDOWN_SECONDS).isEmpty());
        assertTrue(content(values).toString().contains("+"));
        now = 21000;
        chat(START);
        assertFalse(content(values).toString().contains("+"));
        assertEquals(1, events.get("arachne.started").size());
        now = 50900;
        chat(DOWN);
        assertEquals(29L, values.get(BEST_SECONDS).orElseThrow());
    }

    @Test
    void serverChangeDropsPendingCountdownAndWatch() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m1A"))));
        chat(CRYSTAL);
        assertEquals(1, watches);
        settings.set(THROUGH_WALLS, true);
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Label l && l.throughWalls()));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m2A"))));
        assertEquals(0, watches);
        assertTrue(values.get(STATE).isEmpty());
        assertTrue(shapes().isEmpty());
    }

    @Test
    void runicHasSeparateBestAndLateDamageIsIgnored() {
        chat(START);
        read(BOSS.replace("100k/100k", "400k/400k"));
        assertTrue(values.get(RUNIC).orElseThrow());
        now += 75000;
        chat(DOWN);
        assertEquals(75L, values.get(BEST_SECONDS).orElseThrow());
        now += 16000;
        chat("Your Damage: 1,155,000 (Position #1)");
        assertTrue(values.get(DAMAGE).isEmpty());
        game.ticks(20);
        chat(START);
        read(BOSS);
        assertTrue(values.get(BEST_SECONDS).isEmpty());
    }

    @Test
    void learnedCallingAndProfileChange() {
        for (int i = 0; i < 2; i++) {
            chat(AreaBosses.CALLING.examples().getFirst());
            now += 17000;
            chat("[BOSS] Arachne: Welcome!");
            now += 30000;
            chat(DOWN);
        }
        chat(AreaBosses.CALLING.examples().getFirst());
        assertEquals(17L, values.get(COUNTDOWN_SECONDS).orElseThrow());
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals("Arachne 0:17")));
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b12");
        assertTrue(values.get(STATE).isEmpty());
        chat(AreaBosses.CALLING.examples().getFirst());
        assertEquals(19L, values.get(COUNTDOWN_SECONDS).orElseThrow());
    }
}
