package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import java.util.OptionalLong;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SlayerWrongTest {
    private static final String SPIDER = "Dasher Spider";
    private static final String ZOMBIE = "Zombie Villager";
    private final List<String> arrivals = new ArrayList<>();
    private final List<Map<String, Object>> events = new ArrayList<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness harness;
    private Values values;
    private Settings settings;
    private int id;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = harness.kernel().services().get(Values.class);
        settings = harness.kernel().services().get(Settings.class);
        settings.set(SlayerWrong.TITLE, true);
        settings.set(SlayerWrong.SOUND, true);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        island("hub");
        values.observe(Id.of("sbu.alert.line"), line -> line.ifPresent(text -> arrivals.add(text.toString())));
        for (String key : List.of("wrong_area", "wrong_target", "kills_not_counting", "need_quest")) {
            harness.services().triggers().listen(Id.of("slayer." + key), events::add);
        }
    }

    @AfterEach
    void healthy() {
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    private void quest(int xp) {
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Graveyard"),
                GameText.of("Slayer Quest"), GameText.of("Revenant Horror IV"), GameText.of(xp + "/2000 Combat XP"))));
    }

    private void end() {
        quest(100);
        chat("SLAYER QUEST COMPLETE!");
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Graveyard"))));
    }

    private void kill(String name, int count, boolean own) {
        for (int i = 0; i < count; i++) {
            Deaths.post(harness, new MobDied(++id, name, OptionalLong.empty(), List.of(), own));
        }
    }

    private void island(String island) {
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) {
        harness.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void advance(int seconds) {
        for (int i = 0; i < seconds; i++) {
            now = now.plusSeconds(1);
            harness.ticks(20);
        }
    }

    private static SlotItem item(int slot, String name, String lore) {
        return new SlotItem(slot, "minecraft:stone", null, 1, GameText.of(name), List.of(GameText.of(lore)));
    }

    private Menu open(String title, SlotItem... items) {
        harness.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        harness.accept(new Facts.MenuContents(1, List.of(items)));
        return harness.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private Optional<SlotDecoration> decoration(Menu menu, int slot) {
        return harness.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    @Test
    void arrivalAndCard() {
        settings.set(SlayerWrong.ARRIVAL, true);
        quest(100);
        assertTrue(values.get(SlayerWrong.STATE).isEmpty());
        assertEquals(Optional.of(true), values.get(SlayerWrong.AREA_OK));
        island("combat_1");
        assertEquals(Optional.of("wrong_area"), values.get(SlayerWrong.STATE));
        assertTrue(SlayerTracker.content(values).toString().contains("Quest mobs in"));
        settings.set(SlayerWrong.ROW, false);
        assertFalse(SlayerTracker.content(values).toString().contains("Quest mobs in"));
        island("hub");
        island("combat_1");
        assertEquals(1, arrivals.size());
        assertEquals(1, events.size());
    }

    @Test
    void arrivalIsSilentByDefaultButStillFires() {
        island("combat_1");
        quest(100);
        assertTrue(arrivals.isEmpty());
        assertEquals(1, events.size());
    }

    @Test
    void attributionCooldownAndExpiry() {
        quest(100);
        kill(SPIDER, 3, false);
        advance(3);
        assertTrue(events.isEmpty());
        kill(SPIDER, 2, true);
        advance(3);
        assertEquals(Optional.of("wrong_target"), values.get(SlayerWrong.STATE));
        assertEquals("spider", events.getFirst().get("mob_line"));
        assertTrue(harness.alerts().contains("sound WARNING"));
        assertTrue(harness.alerts().contains("chat [SBU] Revenant quest, but Dasher Spider counts for Tarantula"));
        assertTrue(harness.hovers().contains("2 kills, no progress · Tarantula mobs: Spider's Den · Burning Desert"));
        kill(SPIDER, 1, true);
        advance(32);
        assertEquals(1, events.size());
        assertEquals(1, harness.alerts().stream().filter("title Wrong slayer"::equals).count());
        assertTrue(values.get(SlayerWrong.STATE).isEmpty());
        assertEquals(Optional.of(3L), values.get(SlayerWrong.WRONG_KILLS));
    }

    @Test
    void stepAndUncounted() {
        quest(100);
        kill(ZOMBIE, 3, true);
        advance(1);
        quest(200);
        advance(3);
        assertTrue(events.isEmpty());
        kill(ZOMBIE, 3, true);
        advance(3);
        assertTrue(harness.alerts().contains("title Kills not counting"));
        assertEquals(Optional.of(3L), values.get(SlayerWrong.STREAK));
        quest(300);
        assertTrue(values.get(SlayerWrong.STATE).isEmpty());
    }

    @Test
    void noQuestAndGrace() {
        kill(ZOMBIE, 3, true);
        advance(3);
        settings.set(SlayerRewards.QUEST_REMINDER, false);
        end();
        kill("Crypt Ghoul", 2, true);
        advance(6);
        assertTrue(events.isEmpty());
        kill("Crypt Ghoul", 2, true);
        advance(3);
        assertTrue(harness.alerts().contains("title No slayer quest"));
        assertTrue(harness.alerts().contains("chat [SBU] Killing Revenant mobs without a quest"));
        assertEquals("slain", events.getFirst().get("reason"));
    }

    @Test
    void reminderSuppressesOnlyChat() {
        end();
        advance(6);
        harness.services().triggers().fire(Id.of("slayer.no_quest"), Map.of());
        kill("Crypt Ghoul", 2, true);
        advance(3);
        assertTrue(harness.alerts().contains("title No slayer quest"));
        assertFalse(harness.alerts().contains("chat [SBU] Killing Revenant mobs without a quest"));
        assertTrue(harness.alerts().contains("sound WARNING"));
        assertEquals(1, events.size());
    }

    @Test
    void ignored() {
        for (String id : List.of("dungeon", "garden", "kuudra", "kuudras_hollow")) {
            island(id);
            quest(100);
            kill(SPIDER, 3, true);
            advance(3);
            assertTrue(values.get(SlayerWrong.STATE).isEmpty());
            assertTrue(events.isEmpty());
        }
    }

    @Test
    void learnedAndSilent() {
        quest(100);
        harness.kernel().services().get(Trackers.class).tracker(Id.of("slayer_mobs"))
                .setLabel("Tarantula Broodfather|", "Cave Spider");
        settings.set(SlayerWrong.LEARNED, false);
        kill("Cave Spider", 2, true);
        advance(3);
        assertTrue(events.isEmpty());
        quest(200);
        advance(2);
        settings.set(SlayerWrong.LEARNED, true);
        settings.set(SlayerWrong.TITLE, false);
        settings.set(SlayerWrong.SOUND, false);
        settings.set(SlayerWrong.CHAT, false);
        kill("Cave Spider", 2, true);
        advance(3);
        assertEquals("spider", events.getFirst().get("mob_line"));
        assertTrue(harness.alerts().isEmpty(), harness.alerts().toString());
    }

    @Test
    void warningSwitches() {
        settings.set(SlayerWrong.WRONG_TARGET, false);
        quest(100);
        kill(SPIDER, 2, true);
        advance(3);
        settings.set(SlayerWrong.UNCOUNTED, false);
        kill(ZOMBIE, 3, true);
        advance(3);
        settings.set(SlayerWrong.NO_QUEST, false);
        end();
        advance(6);
        kill(ZOMBIE, 2, true);
        advance(3);
        assertTrue(events.isEmpty());
    }

    @Test
    void missingEndChatStillOpensGap() {
        quest(100);
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Graveyard"))));
        advance(6);
        kill("Crypt Ghoul", 2, true);
        advance(3);
        assertEquals("none", events.getFirst().get("reason"));
    }

    @Test
    void individualOutputs() {
        settings.set(SlayerWrong.COOLDOWN, 10L);
        quest(100);
        for (var output : List.of(SlayerWrong.TITLE, SlayerWrong.SOUND, SlayerWrong.CHAT)) {
            settings.set(output, false);
            int before = harness.alerts().size();
            kill(SPIDER, 2, true);
            advance(12);
            var batch = harness.alerts().subList(before, harness.alerts().size());
            assertEquals(output != SlayerWrong.TITLE, batch.contains("title Wrong slayer"));
            assertEquals(output != SlayerWrong.SOUND, batch.contains("sound WARNING"));
            assertEquals(output != SlayerWrong.CHAT, batch.contains("chat [SBU] Revenant quest, but Dasher Spider counts for Tarantula"));
            settings.set(output, true);
        }
        assertEquals(3, events.size());
    }

    @Test
    void marks() {
        var main = open("Slayer", item(10, "Bloodfiend", " Doesn't exist here! "), item(11, "Sven", "Click to slay!"));
        assertEquals(Optional.of(new SlotDecoration(Optional.of("✖"), 0xF7768E, java.util.OptionalInt.of(0x60F7768E))), decoration(main, 10));
        assertTrue(decoration(main, 11).isEmpty());
        var menu = open("Revenant Horror", item(10, "Revenant Horror IV", "Requires Combat Level XXV!"));
        assertEquals(Optional.of(SlotDecoration.highlight(0x60565F89)), decoration(menu, 10));
        settings.set(SlayerWrong.MENU_MARKS, false);
        assertTrue(decoration(menu, 10).isEmpty());
        assertTrue(decoration(main, 10).isEmpty());
    }

    @Test
    void killsAfterAnUnclaimedBossHaveNoQuest() {
        settings.set(SlayerRewards.QUEST_REMINDER, false);
        quest(100);
        chat("NICE! SLAYER BOSS SLAIN!");
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Graveyard"),
                GameText.of("Slayer Quest"), GameText.of("Revenant Horror IV"), GameText.of("Boss slain!"))));
        advance(6);
        kill("Crypt Ghoul", 2, true);
        advance(3);
        assertEquals(Optional.of("no_quest"), values.get(SlayerWrong.STATE));
        assertEquals(1, events.size());
        assertEquals("slain", events.getFirst().get("reason"));
    }

}
