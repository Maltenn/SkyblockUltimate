package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.*;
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

class TarantulaTest {
    @TempDir Path folder;
    private long now;
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> starts = new ArrayList<>(), ends = new ArrayList<>(),
            sacs = new ArrayList<>(), changes = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();
    private String owner = "Me";
    private String name = "Tarantula Broodfather V 6.3M/10M❤";
    private int id = 1;
    private double x = 3;

    @BeforeEach
    void setup() {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> Set.of(Id.of("combat.slayer"), Id.of("combat.tarantula")).contains(f.id())).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        game.kernel().settings().set(Tarantula.OUTLINE, true);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        var triggers = game.services().triggers();
        triggers.listen(Id.of("slayer.tarantula_invulnerable"), starts::add);
        triggers.listen(Id.of("slayer.tarantula_vulnerable"), ends::add);
        triggers.listen(Id.of("slayer.tarantula_egg_sac"), sacs::add);
        triggers.listen(Id.of("slayer.tarantula_conjoined"), changes::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1A", "combat_1");
        quest("Tarantula Broodfather V");
    }

    @AfterEach
    void check() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String server, String island) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
    }

    private void quest(String boss) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("Slayer Quest"), GameText.of(boss))));
    }

    private void blocked() {
        game.accept(new Facts.Chat(GameText.of(TarantulaPatterns.HATCHLINGS.examples().getFirst()), false, List.of()));
    }

    private SeenEntity tag(int number, String text, double at, double y) {
        return new SeenEntity(number, SeenEntity.NAME_TAG, text, at, y, 0, .5, 2);
    }

    private void read(double... positions) {
        var entities = new ArrayList<SeenEntity>();
        entities.add(new SeenEntity(id, SeenEntity.MOB, null, x, 64, 0, .6, 1.95));
        entities.add(tag(2, "☠ " + name, x, 67.4));
        if (owner != null) entities.add(tag(3, "Spawned by: " + owner, x, 66.8));
        entities.add(new SeenEntity(5, SeenEntity.MOB, null, 33, 64, 0, .6, 1.95));
        entities.add(tag(6, "☠ Tarantula Broodfather V 6.3M/10M❤", 33, 67.4));
        entities.add(tag(7, "Spawned by: Other", 33, 66.8));
        for (int i = 0; i < positions.length; i++) {
            entities.add(tag(20 + i * 2, "SHOOT ME!", positions[i], 66));
            entities.add(tag(21 + i * 2, i == 0 ? "12s 3/4" : "5s 1/3", positions[i], 65.6));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, entities));
    }

    private List<Shape.Outline> outlines() {
        return game.services().worldShapes().shapes().stream().map(Shape.Outline.class::cast).toList();
    }

    private String card() {
        return SlayerTracker.content(values).toString();
    }

    private void empty() {
        assertTrue(outlines().isEmpty());
        for (var key : List.of(Tarantula.TIER, Tarantula.PHASE, Tarantula.INVULNERABLE,
                Tarantula.SECONDS, Tarantula.LAST, Tarantula.SACS, Tarantula.LOWEST)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
    }

    @Test
    void blockedOnceThenMovedAndDamaged() {
        blocked();
        assertTrue(starts.isEmpty());
        read();
        assertTrue(card().contains("1/2 · Broodfather"));
        assertFalse(card().contains("Egg sacs"));
        blocked();
        now = 4200;
        blocked();
        read();
        assertEquals(List.of(Map.of("tier", 5L)), starts);
        assertEquals(1, Collections.frequency(game.alerts(), "title Kill hatchlings"));
        assertFalse(game.alerts().contains("sound PING"));
        assertTrue(values.get(Tarantula.INVULNERABLE).orElseThrow());
        assertTrue(card().contains("Invulnerable") && card().contains("Kill hatchlings · 4.2s"));
        var mark = outlines().getFirst();
        assertEquals(0xFFFFD84A, mark.argb());
        assertFalse(mark.throughWalls());
        assertTrue(game.services().worldShapes().tagged().getFirst().living(), "no look shows it through walls");
        assertEquals(Box.around(new Vec3(x, 64, 0), .6, 1.95).grow(.2), mark.box());
        game.kernel().settings().set(Tarantula.OUTLINE, false);
        assertTrue(outlines().isEmpty());
        assertTrue(values.get(Tarantula.INVULNERABLE).orElseThrow());
        game.kernel().settings().set(Tarantula.OUTLINE, true);
        assertEquals(List.of(mark), outlines());
        x++;
        read();
        assertTrue(outlines().isEmpty());
        assertFalse(card().contains("Invulnerable"));
        assertEquals(Map.of("reason", "moved", "lasted", 4.2), ends.getFirst());
        assertEquals(4.2, values.get(Tarantula.LAST).orElseThrow());
        game.kernel().settings().set(Tarantula.SOUND, true);
        blocked();
        assertTrue(game.alerts().contains("sound PING"));
        name = "Tarantula Broodfather V 6.2M/10M❤";
        read();
        assertEquals("damaged", ends.getLast().get("reason"));
    }

    @Test
    void ownershipAndSpeciesRequired() {
        owner = "Other";
        read(7);
        blocked();
        empty();
        owner = null;
        read(7);
        blocked();
        empty();
        owner = "Me";
        name = "Broodmother 2,000/2,000❤";
        read(7);
        blocked();
        empty();
        assertTrue(starts.isEmpty());
    }

    @Test
    void onlyNearbyPairsWithOneNotice() {
        read();
        read(7, 13, 33);
        read(7, 13, 33);
        assertEquals(2, outlines().size());
        assertTrue(outlines().stream().allMatch(o -> !o.throughWalls() && o.argb() == 0xFFFF9E64));
        assertEquals(2L, values.get(Tarantula.SACS).orElseThrow());
        assertEquals(5L, values.get(Tarantula.LOWEST).orElseThrow());
        assertTrue(card().contains("×2 · 5s"));
        assertEquals(List.of("Egg sac"), lines);
        assertEquals(List.of(Map.of("count", 2L, "total", 2L, "seconds", 5L)), sacs);
        game.kernel().settings().set(Tarantula.EGG_SACS, false);
        assertTrue(outlines().isEmpty());
        assertEquals(2L, values.get(Tarantula.SACS).orElseThrow());
        game.kernel().settings().set(Tarantula.SAC_RANGE, 6L);
        game.kernel().settings().set(Tarantula.EGG_SACS, true);
        assertEquals(1, outlines().size());
        assertEquals(12L, values.get(Tarantula.LOWEST).orElseThrow());
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertTrue(outlines().isEmpty());
        now = 3001;
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        empty();
    }

    @Test
    void baselineAfterTransferAndDisable() {
        game.kernel().settings().set(SlayerTracker.KILLS_BY_MOB, false);
        read(7);
        assertEquals(1, outlines().size());
        location("mini2B", "combat_1");
        empty();
        location("mini1A", "combat_1");
        quest("Tarantula Broodfather V");
        read(7);
        assertEquals(1, outlines().size());
        assertTrue(lines.isEmpty() && sacs.isEmpty());
        blocked();
        game.kernel().settings().set(Setting.toggle("combat.tarantula.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        empty();
        assertFalse(game.session().mobs().wanted());
    }

    @Test
    void deathHandoffKeepsBaselineAndFinalDeathClears() {
        read(7);
        blocked();
        now = 1400;
        game.kernel().events().post(new MobDied(id, "Tarantula Broodfather", OptionalLong.empty(), List.of(), true));
        assertTrue(outlines().isEmpty());
        assertFalse(card().contains("Invulnerable"));
        assertEquals("gone", ends.getFirst().get("reason"));
        now += 2000;
        id = 9;
        name = "Conjoined Brood 12.4M/20M❤";
        read(7);
        assertEquals(1.4, values.get(Tarantula.LAST).orElseThrow());
        assertTrue(sacs.isEmpty());
        game.kernel().events().post(new MobDied(id, "Conjoined Brood", OptionalLong.empty(), List.of(), true));
        empty();
    }

    @Test
    void mutedAlertsAndProfileReset() {
        game.kernel().settings().set(Tarantula.SAC_ALERT, false);
        game.kernel().settings().set(Tarantula.TITLE, false);
        read();
        blocked();
        read(7);
        assertTrue(lines.isEmpty());
        assertFalse(game.alerts().contains("title Kill hatchlings"));
        assertEquals(2, outlines().size());
        for (var line : List.of("You are playing on profile: Apple",
                "Profile ID: 11111111-1111-1111-1111-111111111111")) {
            game.accept(new Facts.Chat(GameText.of(line), false, List.of()));
        }
        empty();
    }

    @Test
    void secondPhaseOnceAndQuestChange() {
        read();
        blocked();
        id = 9;
        name = "Conjoined Brood 12.4M/20M❤";
        read();
        read();
        assertEquals("conjoined", values.get(Tarantula.PHASE).orElseThrow());
        assertTrue(card().contains("2/2 · Conjoined Brood"));
        assertEquals(List.of(Map.of("tier", 5L)), changes);
        assertEquals("conjoined", ends.getFirst().get("reason"));
        quest("Tarantula Broodfather IV");
        empty();
    }

    @Test
    void demandOnlyForSpiderQuestsOnSupportedIslands() {
        // SlayerSpawn independently requests entity capture for kill estimates.
        game.kernel().settings().set(SlayerTracker.KILLS_BY_MOB, false);
        assertTrue(game.session().mobs().wanted());
        quest("Revenant Horror V");
        assertFalse(game.session().mobs().wanted());
        read();
        blocked();
        empty();
        location("mini2B", "hub");
        quest("Tarantula Broodfather V");
        assertFalse(game.session().mobs().wanted());
        read();
        blocked();
        empty();
        for (String island : List.of("spiders_den", "crimson_isle")) {
            location("mini3C", island);
            quest("Tarantula Broodfather IV");
            assertTrue(game.session().mobs().wanted());
            read();
            assertEquals(4L, values.get(Tarantula.TIER).orElseThrow());
            assertTrue(values.get(Tarantula.PHASE).isEmpty());
        }
    }
}
