package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.command.HelpRegistry;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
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

class SlayerRewardsTest {
    private static final String PROFILE = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String HINT = " ➜ Talk to Maddox to claim your Wolf Slayer XP!";
    private static final String SLAIN = "NICE! SLAYER BOSS SLAIN!";
    private static final String UP = "LVL UP! ➜ Wolf Slayer LVL 3";
    private static final String LEVELS = "Wolf Slayer LVL Rewards";
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness harness;
    private Values values;
    private Settings settings;
    private final List<String> alerts = new ArrayList<>();
    private final List<Map<String, Object>> opened = new ArrayList<>();
    private final List<Map<String, Object>> claimed = new ArrayList<>();
    private final List<Map<String, Object>> gaps = new ArrayList<>();

    @BeforeEach
    void start() {
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = harness.kernel().services().get(Values.class);
        settings = harness.kernel().services().get(Settings.class);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        island("hub");
        values.observe(Id.of("sbu.alert.line"), line -> line.ifPresent(text -> alerts.add(text.toString())));
        var triggers = harness.services().triggers();
        triggers.listen(Id.of("slayer.rewards_unclaimed"), opened::add);
        triggers.listen(Id.of("slayer.rewards_claimed"), claimed::add);
        triggers.listen(Id.of("slayer.no_quest"), gaps::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
        assertTrue(harness.alerts().stream().noneMatch(s -> s.startsWith("chat ")));
    }

    private void island(String island) {
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) {
        harness.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void sidebar(String progress) {
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("Slayer Quest"), GameText.of("Sven Packmaster IV"), GameText.of(progress))));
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

    @Test
    void marksFollowTitleAndClaimsWithoutCachingSlotState() {
        var button = item(10, "Boss Leveling Rewards", "Click to view!");
        open(LEVELS, item(10, "Wolf I", "Click to claim!"));
        assertTrue(decoration(open("Sven Packmaster", button), 10).isPresent());
        assertTrue(decoration(open("Revenant Horror", button), 10).isEmpty());
        assertTrue(decoration(open("Sven Packmaster", button), 10).isPresent());
        open(LEVELS, item(10, "Wolf I", ""));
        assertTrue(decoration(open("Sven Packmaster", button), 10).isEmpty());
    }

