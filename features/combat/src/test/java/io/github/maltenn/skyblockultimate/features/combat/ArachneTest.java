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

    private boolean hidden(int id, String text) {
        var spans = List.of(new NameTagText.Span(text.substring(0, 3), 0x5555ff, true),
                new NameTagText.Span(text.substring(3), 0xffaa00, false));
        return game.services().nameTagText().edit(new NameTagText.Tag(id, text, spans))
                .map(NameTagText.Edit::hidden).orElse(false);
    }

    @Test
    void broodTagsFollowTheNearestWithoutChangingTheFight() {
        String brood = "[Lv100] ☠ Arachne's Brood 1,500/2k❤";
        String hurt = "[Lv100] ☠ Arachne's Brood 1.2k/2k";
        String[] names = {BOSS, brood, brood, "Arachne's Keeper 5k❤",
                "[Lv396] ☠ Conjoined Brood 12.4M/20M❤", "[Lv396] ☠ Tarantula Broodfather V 6.3M/10M❤",
                "Broodmother 4k❤", "Arachne's Broodling 12❤", "[Lvl 100] Alex's Arachne's Brood",
                "ArachneBrood", "Arachne's Brood 9❤"};
        read(names);
        var registry = game.services().nameTagText();
        int baseline = registry.size();
        var outlines = shapes().stream().filter(Shape.Outline.class::isInstance).toList();
        assertFalse(settings.get(HIDE_BROOD_TAGS));
        assertFalse(hidden(6, brood));
        settings.set(HIDE_BROOD_TAGS, true);
        assertEquals(baseline + 1, registry.size());
        for (int i = 0; i < names.length; i++) {
            assertEquals(i == 2 || i == 10, hidden(2 * (i + 1), names[i]), names[i]);
        }
        assertFalse(hidden(6, "Arachne's Keeper 5k❤"));
        names[2] = hurt;
        read(names);
        assertTrue(hidden(6, hurt));
        assertEquals(3L, values.get(BROOD_LEFT).orElseThrow());
        assertEquals(outlines, shapes().stream().filter(Shape.Outline.class::isInstance).toList());
        assertTrue(shapes().stream().anyMatch(shape -> shape instanceof Shape.Bar bar
                && bar.position().x() == -276 && bar.fill() == 0.6));
        assertTrue(outlines.contains(new Shape.Outline(Box.around(new Vec3(-276, 51, -179), 1, 1),
                0xffffaa00, false, false)));
        settings.set(HIDE_BROOD_TAGS, false);
        assertFalse(hidden(6, hurt));
        assertEquals(baseline, registry.size());
        settings.set(HIDE_BROOD_TAGS, true);
        assertTrue(hidden(6, hurt));
        long version = registry.version();
        names[1] = "Spider 9❤";
        read(names);
        assertTrue(registry.version() > version);
        assertFalse(hidden(6, hurt));
        assertTrue(hidden(22, names[10]));
        chat(DOWN);
        assertFalse(hidden(22, names[10]));
        assertEquals(baseline, registry.size());
    }

    @Test
    void identicalBroodLabelsOnStepsKeepTheNearestEvenWhenReadLast() {
        String brood = "Arachne's Brood 12❤";
        chat(START);
        settings.set(HIDE_BROOD_TAGS, true);
        game.accept(new Facts.Entities("Me", 0, 51, 0, List.of(
                new SeenEntity(1, SeenEntity.MOB, null, 4, 52, 0, 1, 1),
                new SeenEntity(2, SeenEntity.NAME_TAG, brood, 4, 53.5, 0, .5, 1.975),
                new SeenEntity(3, SeenEntity.MOB, null, 3, 51, 0, 1, 1),
                new SeenEntity(4, SeenEntity.NAME_TAG, brood, 3, 52.5, 0, .5, 1.975),
                new SeenEntity(5, SeenEntity.PLAYER, "ArachneBrood", 6, 51, 0, 1, 1.8),
                new SeenEntity(6, SeenEntity.NAME_TAG, "[Lvl 100] Alex's Arachne's Brood", 6, 53, 0, .5, 1.975))));
        assertTrue(hidden(2, brood));
        assertFalse(hidden(4, brood));
        assertFalse(hidden(6, "[Lvl 100] Alex's Arachne's Brood"));
    }

    @Test
    void broodTagsRequireAFightAndResetOnWarpAndIslandExit() {
        String brood = "Arachne's Brood 12❤";
        settings.set(HIDE_BROOD_TAGS, true);
        read(brood, brood);
        assertFalse(hidden(4, brood));
        chat(START);
        read(brood, brood);
        assertTrue(hidden(4, brood));
        game.warp("mini1A", "combat_1", "Apple", "691d6a3b-23ea-4541-80b5-771facc73b11");
        assertFalse(hidden(4, brood));
        chat(START);
        read(brood, brood);
        assertTrue(hidden(4, brood));
        location("hub");
        assertFalse(hidden(4, brood));
        read(brood, brood, BOSS);
        assertFalse(hidden(4, brood));
    }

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
            Deaths.post(game, new MobDied(1, "Arachne's Keeper", OptionalLong.empty(), List.of(), hit));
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
    void crystalSpeechKeepsTheCountdown() {
        // Order and times from a live recording (2026-12-17).
        chat(CRYSTAL);
        chat("[BOSS] Arachne: So it is time.");
        assertEquals("summoning", values.get(STATE).orElseThrow());
        now += 6000;
        chat("[BOSS] Arachne: I have been waiting.");
        chat("[BOSS] Arachne: A line nobody has recorded.");
        assertEquals("summoning", values.get(STATE).orElseThrow());
        assertEquals(0, events.getOrDefault("arachne.started", List.of()).size());
        now += 15000;
        chat(START);
        assertEquals("alive", values.get(STATE).orElseThrow());
        now += 45000;
        chat(DOWN);
        assertEquals(45L, values.get(LAST_SECONDS).orElseThrow());
        now += 31000;
        read();
        chat("[BOSS] Arachne: This isn't the end. You will learn how resourceful spiders are.");
        assertTrue(values.get(STATE).isEmpty());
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
            chat("[BOSS] Arachne: A befitting welcome!");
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

    @Test
    void aTauntHeardMidFightSetsNoBestTime() {
        // Wording from a live recording (2026-12-17): the player arrived after the crystal was placed.
        chat("[BOSS] Arachne: Can you compete with this!");
        assertEquals("alive", values.get(STATE).orElseThrow());
        read(BOSS.replace("100k/", "30k/"));
        assertTrue(content(values).toString().contains("+"));
        now += 12000;
        chat(DOWN);
        assertEquals(false, events.get("arachne.down").getFirst().get("start_known"));
        assertEquals(false, events.get("arachne.down").getFirst().get("new_best"));
        assertTrue(values.get(BEST_SECONDS).isEmpty());
    }

    private String card() {
        return io.github.maltenn.skyblockultimate.core.ui.ElementText.of(content(values));
    }

    @Test
    void theCardNamesWhatComesNextInEveryPhase() {
        assertEquals("", card());
        chat(CRYSTAL);
        assertTrue(card().contains("Arrives in  0:21–0:37"), card());
        now = 21000;
        chat(START);
        read(BOSS.replace("100k/", "62k/"));
        assertTrue(card().contains("Health  62k/100k") && card().contains("Next  Brood at 50% HP"), card());
        read("Arachne's Brood 12❤", "Arachne's Brood 9❤");
        assertTrue(card().contains("Brood  2 left") && !card().contains("Health"), card());
        read(BOSS.replace("100k/", "45k/"));
        assertTrue(card().contains("Next  Brood at 20% HP"), card());
        chat(ArachnePatterns.VENOM.examples().getFirst());
        assertTrue(card().contains("Venom  1 hit") && !card().contains("hits"), card());
        read(BOSS.replace("100k/", "15k/"));
        assertTrue(card().contains("Next  Last phase"), card());
        now += 90_000;
        chat(DOWN);
        chat("                 Your Damage: 1,155,000 (Position #1)");
        for (String part : List.of("Killed in  1:30", "| New best |", "Best time  1:30", "Damage  1,155,000", "Damage place  #1"))
            assertTrue(card().contains(part), part + " in " + card());
    }

    @Test
    void alertsAndLearningCanBeSwitchedOff() {
        settings.set(PHASE_ALERT, false);
        settings.set(VENOM_ALERT, false);
        settings.set(RECAP, false);
        settings.set(LEARN, false);
        for (int i = 0; i < 2; i++) {
            chat(AreaBosses.CALLING.examples().getFirst());
            now += 17000;
            chat("[BOSS] Arachne: Welcome!");
            read(BOSS);
            read(BOSS.replace("100k/", "49k/"));
            read("Arachne's Brood 12❤");
            chat(ArachnePatterns.VENOM.examples().getFirst());
            read(BOSS.replace("100k/", "49k/"));
            now += 30000;
            chat(DOWN);
            now += 16000;
            game.ticks(20);
        }
        assertEquals(List.of(), game.alerts());
        assertFalse(lines.contains("Arachne returns"));
        assertTrue(events.containsKey("arachne.brood"));
        chat(AreaBosses.CALLING.examples().getFirst());
        assertEquals(19L, values.get(COUNTDOWN_SECONDS).orElseThrow(), "nothing was learned");
    }
}
