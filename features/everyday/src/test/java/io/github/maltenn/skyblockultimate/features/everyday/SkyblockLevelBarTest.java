package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.SkyblockLevelBar.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.hud.XpBar;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SkyblockLevelBarTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        settings.set(Setting.toggle("everyday.skyblock_xp.enabled", true), false);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("hub");
        profile("Apple", 1);
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
        assertEquals(List.of(), game.alerts());
    }

    private void island(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void profile(String name, int id) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + name), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + id), false));
    }

    private void tab(String name, String line) {
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""),
                List.of(GameText.of("Info"), GameText.of("Profile: " + name), GameText.of(line))));
    }

    private void gain(int xp) {
        game.accept(new Facts.Chat(GameText.of("+5 SkyBlock XP (Collections) (" + xp + "/100)"), true));
    }

    private static SlotItem item(int slot, String name, String... lines) {
        return new SlotItem(slot, "minecraft:book", null, 1, GameText.of(name),
                List.of(lines).stream().map(GameText::of).toList());
    }

    private void empty() {
        for (var key : List.of(LEVEL, PROGRESS, TO_NEXT, FRESH, SOURCE)) assertTrue(values.get(key).isEmpty());
        assertSame(Element.EMPTY, content(values));
    }

    private void reading(long level, long xp, String source) {
        assertEquals(level, values.get(LEVEL).orElseThrow());
        assertEquals(xp, values.get(PROGRESS).orElseThrow());
        assertEquals(100 - xp, values.get(TO_NEXT).orElseThrow());
        assertEquals(source, values.get(SOURCE).orElseThrow());
        assertEquals(!source.equals("saved"), values.get(FRESH).orElseThrow());
    }

    @Test
    void tabAndActionBarWorkWithoutXpFeature() {
        empty();
        tab("Apple", "SB Level: [302] 45/100 XP");
        reading(302, 45, "tab");
        gain(50);
        reading(302, 50, "action_bar");
        gain(98);
        gain(3);
        reading(303, 3, "action_bar");
        settings.set(Setting.toggle("everyday.skyblock_level_bar.enabled", true), false);
        game.kernel().features().refresh();
        empty();
    }

    @Test
    void fillsTheGamesBarOnlyWhereItsExperienceIsNotNeeded() {
        tab("Apple", "SB Level: [302] 45/100 XP");
        assertTrue(values.get(XpBar.VALUE).isEmpty());
        settings.set(SkyblockLevelBar.IN_XP_BAR, true);
        var full = new XpBar(302, 0.45f);
        assertEquals(full, values.get(XpBar.VALUE).orElseThrow());
        settings.set(SkyblockLevelBar.HUD, false);
        assertEquals(full, values.get(XpBar.VALUE).orElseThrow());
        game.accept(new Facts.MenuOpened(1, GameText.of("Anvil"), 54));
        game.accept(new Facts.MenuContents(1, List.of()));
        assertTrue(values.get(XpBar.VALUE).isEmpty());
        game.accept(new Facts.MenuClosed(1));
        assertEquals(full, values.get(XpBar.VALUE).orElseThrow());
        settings.set(SkyblockLevelBar.HIDE_RIFT_DUNGEONS, false);
        island("rift");
        assertTrue(values.get(XpBar.VALUE).isEmpty());
        island("hub");
        assertEquals(full, values.get(XpBar.VALUE).orElseThrow());
        settings.set(SkyblockLevelBar.IN_XP_BAR, false);
        assertTrue(values.get(XpBar.VALUE).isEmpty());
    }

    @Test
    void menusGiveLevelAndProgress() {
        settings.set(MENU, false);
        game.accept(new Facts.MenuOpened(1, GameText.of("SkyBlock Menu"), 54));
        game.accept(new Facts.MenuContents(1, List.of(item(17, "SkyBlock Leveling",
                "Your SkyBlock Level: [287]", "        24/100 XP"),
                item(18, "Booster Cookie", "Bits Available: 19,176"))));
        empty();
        settings.set(MENU, true);
        reading(287, 24, "menu");
        game.accept(new Facts.MenuClosed(1));
        game.accept(new Facts.MenuOpened(2, GameText.of("SkyBlock Leveling"), 54));
        game.accept(new Facts.MenuContents(2, List.of(item(1, "A", "Your level: 301"), item(2, "B", "5 XP"))));
        reading(287, 24, "menu");
        // Live recording 2026-12-14: the level is on the ranking icon, the XP on the next level's icon.
        game.accept(new Facts.MenuContents(2, List.of(
                item(4, "Your SkyBlock Level Ranking", "Classic Mode", "", "Your level: 399", "You have: 39,920 XP"),
                item(19, "Level 399", "Your Level", "", "Reward:", " +5 Health", "", "UNLOCKED"),
                item(20, "Level 400", "Next Level", "", "Rewards:", " Gold Level Prefix", "",
                        "Progress to Level Up:", "                          20/100 XP", "", "Click to view rewards!"))));
        reading(399, 20, "menu");
    }

    @Test
    void storedReadingIsPerProfileAndOptional() {
        tab("Apple", "SB Level: [302] 45/100 XP");
        gain(50);
        profile("Banana", 2);
        empty();
        profile("Apple", 1);
        reading(302, 50, "saved");
        settings.set(SAVED, false);
        empty();
        profile("Banana", 2);
        profile("Apple", 1);
        empty();
        settings.set(SAVED, true);
        reading(302, 50, "saved");
        tab("Apple", "SB Level: [6] 0/100 XP");
        reading(6, 0, "tab");
    }

    @Test
    void tabCanSwitchProfilesBeforeIdArrives() {
        tab("Apple", "SB Level: [302] 45/100 XP");
        tab("Banana", "SB Level: [320] 20/100 XP");
        profile("Banana", 2);
        reading(320, 20, "tab");
        profile("Apple", 1);
        reading(302, 45, "saved");
        profile("Banana", 2);
        reading(320, 20, "saved");
    }

    @Test
    void levelOnlyTabCompletesAndSavesAnEarlierGain() {
        gain(45);
        tab("Apple", "SB Level: [302]");
        reading(302, 45, "tab");
        profile("Banana", 2);
        empty();
        profile("Apple", 1);
        reading(302, 45, "saved");
    }

    @Test
    void hideOnlyAffectsCard() {
        gain(45);
        assertTrue(values.get(LEVEL).isEmpty());
        assertNotSame(Element.EMPTY, content(values));
        tab("Apple", "SB Level: [302]");
        reading(302, 45, "tab");
        island("rift");
        assertSame(Element.EMPTY, content(values));
        reading(302, 45, "tab");
        settings.set(HIDE_RIFT_DUNGEONS, false);
        assertNotSame(Element.EMPTY, content(values));
        settings.set(HUD, false);
        assertSame(Element.EMPTY, content(values));
        reading(302, 45, "tab");
    }
}