    private Optional<SlotDecoration> decoration(Menu menu, int slot) {
        return harness.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    @Test
    void lateIdentificationAndEmptyFirstFrame() {
        chat(HINT);
        chat(HINT);
        assertEquals(1L, values.get(SlayerRewards.PENDING).orElseThrow());
        assertEquals(List.of(Map.of("type", "wolf", "source", "chat")), opened);
        chat(PROFILE);
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17");
        assertTrue(values.get(SlayerRewards.LINES).isEmpty());
        chat(PROFILE);
        assertEquals("wolf", values.get(SlayerRewards.LINES).orElseThrow());
        assertEquals(1, opened.size());
        harness.accept(new Facts.MenuOpened(1, GameText.of(LEVELS), 54));
        assertTrue(claimed.isEmpty());
        harness.accept(new Facts.MenuContents(1, List.of(item(10, "Wolf III", "Already claimed!"))));
        harness.accept(new Facts.MenuClosed(1));
        assertEquals(List.of(Map.of("type", "wolf")), claimed);
        assertEquals(0L, values.get(SlayerRewards.PENDING).orElseThrow());
        assertTrue(values.get(SlayerRewards.LINES).isEmpty());
    }

    @Test
    void marksAcrossAllThreeMenusAndLiveSettings() {
        chat(PROFILE);
        Menu levels = open(LEVELS, item(10, "Wolf I", "Click to claim!"),
                item(11, "Wolf II", "Claimed"), item(12, "Wolf III", "Click to claim rewards!"));
        assertEquals(Map.of("type", "wolf", "levels", 2L, "source", "menu"), opened.getFirst());
        assertEquals(Optional.of(SlotDecoration.highlight(0x6060D394)), decoration(levels, 10));
        assertTrue(decoration(levels, 11).isEmpty());
        assertTrue(decoration(levels, 12).isPresent());
        assertTrue(SlayerRewards.content(values).toString().contains("2 levels to claim"));
        Menu boss = open("Sven Packmaster", item(10, "Boss Leveling Rewards", "Click to view!"));
        assertEquals(Optional.of(SlotDecoration.highlight(0x6060D394)), decoration(boss, 10));
        Menu main = open("Slayer", item(10, "Sven Packmaster", ""), item(11, "Revenant Horror", ""));
        assertEquals("!", decoration(main, 10).orElseThrow().text().orElseThrow());
        assertTrue(decoration(main, 11).isEmpty());
        settings.set(SlayerRewards.MENU_MARKS, false);
        assertTrue(decoration(main, 10).isEmpty());
        settings.set(SlayerRewards.MENU_MARKS, true);
        settings.set(SlayerRewards.COLOR, "112233");
        assertEquals(0x60112233, decoration(main, 10).orElseThrow().highlight().orElseThrow());
        settings.set(SlayerRewards.COLOR, "AA012345");
        assertEquals(0xAA012345, decoration(main, 10).orElseThrow().highlight().orElseThrow());
        settings.set(SlayerRewards.COLOR, "zzzzzz");
        assertEquals(0x6060D394, decoration(main, 10).orElseThrow().highlight().orElseThrow());
        chat(UP);
        assertTrue(SlayerRewards.content(values).toString().contains("1 level to claim"));
        chat(UP);
        assertTrue(decoration(main, 10).isEmpty());
        chat(HINT);
        assertTrue(decoration(main, 10).isPresent());
        settings.set(Setting.toggle("combat.slayer_rewards.enabled", true), false);
        harness.kernel().features().refresh();
        assertTrue(decoration(main, 10).isEmpty());
        assertTrue(values.get(SlayerRewards.PENDING).isEmpty());
        assertTrue(values.get(SlayerRewards.LINES).isEmpty());
    }

    @Test
    void bossPromptAndReturnOnce() {
        chat(PROFILE);
        island("combat_1");
        open("Sven Packmaster", item(10, "Boss Leveling Rewards", "Click to claim!"));
        assertEquals(Map.of("source", "menu", "type", "wolf"), opened.getFirst());
        harness.accept(new Facts.MenuClosed(1));
        chat(HINT.replace("Wolf", "Zombie"));
        island("hub");
        advance(5);
        island("combat_1");
        island("hub");
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17");
        chat(PROFILE);
        assertEquals(List.of("Slayer rewards waiting: Zombie, Wolf"), alerts);
        chat(HINT.replace("Wolf", "Vampire"));
        island("rift");
        assertEquals("Slayer rewards waiting: Vampire", alerts.getLast());
    }

    @Test
    void delayAndRewardHint() {
        chat(PROFILE);
        chat(HINT);
        sidebar("Slay the boss!");
        chat(SLAIN);
        advance(3);
        assertTrue(gaps.isEmpty());
        advance(1);
        assertEquals(List.of("Talk to Maddox · no slayer quest · claim Wolf levels"),
                alerts.stream().filter(s -> s.startsWith("Talk to Maddox")).toList());
        advance(6);
        assertEquals(List.of(Map.of("boss", "Sven Packmaster IV", "island", "hub",
                "reason", "slain", "rewards", true)), gaps);
        assertEquals(10L, values.get(SlayerRewards.GAP).orElseThrow());
        assertTrue(SlayerRewards.content(values).toString().contains(Ui.row("No quest for", "10s", Tone.WARNING).toString()));
        advance(290);
        assertTrue(SlayerRewards.content(values).toString().contains(Ui.row("No quest for", "5m", Tone.WARNING).toString()));
        assertTrue(values.get(Id.of("sbu.alert.line")).isEmpty());
    }

    @Test
    void autoSlayerAndSidebarRestart() {
        chat(SLAIN);
        advance(2);
        chat("SLAYER QUEST STARTED!");
        advance(4);
        chat("SLAYER QUEST FAILED!");
        sidebar("Slay the boss!");
        assertTrue(values.get(SlayerRewards.GAP).isPresent());
        sidebar("1/100 Combat XP");
        assertTrue(values.get(SlayerRewards.GAP).isEmpty());
        chat("SLAYER QUEST FAILED!");
        advance(5);
        assertTrue(values.get(SlayerRewards.GAP).isEmpty());
        assertTrue(gaps.isEmpty());
        assertTrue(alerts.isEmpty());
    }

    @Test
    void blockedIslandsAndReasonSettings() {
        for (String island : List.of("dungeon", "kuudra", "kuudras_hollow")) {
            island(island);
            chat(SLAIN);
            advance(5);
        }
        island("hub");
        settings.set(SlayerRewards.ON_FAIL, false);
        chat("SLAYER QUEST CANCELLED!");
        advance(5);
        settings.set(SlayerRewards.ON_KILL, false);
        chat(SLAIN);
        advance(5);
        assertTrue(gaps.isEmpty());
        assertTrue(alerts.isEmpty());
    }

    @Test
    void phoneAndDeadZone() {
        assertEquals(Element.EMPTY, SlayerRewards.content(values));
        assertTrue(values.get(SlayerRewards.PHONE).isEmpty());
        harness.services().setInventory(p -> p.test(DaggerAdviceTest.item("AATROX_BATPHONE")));
        chat("[NPC] Maddox: ✆ Hello?");
        assertEquals(20L, values.get(SlayerRewards.PHONE).orElseThrow());
        advance(8);
        assertEquals(12L, values.get(SlayerRewards.PHONE).orElseThrow());
        chat("✆ No answer.");
        advance(20);
        assertEquals(0L, values.get(SlayerRewards.PHONE).orElseThrow());
        assertEquals(Element.EMPTY, SlayerRewards.content(values));
        chat("There is no reception in here!");
        chat("SLAYER QUEST CANCELLED!");
        advance(4);
        assertEquals("Talk to Maddox · no slayer quest", alerts.getLast());
        island("combat_1");
        chat("SLAYER QUEST FAILED!");
        advance(4);
        assertEquals("Talk to Maddox · no slayer quest", alerts.getLast(), "The offer in chat is the only line");
        assertEquals("button [SBU] No slayer quest [Call Maddox]", harness.alerts().getLast());
        assertTrue(SlayerRewards.content(values).toString().contains(Ui.row("Phone", "Ready", Tone.SUCCESS).toString()));
        settings.set(SlayerRewards.HUD, false);
        assertEquals(Element.EMPTY, SlayerRewards.content(values));
    }

    @Test
    void maddoxIsOneDeliberatePressAndNeverMore() {
        var sent = new ArrayList<String>();
        var help = harness.services().helpOffers();
        help.setKey("H");
        harness.services().setInventory(p -> p.test(DaggerAdviceTest.item("AATROX_BATPHONE")));
        chat("SLAYER QUEST FAILED!");
        assertEquals(HelpRegistry.Result.NOTHING, help.press(sent::add), "Not before the quest is missed");
        advance(4);
        assertTrue(alerts.stream().noneMatch(line -> line.contains("slayer quest")), alerts.toString());
        advance(1);
        assertEquals(HelpRegistry.Result.SENT, help.press(sent::add));
        assertEquals(HelpRegistry.Result.NOTHING, help.press(sent::add));
        assertEquals(List.of("call slayer"), sent);
        chat("[NPC] Maddox: ✆ Hello?");
        chat("SLAYER QUEST STARTED!");
        advance(2);
        chat("SLAYER QUEST FAILED!");
        advance(4);
        assertTrue(help.next().isEmpty(), "The phone still rings");
        advance(20);
        assertEquals("Call Maddox", help.next().orElseThrow().button());
        chat("SLAYER QUEST STARTED!");
        assertTrue(help.next().isEmpty());
    }
}
