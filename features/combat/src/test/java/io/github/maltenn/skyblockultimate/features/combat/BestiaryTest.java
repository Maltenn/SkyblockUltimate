package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.combat.Bestiary.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class BestiaryTest {
    private ReplayHarness game;
    private Instant now = Instant.EPOCH;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "mining_3", null));
        profile(1);
    }

    private void profile(int id) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1" + id), false));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void tab(String s) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of("Bestiary:"), GameText.of(" " + s))));
    }

    private void menu(String name, String... lore) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Bestiary ➜ Spider's Den"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(10, "minecraft:stone", null, 1,
                GameText.of(name), java.util.Arrays.stream(lore).map(GameText::of).toList()))));
    }

    private String panel() {
        var panels = game.services().menuPanels();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var text = new StringBuilder();
        panels.drawList().replay(new Painter() {
            public void text(String s, float x, float y, TextStyle style, int color, TextShadow shadow) { text.append(s); }
            public void fillRect(float x, float y, float w, float h, float radius, int color) {}
            public void strokeRect(float x, float y, float w, float h, float line, float radius, int color) {}
            public void item(String id, float x, float y, float size) {}
            public void pushClip(float x, float y, float w, float h) {}
            public void popClip() {}
            public void pushTransform(float x, float y, float scale) {}
            public void popTransform() {}
        });
        return text.toString();
    }

    @Test
    void liveAndProfile() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("bestiary.tier_up"), events::add);
        menu("Cave Spider V", "Kills: 9", "Overall Progress: 9%", "9/100");
        tab("Cave Spider 5: 10/20");
        assertTrue(values.get(BestiaryCard.CARD).isEmpty());
        now = now.plusSeconds(30);
        tab("Cave Spider 5: 13/20");
        assertEquals(87, values.get(TO_MAX).orElseThrow());
        assertEquals(360d, values.get(PER_HOUR).orElseThrow());
        assertTrue(values.get(BestiaryCard.CARD).isPresent());
        settings.set(HUD, false);
        assertTrue(values.get(BestiaryCard.CARD).isEmpty());
        settings.set(HUD, true);
        assertTrue(events.isEmpty());
        tab("Cave Spider 6: 20/40");
        tab("Cave Spider 6: 21/40");
        assertEquals(1, events.size());
        assertTrue(game.alerts().isEmpty());
        now = now.plusSeconds(61);
        game.ticks(21);
        assertTrue(values.get(FAMILY).isEmpty());
        assertTrue(values.get(BestiaryCard.CARD).isEmpty());
        profile(2);
        assertEquals(0L, values.get(KNOWN_FAMILIES).orElseThrow());
        tab("Cave Spider 8: 100/200");
        assertEquals(1, events.size());
        profile(1);
        assertEquals(19L, values.get(CLOSEST_LEFT).orElseThrow());
    }

    @Test
    void mist() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m1A"), GameText.of("⏣ The Mist"))));
        tab("Ghost 21: 29,614/40,000");
        tab("Ghost 21: 29,615/40,000");
        assertEquals("Ghost", values.get(FAMILY).orElseThrow());
        assertTrue(values.get(BestiaryCard.CARD).isEmpty());
        settings.set(Setting.toggle("combat.ghosts.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(BestiaryCard.CARD).isPresent());
    }

    @Test
    void nearOnceAndMax() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("bestiary.near"), events::add);
        settings.set(NEAR, 5L);
        tab("Bat 1: 10/20");
        tab("Bat 1: 15/20");
        tab("Bat 1: 16/20");
        assertEquals(1, events.size());
        assertEquals("Bat · 5 kills to tier 2", values.get(Id.of("sbu.alert.line")).orElseThrow());
        tab("Bat 2: MAX");
        assertEquals(16, values.get(KILLS).orElseThrow());
        assertTrue(values.get(BestiaryCard.CARD).orElseThrow().family().complete());
        now = now.plusSeconds(11);
        game.ticks(21);
        assertTrue(values.get(BestiaryCard.CARD).isEmpty());
    }

    @Test
    void ranksAcrossAreasAndKeepsCurrentBonus() {
        menu("Bat III", "Kills: 15", "Progress to Tier IV: 75%", "15/20", "+54 ★ Magic Find");
        game.accept(new Facts.MenuClosed(1));
        game.accept(new Facts.MenuOpened(2, GameText.of("Fishing ➜ Spooky"), 54));
        game.accept(new Facts.MenuContents(2, List.of(new SlotItem(10, "minecraft:stone", null, 1,
                GameText.of("Squid II"), List.of(GameText.of("Kills: 10"),
                GameText.of("Progress to Tier III: 50%"), GameText.of("10/20"))))));
        settings.set(ROWS, 1L);
        assertEquals("Bat", values.get(CLOSEST).orElseThrow());
        String text = panel();
        assertTrue(text.contains("Bat III") && text.contains("Magic Find +54"), text);
        assertFalse(text.contains("Squid II"), text);
        assertTrue(text.contains("10 left to the next tiers"), text);
    }

    @Test
    void tierLineAndWidgetRemoval() {
        settings.set(TIER_LINE, true);
        tab("Bat 1: 9/10");
        tab("Bat 2: 10/20");
        assertEquals("Bat reached tier 2", values.get(Id.of("sbu.alert.line")).orElseThrow());
        assertTrue(game.alerts().isEmpty());
        assertTrue(values.get(BestiaryCard.CARD).isPresent());
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"))));
        assertTrue(values.get(BestiaryCard.CARD).isEmpty());
    }

    @Test
    void hints() {
        menu("Settings", "Overall Progress: HIDDEN");
        assertTrue(panel().contains("Show Overall Progress"), panel());
        menu("Bestiary Milestone CCCXX");
        assertTrue(panel().contains("Open an area"), panel());
        menu("Cave Spider V", "Kills: 10", "Progress to Tier VI: 50%", "10/20");
        assertFalse(panel().contains("/widget"), panel());
        assertTrue(panel().contains("Milestone 320"));
        settings.set(PANEL, false);
        game.ticks(21);
        assertEquals("", panel());
    }

    @Test
    void theWayToTheNextReward() {
        menu("Bestiary Milestone CCXCIII", "Total Tiers Unlocked: 2,937", "Progress to Milestone CCXCIV: 70%", "7/10");
        assertTrue(panel().contains("Milestone 300Mythic Codex"), panel());
        assertTrue(panel().contains("To go63 tiers"), panel());
        menu("Broodmother", "You haven't unlocked this Family yet!");
        assertTrue(panel().contains("Broodmother15 tiers · 100 kills"), panel());
        assertTrue(panel().contains("Open more areas"), panel());
        assertTrue(command("bestiary next").startsWith("Milestone 300 (Mythic Codex, +10 SkyBlock XP): 63 tiers\nSpider's Den: 15 tiers"),
                command("bestiary next"));
        assertEquals("", settings.get(MobHighlight.NAMES), "next is not a mob");
        game.accept(new Facts.MenuClosed(1));
        game.warp("mini9Z", "combat_3", "Pear", "691d6a3b-23ea-4541-80b5-771facc73b11");
        assertTrue(command("bestiary next").contains("63 tiers"));
        profile(2);
        assertTrue(command("bestiary next").startsWith("Open /bestiary once"));
    }

    private void family(String... variants) {
        var items = new ArrayList<SlotItem>();
        items.add(new SlotItem(4, "minecraft:stone", null, 1, GameText.of("Enderman V"),
                List.of(GameText.of("Kills: 10"), GameText.of("Progress to Tier VI: 50%"), GameText.of("10/20"))));
        for (String name : variants) {
            items.add(new SlotItem(9 + items.size(), "minecraft:stone", null, 1, GameText.of(name),
                    List.of(GameText.of("Kills: 10"))));
        }
        game.accept(new Facts.MenuOpened(2, GameText.of("Bestiary ➜ Enderman"), 54));
        game.accept(new Facts.MenuContents(2, items));
    }

    private List<MenuButtons.MenuButton> buttons() {
        return game.services().menuButtons().buttons(game.kernel().services().get(SkyblockState.class).menu());
    }

    private String command(String line) {
        return game.services().modCommands().run(line).text();
    }

    private boolean marked(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu)
                .flatMap(d -> d.corner()).filter("✓"::equals).isPresent();
    }

    private int boxes(String... names) {
        var seen = new ArrayList<Facts.SeenEntity>();
        for (String name : names) {
            double x = 3 * (seen.size() + 1);
            seen.add(new Facts.SeenEntity(seen.size() + 1, Facts.SeenEntity.MOB, null, x, 64, 3, .6, 2));
            seen.add(new Facts.SeenEntity(seen.size() + 1, Facts.SeenEntity.NAME_TAG, "[Lv50] " + name + " 200/200❤",
                    x, 66, 3, 0, 0));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, seen));
        return game.services().worldShapes().shapes().size();
    }

    @Test
    void oneClickOnAMobsPageHighlightsItAndItsVariants() {
        settings.set(MobHighlight.NAMES, "ghoul");
        menu("Enderman V", "Kills: 10", "Progress to Tier VI: 50%", "10/20");
        assertTrue(buttons().isEmpty(), "a list of many mobs has no single target");
        family("[Lv42] Enderman", "[Lv50] Nest Enderman");
        var button = buttons().getFirst();
        assertEquals("Highlight mob", button.label());
        assertEquals("sbu bestiary Enderman", button.command());
        assertFalse(marked(4));
        assertEquals("Highlighting Enderman where you can see it", command(button.command().substring(4)));
        assertEquals("ghoul, \"Enderman|Nest Enderman\"", settings.get(MobHighlight.NAMES));
        assertTrue(marked(4));
        assertEquals("Stop highlighting", buttons().getFirst().label());
        assertTrue(panel().contains("HighlightedEnderman"), panel());
        assertEquals(3, boxes("Enderman", "Nest Enderman", "Zealot", "Crypt Ghoul"));
        assertEquals("Enderman is no longer highlighted", command("bestiary enderman"));
        assertEquals("ghoul", settings.get(MobHighlight.NAMES));
        assertFalse(marked(4));
        settings.set(BUTTON, false);
        assertTrue(buttons().isEmpty());
    }

    @Test
    void commandPicksKnownMobsAndLearnsVariantsLater() {
        assertEquals("No Bestiary mobs highlighted. Example: /sbu bestiary Crypt Ghoul", command("bestiary"));
        assertTrue(command("bestiary Endermn").startsWith("Open the Bestiary page with Endermn once"));
        assertEquals("", settings.get(MobHighlight.NAMES));
        menu("Enderman V", "Kills: 10", "Progress to Tier VI: 50%", "10/20");
        assertEquals(List.of("bestiary Enderman"), game.services().modCommands().suggest("bestiary end"));
        command("bestiary Enderman");
        assertEquals("\"Enderman\"", settings.get(MobHighlight.NAMES));
        assertTrue(marked(10));
        settings.set(MARKS, false);
        assertFalse(marked(10));
        family("[Lv50] Nest Enderman");
        assertEquals("\"Enderman|Nest Enderman\"", settings.get(MobHighlight.NAMES));
        assertEquals("Highlighted: Enderman", command("bestiary"));
        profile(2);
        assertEquals("Enderman is no longer highlighted", command("bestiary Enderman"), "off works where it is unknown");
        settings.set(MobHighlight.NAMES, "ghoul, \"Bat\"");
        assertEquals("No Bestiary mobs highlighted anymore", command("bestiary off"));
        assertEquals("ghoul", settings.get(MobHighlight.NAMES));
    }

    /** The Bestiary is read in the Hub, the mob picked where it lives. */
    @Test
    void variantsAreKnownAfterAWarp() {
        family("[Lv42] Enderman", "[Lv50] Nest Enderman");
        game.warp("mini9Z", "combat_3", "Pear", "691d6a3b-23ea-4541-80b5-771facc73b11");
        command("bestiary Enderman");
        assertEquals("\"Enderman|Nest Enderman\"", settings.get(MobHighlight.NAMES));
    }

    @Test
    void saysWhenHighlightingIsOff() {
        menu("Bat III", "Kills: 15", "Progress to Tier IV: 75%", "15/20");
        settings.set(Setting.toggle("combat.mob_highlight.enabled", true), false);
        assertTrue(command("bestiary bat").contains("Turn on Mob highlight"));
    }

    @Test
    void aWidgetBeforeTheProfileIdNeedsNoHintToAddIt() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "mining_3", null));
        tab("Cave Spider 5: 10/20");
        profile(2);
        menu("Cave Spider V", "Kills: 10", "Overall Progress: 9%", "10/100");
        assertFalse(panel().contains("/widget"), panel());
        assertTrue(panel().contains("Cave Spider"), panel());
    }

    /** Hypixel names the profile seconds after a warp, when the tab list has been read already. */
    @Test
    void theWidgetStaysKnownWhenTheProfileIsNamedLate(@TempDir Path fresh) {
        game = ReplayHarness.withServices(fresh, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "mining_3", null));
        tab("Cave Spider 5: 10/20");
        profile(1);
        menu("Cave Spider V", "Kills: 10", "Progress to Tier VI: 50%", "10/20");
        assertFalse(panel().contains("Add Bestiary"), panel());
        assertEquals(10L, values.get(CLOSEST_LEFT).orElseThrow());
    }
}
