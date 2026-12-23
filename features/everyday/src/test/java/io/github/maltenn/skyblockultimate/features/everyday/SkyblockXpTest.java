package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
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

class SkyblockXpTest {
    private Instant now = Instant.parse("2026-12-14T16:00:00Z");
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> gains = new ArrayList<>();
    private final List<Map<String, Object>> levels = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        settings.set(SkyblockXp.CHAT, "grouped");
        settings.set(SkyblockXp.LEVEL_TITLE, true);
        game.services().triggers().listen(Id.of("skyblock_xp.gained"), gains::add);
        game.services().triggers().listen(Id.of("skyblock_xp.level_up"), levels::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void enter() {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    private void gain(String text) {
        game.accept(new Facts.Chat(GameText.of(text), true));
    }

    private void tab(String line) {
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""),
                List.of(GameText.of("Info"), GameText.of("Profile: Apple"), GameText.of(line))));
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(10);
    }

    @Test
    void immediateRulesAndOneDetailedLinePerBurst() {
        enter();
        gain("+5 SkyBlock XP (Collections) (50/100)");
        gain("+5 SkyBlock XP (Collections) (50/100)");
        advance(1);
        gain("+4 SkyBlock XP (Collections) (54/100)");
        gain("+5 SkyBlock XP (Fairy Souls) (59/100)");
        assertTrue(game.alerts().isEmpty());
        assertEquals(3, gains.size());
        assertEquals(Map.of("gained", 5L, "reason", "Fairy Souls", "session", 14L,
                "progress", 59L, "needed", 100L), gains.getLast());
        assertEquals(14L, values.get(SkyblockXp.SESSION).orElseThrow());
        assertEquals(5L, values.get(SkyblockXp.LAST).orElseThrow());
        assertEquals("Fairy Souls", values.get(SkyblockXp.LAST_REASON).orElseThrow());
        assertEquals(59L, values.get(SkyblockXp.PROGRESS).orElseThrow());
        assertEquals(41L, values.get(SkyblockXp.TO_NEXT).orElseThrow());
        assertEquals("Collections +9 · Fairy Souls +5", values.get(SkyblockXp.PANEL).orElseThrow().sources());
        advance(3);
        assertEquals(List.of("chat [SBU] +14 SkyBlock XP · Collections ×2, Fairy Souls · 59/100"), game.alerts());
        assertEquals(List.of("+5 XP · Collections\n+4 XP · Collections\n+5 XP · Fairy Souls\n"
                + "Session +14 XP\n41 XP to next level"), game.hovers());
        advance(56);
        gain("+2 SkyBlock XP (Pet Score)");
        assertTrue(values.get(SkyblockXp.PER_HOUR).orElseThrow() > 0);
        assertTrue(values.get(SkyblockXp.PROGRESS).isEmpty());
        assertFalse(gains.getLast().containsKey("progress"));
        advance(4);
        assertEquals(2, game.alerts().size());
    }

    @Test
    void profileLineSeedsThenHeaderConfirmsWrapOnce() {
        enter();
        tab(" SB Level: [302] 98/100 XP");
        assertTrue(gains.isEmpty());
        assertEquals(98L, values.get(SkyblockXp.PROGRESS).orElseThrow());
        gain("+5 SkyBlock XP (Fairy Souls) (3/100)");
        tab("SB Level: [303] 4/100 XP");
        advance(3);
        assertEquals(4L, values.get(SkyblockXp.PROGRESS).orElseThrow());
        assertEquals(List.of(Map.of("level", 303L, "session_levels", 1L)), levels);
        assertEquals(List.of("title SkyBlock Level 303",
                "chat [SBU] +5 SkyBlock XP · Fairy Souls · 3/100 · Level 303!"), game.alerts());
    }

    @Test
    void levelOnlyAndOffStillAllowTitles() {
        enter();
        settings.set(SkyblockXp.CHAT, "level_up");
        gain("+2 SkyBlock XP (Pet Score) (98/100)");
        advance(4);
        assertTrue(game.alerts().isEmpty());
        gain("+5 SkyBlock XP (Fairy Souls) (3/100)");
        assertEquals(List.of(Map.of("session_levels", 1L)), levels);
        assertEquals(2, game.alerts().size());
        settings.set(SkyblockXp.CHAT, "off");
        settings.set(SkyblockXp.SOUND, true);
        tab("SB Level: [6] 98/100 XP");
        gain("+6 SkyBlock XP (Collections) (4/100)");
        advance(4);
        assertEquals(List.of("title SkyBlock Level 7", "sound LEVEL_UP"), game.alerts().subList(2, game.alerts().size()));
    }

    @Test
    void eachAndLiveSettings() {
        enter();
        settings.set(SkyblockXp.CHAT, "each");
        settings.set(SkyblockXp.HOVER, false);
        settings.set(SkyblockXp.MIN_XP, 3L);
        tab("SB Level: [6] 5/100 XP");
        gain("+2 SkyBlock XP (Pet Score) (7/100)");
        gain("+3 SkyBlock XP (Mining) (10/100)");
        assertEquals(List.of("chat [SBU] +3 SkyBlock XP · Mining · 10/100"), game.alerts());
        assertTrue(game.hovers().isEmpty());
        assertEquals(5L, values.get(SkyblockXp.SESSION).orElseThrow());
        settings.set(SkyblockXp.NEXT_UNLOCK, false);
        assertEquals("", values.get(SkyblockXp.PANEL).orElseThrow().unlock());
        assertEquals("Bazaar in 90 XP", values.get(SkyblockXp.UNLOCK).orElseThrow());
        settings.set(SkyblockXp.HUD, false);
        assertTrue(values.get(SkyblockXp.PANEL).isEmpty());
    }

    @Test
    void profileDropsPendingChatAndClearsCounters() {
        enter();
        tab(" SB Level: [6] 10/100 XP");
        gain("+5 SkyBlock XP (Collections) (15/100)");
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Banana"), false));
        advance(4);
        assertTrue(game.alerts().isEmpty());
        assertTrue(values.get(SkyblockXp.SESSION).isEmpty());
        assertTrue(values.get(SkyblockXp.PROGRESS).isEmpty());
        gain("+1 SkyBlock XP (Collections)");
        assertEquals(1L, values.get(SkyblockXp.SESSION).orElseThrow());
    }

    @Test
    void higherLevelOnAnotherProfileIsNotALevelUp() {
        enter();
        tab(" SB Level: [6] 10/100 XP");
        gain("+5 SkyBlock XP (Collections) (15/100)");
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""), List.of(
                GameText.of("Info"), GameText.of("Profile: Banana"), GameText.of(" SB Level: [302] 50/100 XP"))));
        advance(4);
        assertTrue(game.alerts().isEmpty());
        assertTrue(levels.isEmpty());
        assertTrue(values.get(SkyblockXp.SESSION).isEmpty());
        assertEquals(50L, values.get(SkyblockXp.PROGRESS).orElseThrow());
    }

    @Test
    void tabRiseBeforeGainTriggersOnce() {
        enter();
        tab(" SB Level: [6] 98/100 XP");
        tab(" SB Level: [7] 3/100 XP");
        assertEquals(List.of(Map.of("level", 7L, "session_levels", 1L)), levels);
        assertTrue(gains.isEmpty());
        gain("+5 SkyBlock XP (Collections) (3/100)");
        assertEquals(1, levels.size());
        assertEquals(1, gains.size());
        advance(3);
        assertEquals(List.of("title SkyBlock Level 7",
                "chat [SBU] +5 SkyBlock XP · Collections · 3/100 · Level 7!"), game.alerts());
    }

    @Test
    void inactiveOutsideSkyblockOrDisabled() {
        gain("+2 SkyBlock XP (Pet Score)");
        enter();
        settings.set(Setting.toggle("everyday.skyblock_xp.enabled", true), false);
        game.kernel().features().refresh();
        gain("+3 SkyBlock XP (Collections)");
        advance(5);
        assertTrue(game.alerts().isEmpty());
        assertTrue(gains.isEmpty());
        assertTrue(values.get(SkyblockXp.SESSION).isEmpty());
    }

    private void connect(int profile) {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        enter();
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: P" + profile), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + profile), false));
    }

    @Test
    void sessionSurvivesAWarpButNotAProfileSwitch() {
        connect(1);
        gain("+5 SkyBlock XP (Collections) (98/100)");
        gain("+5 SkyBlock XP (Fairy Souls) (3/100)");
        connect(1);
        assertEquals(10L, values.get(SkyblockXp.SESSION).orElseThrow());
        assertEquals(1L, values.get(SkyblockXp.LEVEL_UPS).orElseThrow());
        gain("+2 SkyBlock XP (Pet Score) (5/100)");
        assertEquals(12L, gains.getLast().get("session"));
        connect(2);
        assertTrue(values.get(SkyblockXp.SESSION).isEmpty());
        gain("+1 SkyBlock XP (Pet Score) (6/100)");
        assertEquals(1L, gains.getLast().get("session"));
    }
}
