package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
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

class SuperiorDragonTest {
    private static final String SPAWN = "☬ The Superior Dragon has spawned!";
    private static final String PROFILE = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
    private final List<Map<String, Object>> spawned = new ArrayList<>();
    private final List<Map<String, Object>> superior = new ArrayList<>();
    private final List<Map<String, Object>> eyes = new ArrayList<>();
    private final List<Map<String, Object>> down = new ArrayList<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        settings.set(SuperiorDragon.CHAT, true);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("combat_3");
        game.services().triggers().listen(Id.of("dragon.spawned"), spawned::add);
        game.services().triggers().listen(Id.of("dragon.superior"), superior::add);
        game.services().triggers().listen(Id.of("dragon.eye_placed"), eyes::add);
        game.services().triggers().listen(Id.of("dragon.down"), down::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void tab(String text) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"), GameText.of(text))));
    }

    @Test
    void aDragonInTheTabBeforeTheNewSidebarCountsOnce() {
        board("m1A");
        game.accept(new Facts.Location("mini13DV", "SKYBLOCK", null, "combat_3", null));
        tab("Dragon: (Strong)");
        board("m13DV");
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of("Dragon: (Strong)"), GameText.of(" Your Damage: 5"))));
        assertEquals(1, spawned.size());
    }

    private void board(String server) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 " + server))));
    }

    @Test
    void superiorReplacesBossTitleAndSoundsTwice() {
        chat("☬ You placed a Summoning Eye! (1/8)");
        chat("☬ You placed a Summoning Eye! (2/8)");
        for (int i = 3; i <= 5; i++) chat("☬ [MVP+] Alex placed a Summoning Eye! (" + i + "/8)");
        chat("☬ Steve placed a Summoning Eye! (7/8)");
        chat("☬ Steve placed a Summoning Eye! Brace yourselves! (8/8)");
        assertEquals(7, eyes.size());
        assertEquals(Map.of("player", "Alex", "eyes", 3L, "mine", false), eyes.get(2));
        assertEquals(2L, values.get(SuperiorDragon.MY_EYES).orElseThrow());
        assertEquals("Alex 3, Steve 2", values.get(SuperiorDragon.EYES_BY).orElseThrow());
        chat(SPAWN);
        tab("Dragon: (Superior)");
        assertEquals(List.of(Map.of("my_eyes", 2L, "since_last", 0L, "late", false)), superior);
        assertEquals(List.of(Map.of("kind", "Superior", "my_eyes", 2L, "eyes_total", 8L, "late", false)), spawned);
        assertEquals(1L, values.get(SuperiorDragon.WITH_EYES_TOTAL).orElseThrow());
        assertTrue(values.get(SuperiorDragon.SUPERIOR).orElseThrow());
        assertTrue(game.alerts().contains("chat [SBU] Superior Dragon! Your eyes: 2/8 · Alex 3, Steve 2, 1 unknown"));
        assertEquals("Dragons since your last Superior: 0 · Superiors: 1 of 1 (100.0%)", game.hovers().getLast());
        game.ticks(1);
        assertEquals("card Superior Dragon: Just spawned", game.alerts().getLast());
        game.ticks(4);
        assertEquals("sound BELL", sounds().getLast());
        game.ticks(1);
        assertEquals("sound MOB", sounds().getLast());
        now = now.plusSeconds(17);
        chat("    SUPERIOR DRAGON DOWN!");
        assertEquals(List.of(Map.of("kind", "Superior", "seconds_alive", 17L)), down);
        assertTrue(values.get(SuperiorDragon.KIND).isEmpty());
        assertFalse(values.get(SuperiorDragon.SUPERIOR).orElseThrow());
        assertEquals(0L, values.get(SuperiorDragon.MY_EYES).orElseThrow());
        assertEquals("", values.get(SuperiorDragon.EYES_BY).orElseThrow());
    }

    private List<String> sounds() {
        return game.alerts().stream().filter(line -> line.startsWith("sound ")).toList();
    }

    @Test
    void ordinaryDragonAndStreak() {
        settings.set(SuperiorDragon.EVERY_KIND, true);
        chat("☬ You placed a Summoning Eye! (2/8)");
        chat("You recovered a Summoning Eye!");
        assertEquals(0L, values.get(SuperiorDragon.MY_EYES).orElseThrow());
        chat("☬ You placed a Summoning Eye! (2/8)");
        chat("☬ The Wise Dragon has spawned!");
        game.ticks(6);
        assertEquals(1, spawned.size());
        assertTrue(superior.isEmpty());
        assertFalse(game.alerts().contains("card Superior Dragon: Just spawned"));
        assertEquals(List.of("chat [SBU] Wise Dragon · your eyes 1/8"),
                game.alerts().stream().filter(line -> line.startsWith("chat ")).toList());
        chat("WISE DRAGON DOWN!");
        chat(SPAWN);
        assertEquals(1L, superior.getFirst().get("since_last"));
        assertEquals(50.0, values.get(SuperiorDragon.SUPERIOR_SHARE).orElseThrow());
        assertEquals("superior,wise", values.get(SuperiorDragon.RECENT).orElseThrow());
    }

    @Test
    void tabFirst() {
        settings.set(AreaBosses.SOUND, false);
        tab("Dragon: (Superior)");
        game.ticks(1);
        assertTrue(game.alerts().contains("card Superior Dragon: Already here"));
        tab("Dragon: Superior Dragon");
        chat(SPAWN);
        game.ticks(6);
        assertEquals(List.of("sound BELL"), sounds());
        assertEquals(1, spawned.size());
        assertEquals(List.of(Map.of("my_eyes", 0L, "since_last", 0L, "late", true)), superior);
        assertEquals(1, game.alerts().stream().filter("chat [SBU] Superior Dragon is here already (you joined late)"::equals).count());
        assertEquals(1L, values.get(SuperiorDragon.SEEN_TOTAL).orElseThrow());
    }

    @Test
    void switchesAndPendingTasks() {
        settings.set(AreaBosses.TITLE, false);
        settings.set(AreaBosses.SOUND, false);
        settings.set(SuperiorDragon.LATE_JOIN, false);
        tab("Dragon: (Superior)");
        assertTrue(spawned.isEmpty());
        settings.set(SuperiorDragon.TITLE, false);
        settings.set(SuperiorDragon.SOUND, false);
        settings.set(SuperiorDragon.CHAT, false);
        chat(SPAWN);
        game.ticks(7);
        assertTrue(game.alerts().isEmpty());
        assertEquals(1, superior.size());
        chat("SUPERIOR DRAGON DOWN!");
        settings.set(SuperiorDragon.TITLE, true);
        settings.set(SuperiorDragon.SOUND, true);
        chat(SPAWN);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m2B"))));
        game.ticks(7);
        assertEquals(List.of("sound BELL"), game.alerts());
        assertTrue(values.get(SuperiorDragon.KIND).isEmpty());
    }

    @Test
    void soundOnlyAndChatOnly() {
        settings.set(AreaBosses.TITLE, false);
        settings.set(AreaBosses.SOUND, false);
        settings.set(SuperiorDragon.TITLE, false);
        settings.set(SuperiorDragon.CHAT, false);
        chat(SPAWN);
        game.ticks(6);
        assertEquals(List.of("sound BELL", "sound MOB"), game.alerts());
        chat("SUPERIOR DRAGON DOWN!");
        settings.set(SuperiorDragon.CHAT, true);
        settings.set(SuperiorDragon.SOUND, false);
        chat(SPAWN);
        game.ticks(6);
        assertEquals(List.of("sound BELL", "sound MOB",
                "chat [SBU] Superior Dragon! Your eyes: 0/8 · 8 unknown"), game.alerts());
    }

    @Test
    void ordinaryDragonSilentByDefaultAndEggStartsNewSummon() {
        settings.set(AreaBosses.TITLE, false);
        settings.set(AreaBosses.SOUND, false);
        chat("☬ The Wise Dragon has spawned!");
        game.ticks(6);
        assertTrue(game.alerts().isEmpty());
        now = now.plusSeconds(60);
        chat("☬ The Dragon Egg has spawned!");
        assertTrue(values.get(SuperiorDragon.KIND).isEmpty());
        chat("☬ You placed a Summoning Eye! Brace yourselves! (8/8)");
        chat(SPAWN);
        assertEquals(1L, superior.getFirst().get("my_eyes"));
        assertEquals(2, spawned.size());
    }

    @Test
    void islandAndProfileScope() {
        chat(PROFILE);
        chat(SPAWN);
        location("hub");
        chat(SPAWN);
        assertEquals(1, spawned.size());
        assertTrue(values.get(SuperiorDragon.KIND).isEmpty());
        location("combat_3");
        assertEquals(1L, values.get(SuperiorDragon.SEEN_TOTAL).orElseThrow());
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17");
        assertEquals(0L, values.get(SuperiorDragon.SEEN_TOTAL).orElseThrow());
        chat("☬ The Wise Dragon has spawned!");
        chat(PROFILE);
        assertEquals(1L, values.get(SuperiorDragon.SUPERIOR_TOTAL).orElseThrow());
        assertEquals("superior", values.get(SuperiorDragon.RECENT).orElseThrow());
        assertTrue(values.get(SuperiorDragon.KIND).isEmpty());
    }

    /** Live the dragon stands under the Area line (recording 2026-12-17). */
    @Test
    void tabLineUnderTheArea() {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Area: The End"), GameText.of(" Gems: 5"), GameText.of(" Dragon: (Superior)"))));
        assertEquals(1, superior.size());
    }
}
