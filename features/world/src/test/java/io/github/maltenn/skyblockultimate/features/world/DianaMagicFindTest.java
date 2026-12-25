package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaMagicFind.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DianaMagicFindTest {
    @TempDir Path folder;
    private static final ValueKey<String> MESSAGE = ValueKey.of("sbu.alert.line", String.class);
    private static final Setting<Boolean> ENABLED = Setting.toggle("world.diana_magic_find.enabled", true);
    private final List<Map<String, Object>> events = new ArrayList<>();
    private long now = 1750000000000L;
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    private void setup(boolean all) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("world.diana_magic_find"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), all ? module : only);
        game.showEveryCard();
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        game.services().triggers().listen(DROP, events::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/17/26 mini1A"))));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertFalse(game.alerts().stream().anyMatch(s -> s.startsWith("chat ")));
    }

    private void profile(String name, int id) {
        for (String line : List.of("You are playing on profile: " + name,
                "Profile ID: 00000000-0000-0000-0000-00000000000" + id))
            game.accept(new Facts.Chat(GameText.of(line), false, List.of()));
    }

    private String hud(boolean expanded) {
        game.hud().setExpanded(expanded);
        var canvas = new TextCanvas(200, 100);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    private void fire(Map<String, Object> fields) {
        game.services().triggers().fire(Id.of("drop.rare"), fields);
    }

    private void drop(String name, long mf) {
        fire(Map.of("item", name, "magic_find", mf, "count", 1L, "lootshare", false));
    }

    @Test
    void simulatorDropsAndScope() {
        setup(false);
        var observed = new ArrayList<Long>();
        game.services().triggers().listen(DROP, ignored -> observed.add(values.get(LAST).orElseThrow()));
        // Parsed drop.rare fields for SBO simulator lines with and without the star.
        drop("Enchanted Book (Chimera 1)", 566);
        drop("Daedalus Stick", 483);
        drop("Minos Relic", 483);
        drop("Crown of Greed", 251);
        drop("Hilt of Revelations", 251);
        assertEquals(List.of(566L, 483L, 483L, 251L, 251L), observed);
        assertEquals(Map.of("reward", "chimera", "name", "Chimera", "magic_find", 566L,
                "best", 566L, "average", 566.0, "drops", 1L, "lootshare", false, "record", false),
                events.getFirst());
        assertEquals(566L, values.get(BEST).orElseThrow());
        assertEquals(406.8, values.get(AVERAGE).orElseThrow());
        assertEquals("hilt", values.get(REWARD).orElseThrow());
        String text = hud(false);
        assertTrue(text.contains("Magic Find") && text.contains("This event"), text);
        assertTrue(text.contains("Chimera") && text.indexOf("Hilt") < text.indexOf("Chimera"), text);
        settings.set(ROWS, 1L);
        assertFalse(hud(true).contains("Chimera"));
        now += 124 * 3600000L;
        settings.set(SHOW_MISSING, true);
        assertTrue(values.get(LAST).isEmpty());
        assertTrue(hud(true).contains("none yet"));
        settings.set(SCOPE, "profile");
        assertEquals(251L, values.get(LAST).orElseThrow());
        assertTrue(hud(true).contains("All time"));
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        assertEquals(566L, values.get(BEST).orElseThrow());
    }

    @Test
    void termRollsOnDropAndSurvivesClockRollbackAndReload() {
        setup(false);
        drop("Chimera", 600);
        now += 124 * 3600000L;
        drop("Chimera", 450);
        assertEquals(450L, values.get(BEST).orElseThrow());
        now -= 124 * 3600000L;
        drop("Daedalus Stick", 500);
        fire(Map.of("item", "Chimera", "count", 3L));
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        assertEquals("stick", values.get(REWARD).orElseThrow());
        assertEquals(475.0, values.get(AVERAGE).orElseThrow());
        assertEquals("chimera", values.get(CARD).orElseThrow().rows().getFirst().reward().key);
        assertEquals(4L, events.getLast().get("drops"));
        settings.set(SCOPE, "profile");
        assertEquals(516.7, values.get(AVERAGE).orElseThrow());
        assertEquals(600L, values.get(BEST).orElseThrow());
    }

    @Test
    void gatesAndDisabledSource() {
        setup(false);
        for (String mode : List.of("dynamic", "combat_3")) {
            location(mode);
            drop("Chimera", 500);
        }
        location("hub");
        var ritual = values.publish(DianaCreatures.RITUAL);
        ritual.set(false);
        drop("Chimera", 500);
        ritual.clear();
        fire(Map.of());
        fire(Map.of("item", 1L));
        drop("Griffin Feather", 251);
        assertTrue(events.isEmpty());
        settings.set(RARE, false);
        assertTrue(hud(true).contains("Turn on Rare drops and restarts"));
        settings.set(RARE, true);
        drop("Chimera", 483);
        assertEquals(1, events.size());
        ritual.set(false);
        assertTrue(values.get(CARD).isEmpty());
        ritual.close();
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        drop("Chimera", 500);
        assertEquals(1, events.size());
        for (var key : List.of(LAST, REWARD, BEST, AVERAGE, CARD)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void sharesMissingAndExpansion() {
        setup(false);
        fire(Map.of("item", "Chimera", "magic_find", "bad"));
        assertEquals(-1L, events.getFirst().get("magic_find"));
        assertEquals(-1.0, events.getFirst().get("average"));
        assertTrue(values.get(BEST).isEmpty());
        for (int i = 0; i < 6; i++) drop("Chimera", i < 3 ? 500 : 534);
        fire(Map.of("item", "Chimera", "magic_find", 999, "count", 2, "lootshare", true));
        assertEquals(7L, events.getLast().get("drops"));
        assertEquals(false, events.getLast().get("record"));
        assertEquals(534L, values.get(LAST).orElseThrow());
        assertFalse(hud(false).contains("Trend"));
        String text = hud(true);
        assertTrue(text.contains("last 534 · best 534"), text);
        assertTrue(text.contains("avg 517 · 7 drops · 2 shared"), text);
        assertTrue(text.contains("Trend +34"), text);
    }

    @Test
    void profileRecordsAndExpiry() {
        setup(false);
        profile("Apple", 1);
        settings.set(SOUND, true);
        settings.set(DianaMagicFind.RECORD_LINE, true);
        for (long mf : List.of(450L, 500L, 541L)) drop("Chimera", mf);
        assertTrue(values.get(MESSAGE).isEmpty());
        assertTrue(game.alerts().isEmpty());
        drop("Chimera", 566);
        assertEquals("Chimera: best Magic Find 566, was 541", values.get(MESSAGE).orElseThrow());
        assertEquals(List.of("sound PING"), game.alerts());
        assertTrue(values.get(CARD).orElseThrow().rows().getFirst().highlight());
        now += 10000;
        game.ticks(200);
        assertFalse(values.get(CARD).orElseThrow().rows().getFirst().highlight());
        settings.set(RECORD_LINE, false);
        drop("Chimera", 570);
        assertEquals(1, game.alerts().size());
        profile("Banana", 2);
        assertTrue(values.get(LAST).isEmpty());
        drop("Chimera", 480);
        profile("Apple", 1);
        assertEquals(570L, values.get(LAST).orElseThrow());
        assertFalse(values.get(CARD).orElseThrow().rows().getFirst().highlight());
    }

    @Test
    void damageStaysLocalAndOtherDianaFeaturesStayIndependent() {
        setup(true);
        var creatures = ValueKey.of("diana.creatures_session", Long.class);
        var count = values.get(creatures);
        drop("Chimera", 500);
        drop("Minos Relic", 600);
        assertEquals(count, values.get(creatures));
        assertTrue(values.get(DianaTimes.LAST).isEmpty());
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        game.services().trackers().tracker(Id.of("diana_magic_find")).setLabel("relic", "broken");
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        assertEquals(500L, values.get(BEST).orElseThrow());
    }

    @Test
    void cardGoesTenMinutesAfterTheLastDrop() {
        setup(false);
        assertTrue(values.get(RECENT).isEmpty());
        drop("Minos Relic", 483);
        assertTrue(values.get(RECENT).orElseThrow());
        now += 600_001;
        game.ticks(200);
        assertTrue(values.get(RECENT).isEmpty());
        assertTrue(values.get(CARD).isPresent(), "the details key still shows it");
    }

    @Test
    void oneRewardStartsOver() {
        setup(false);
        profile("Apple", 1);
        drop("Minos Relic", 483);
        drop("Daedalus Stick", 300);
        assertTrue(game.services().modCommands().run("magicfind reset").text().contains("like chimera"));
        assertEquals("Minos Relic starts over", game.services().modCommands().run("magicfind reset relic").text());
        assertEquals(300L, values.get(BEST).orElseThrow());
        location("dynamic");
        location("hub");
        profile("Banana", 2);
        profile("Apple", 1);
        assertEquals(300L, values.get(BEST).orElseThrow());
    }
}
