package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.HealingMelon.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class HealingMelonTest {
    private final List<Map<String, Object>> dips = new ArrayList<>();
    private final List<Map<String, Object>> recoveries = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now;
    private int hp = 7;
    private int reads, scans;
    private List<String> items = List.of();

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.showEveryCard();
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        game.services().triggers().listen(LOW.id(), dips::add);
        game.services().triggers().listen(Id.of("rift.hearts_safe"), recoveries::add);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.empty(); }
            public Optional<PlayerVitals> vitals() {
                reads++;
                return hp < 0 ? Optional.empty() : Optional.of(new PlayerVitals(hp, 20, 5, 300, 300, false));
            }
        });
        game.services().setInventory(match -> {
            scans++;
            return items.stream().anyMatch(id -> match.test(DaggerAdviceTest.item(id)));
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("rift");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void board(String... lines) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Arrays.stream(lines).map(GameText::of).toList()));
    }

    private void tick(long millis) {
        now = millis;
        game.ticks(2);
    }

    private String hud() {
        var canvas = new TextCanvas(200, 100);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    private void cleared() {
        for (var key : List.of(HEARTS, MAX, LOW, MELONS, HEAL)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void carriedThenMissing() {
        items = List.of("HEALING_MELON", "JUICY_HEALING_MELON");
        board("⏣ Stillgore Château");
        tick(0);
        assertEquals(3.5, values.get(HEARTS).orElseThrow());
        assertEquals(10.0, values.get(MAX).orElseThrow());
        assertTrue(values.get(LOW).orElseThrow());
        assertEquals(2L, values.get(MELONS).orElseThrow());
        assertEquals(9L, values.get(HEAL).orElseThrow());
        assertEquals(List.of(Map.of("hearts", 3.5, "max", 10.0, "melons", 2L, "heal", 9L,
                "where", "chateau")), dips);
        String text = hud();
        assertTrue(text.contains("3.5/10") && text.contains("+9❤ ×2"), text);
        items = List.of();
        tick(999);
        assertEquals(1, scans);
        tick(1000);
        assertEquals(2, scans);
        assertTrue(values.get(HEAL).isEmpty());
        assertEquals(0L, values.get(MELONS).orElseThrow());
        assertTrue(hud().contains("None"));
        hp = 9;
        tick(1100);
        assertFalse(values.get(LOW).orElseThrow());
        hp = 8;
        tick(1200);
        assertEquals(1, dips.size());
        hp = 10;
        tick(1300);
        assertEquals(List.of(Map.of("hearts", 5.0)), recoveries);
        tick(3000);
        assertEquals(2, scans);
        hp = 8;
        tick(3100);
        tick(3200);
        assertEquals(2, dips.size());
        assertEquals(0L, dips.getLast().get("heal"));
        assertEquals(1, Collections.frequency(game.alerts(), "title Heal · +9❤"));
        assertEquals(1, Collections.frequency(game.alerts(), "title Low hearts · no melon"));
        assertEquals(2, Collections.frequency(game.alerts(), "sound WARNING"));
    }

    @Test
    void scopeAndDisableStopPolling() {
        tick(0);
        assertEquals(0, reads);
        board("⏣ Oubliette");
        tick(100);
        assertEquals(1, reads);
        board("⏣ Stillgore Château");
        assertTrue(values.get(LOW).orElseThrow());
        board("⏣ Graveyard");
        cleared();
        assertFalse(hud().contains("Melon"));
        tick(200);
        assertEquals(1, reads);
        settings.set(WHERE, "rift");
        assertEquals(2, reads);
        assertEquals("rift", dips.getLast().get("where"));
        settings.set(Setting.toggle("combat.melon.enabled", true), false);
        game.kernel().features().refresh();
        cleared();
        tick(400);
        assertEquals(2, reads);
    }

    @Test
    void hubIsExcludedEvenInWholeRiftMode() {
        location("hub");
        settings.set(WHERE, "rift");
        tick(0);
        cleared();
        assertTrue(dips.isEmpty());
        assertEquals(0, reads);
    }

    @Test
    void thresholdAndSilentRules() {
        settings.set(WITHOUT, false);
        board("⏣ Stillgore Château");
        hp = 10;
        tick(0);
        assertEquals(0, scans);
        settings.set(THRESHOLD, 5.0);
        assertEquals(1, dips.size());
        assertTrue(game.alerts().isEmpty());
        hp = 0;
        tick(100);
        cleared();
        hp = -1;
        tick(200);
        cleared();
    }

    @Test
    void lineAndTimedRepeat() {
        settings.set(TITLE, false);
        settings.set(SOUND, false);
        settings.set(REPEAT, 5L);
        board("⏣ Stillgore Château");
        tick(0);
        var line = ValueKey.of("sbu.alert.line", String.class);
        assertEquals("Low hearts · no melon", values.get(line).orElseThrow());
        items = List.of("HEALING_MELON");
        tick(5000);
        assertEquals("Heal · +7❤", values.get(line).orElseThrow());
        assertTrue(game.alerts().isEmpty());
        assertEquals(1, dips.size());
    }

    @Test
    void questAndTwinclaws() {
        settings.set(WHERE, "quest");
        board("⏣ Stillgore Château");
        tick(0);
        cleared();
        board("Slayer Quest", "Riftstalker Bloodfiend III");
        tick(100);
        assertEquals("quest", dips.getFirst().get("where"));
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(1, SeenEntity.MOB, null, 3, 64, 0, .6, 2.9),
                new SeenEntity(2, SeenEntity.NAME_TAG, "Bloodfiend III 1,200/1,800❤", 3, 67.4, 0, .5, 2),
                new SeenEntity(3, SeenEntity.NAME_TAG, "Spawned by: Me", 3, 66.8, 0, .5, 2),
                new SeenEntity(4, SeenEntity.NAME_TAG, "TWINCLAWS 1.2s", 3, 66, 0, .5, 2))));
        assertEquals(1.2, values.get(Bloodfiend.TWINCLAWS_SECONDS).orElseThrow());
        assertTrue(game.alerts().contains("title Twinclaws"));
        board("⏣ Stillgore Château");
        cleared();
    }
}
