package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.custom.RuleSpec;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PetPanelTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void tab(int level, String pet, String xp) {
        String label = " [Lvl " + level + "] ";
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Pet:"), new GameText(label + pet, label + "§6" + pet), GameText.of(" " + xp))));
    }

    private static SlotItem slot(int index, String name, String... lore) {
        return new SlotItem(index, "minecraft:player_head", "PET", 1, GameText.of(name),
                List.of(lore).stream().map(GameText::of).toList());
    }

    @Test
    void onlyTheActiveMenuSlotSuppliesDetailsAndNewerPartialUpdatesKeepThem() {
        game.accept(new Facts.MenuOpened(2, GameText.of("(1/3) Pets"), 54));
        SlotItem inactive = slot(10, "[Lvl 1] Bee", "COMMON PET", "Click to summon!");
        game.accept(new Facts.MenuContents(2, List.of(inactive)));
        assertTrue(values.get(PetPanel.NAME).isEmpty());
        game.accept(new Facts.MenuContents(2, List.of(inactive, slot(11, "[Lvl 7] Rabbit ✦",
                "Held Item: Green Bandana", "Progress to Level 8: 45.3%", "    303.5/670",
                "Click to despawn!", "EPIC PET"))));
        assertEquals("Rabbit", values.get(PetPanel.NAME).orElseThrow());
        assertEquals("EPIC", values.get(PetPanel.RARITY).orElseThrow());
        assertEquals(45.3, values.get(PetPanel.PERCENT).orElseThrow());
        tab(7, "Rabbit", "335/670 XP (50%)");
        assertEquals("LEGENDARY", values.get(PetPanel.RARITY).orElseThrow());
        assertEquals("Green Bandana", values.get(PetPanel.ITEM).orElseThrow());
        assertEquals(50, values.get(PetPanel.PERCENT).orElseThrow());
        game.accept(new Facts.MenuContents(2, List.of(inactive)));
        assertEquals("Rabbit", values.get(PetPanel.NAME).orElseThrow());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void reopenedLoadoutsUpdatesPetAndPanelFromTheActiveSlotOnly() {
        var title = GameText.of("(1/3) Loadouts");
        game.accept(new Facts.MenuOpened(1, title, 54));
        game.accept(new Facts.MenuContents(1, List.of(slot(21, "[Lvl 200] [132✦] Jade Dragon"))));
        assertEquals("Jade Dragon", values.get(PetPanel.NAME).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        game.accept(new Facts.MenuOpened(2, title, 54));
        chat("You equipped Loadout 2!");
        var active = slot(21, "[Lvl 100] Scatha ✦");
        game.accept(new Facts.MenuContents(2, List.of(slot(14, "[Lvl 1] Bee"), active)));
        assertEquals("Scatha", values.get(PetPanel.NAME).orElseThrow());
        assertEquals(100L, values.get(PetPanel.LEVEL).orElseThrow());
        assertTrue(PetPanel.content(values).toString().contains("Scatha"));
        chat("Autopet equipped your [Lvl 10] Bee! VIEW RULE");
        game.accept(new Facts.MenuContents(2, List.of(active)));
        assertEquals("Bee", values.get(PetPanel.NAME).orElseThrow());
    }

    @Test
    void aFavouritePetHasAStarInTheMenu() {
        game.accept(new Facts.MenuOpened(4, GameText.of("(1/3) Pets"), 54));
        game.accept(new Facts.MenuContents(4, List.of(slot(10, "⭐ [Lvl 95] Black Cat",
                "Held Item: Green Bandana", "Click to despawn!"))));
        assertEquals("Black Cat", values.get(PetPanel.NAME).orElseThrow());
        assertEquals(95L, values.get(PetPanel.LEVEL).orElseThrow());
        assertEquals("Green Bandana", values.get(PetPanel.ITEM).orElseThrow());
    }

    @Test
    void unrelatedMenuRefreshCannotReequipAPreviousPet() {
        game.accept(new Facts.MenuOpened(3, GameText.of("Pets"), 54));
        SlotItem rabbit = slot(10, "[Lvl 20] Rabbit", "Held Item: Green Bandana", "Click to despawn!", "EPIC PET");
        game.accept(new Facts.MenuContents(3, List.of(rabbit)));
        chat("Autopet equipped your [Lvl 10] Bee! VIEW RULE");
        game.accept(new Facts.MenuContents(3, List.of(rabbit, slot(12, "[Lvl 1] Pig"))));
        assertEquals("Bee", values.get(PetPanel.NAME).orElseThrow());
        assertTrue(values.get(PetPanel.ITEM).isEmpty());
    }

    @Test
    void chatSwitchesImmediatelyAndAnUnchangedTabDoesNotUndoIt() {
        List<Object> changes = new ArrayList<>();
        game.services().triggers().listen(Id.of("pet.changed"), fields -> changes.add(fields.get("name")));
        tab(12, "Bee", "200/1k XP");
        chat("Autopet equipped your [Lvl 125] [122✦] Golden Dragon! VIEW RULE");
        tab(12, "Bee", "200/1k XP");
        assertEquals(125L, values.get(PetPanel.LEVEL).orElseThrow());
        assertTrue(values.get(PetPanel.PERCENT).isEmpty());
        chat("You summoned your T-Rex ✦!");
        chat("You despawned your Golden Dragon!");
        assertEquals("T-Rex", values.get(PetPanel.NAME).orElseThrow());
        assertTrue(values.get(PetPanel.LEVEL).isEmpty());
        chat("You despawned your T-Rex ✦!");
        assertEquals(Element.EMPTY, PetPanel.content(values));
        assertEquals(List.of("Bee", "Golden Dragon", "T-Rex", ""), changes);
    }

    @Test
    void liveSamplesCrossLevelsAndIdleTimeExpiresTheEstimate() {
        tab(1, "Rabbit", "600/660 XP");
        now = now.plusSeconds(60);
        tab(2, "Rabbit", "60/730 XP");
        assertEquals(7_200L, values.get(PetPanel.RATE).orElseThrow());
        assertEquals(335L, values.get(PetPanel.ETA).orElseThrow());
        now = now.plusSeconds(181);
        game.ticks(100);
        assertTrue(values.get(PetPanel.ETA).isEmpty());
        now = now.plusSeconds(1);
        tab(2, "Rabbit", "120/730 XP");
        assertEquals(0L, values.get(PetPanel.RATE).orElseThrow());
    }

    @Test
    void warnsAndFiresRulesOnlyOnTheTransitionToMax() {
        game.services().custom().putRule(RuleSpec.parse("cap",
                "trigger pet.max_level if pet.xp_percent == 100 do sound ping"));
        List<Object> levels = new ArrayList<>();
        game.services().triggers().listen(Id.of("pet.level_up"), f -> levels.add(f.get("level")));
        tab(99, "Rabbit", "1,600,000/1.9M XP (84.8%)");
        tab(100, "Rabbit", "MAX LEVEL");
        chat("Autopet equipped your [Lvl 100] Rabbit! VIEW RULE");
        tab(100, "Ghoul", "MAX LEVEL");
        assertEquals(List.of(100), levels);
        game.ticks(20);
        assertEquals(List.of("sound PING", "chat [SBU] Rabbit reached max level. Switch pets to keep earning XP."),
                game.alerts());
        assertTrue(values.get(PetPanel.ETA).isEmpty());
    }

    @Test
    void anotherPetOfTheSameNameIsNoLevelUp() {
        List<Object> levels = new ArrayList<>();
        game.services().triggers().listen(Id.of("pet.level_up"), f -> levels.add(f.get("level")));
        tab(60, "Rabbit", "10/20k XP");
        chat("Autopet equipped your [Lvl 100] Rabbit! VIEW RULE");
        tab(100, "Rabbit", "MAX LEVEL");
        chat("Autopet equipped your [Lvl 60] Rabbit! VIEW RULE");
        tab(60, "Rabbit", "10/20k XP");
        chat("You summoned your Rabbit!");
        assertTrue(values.get(PetPanel.LEVEL).isEmpty());
        tab(100, "Rabbit", "MAX LEVEL");
        assertEquals(100L, values.get(PetPanel.LEVEL).orElseThrow());
        assertEquals(List.of(), levels);
        assertEquals(List.of(), game.alerts());
    }

    @Test
    void aReconnectCannotSaveTheOldTabUnderANewProfile() {
        chat("You are playing on profile: Apple");
        tab(15, "Rabbit", "10/1k XP");
        game.accept(new Facts.Connection(false));
        chat("You are playing on profile: Lemon");
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        assertTrue(values.get(PetPanel.NAME).isEmpty());
        chat("You are playing on profile: Apple");
        assertEquals("Rabbit", values.get(PetPanel.NAME).orElseThrow());
    }

    @Test
    void percentOnlyReadingsUseTheTableAndADragonCanPassLevel100() {
        tab(99, "Golden Dragon", "50%");
        now = now.plusSeconds(60);
        // A dragon hatches at level 101, and level 102 costs only 5,555.
        tab(102, "Golden Dragon", "0%");
        assertEquals(60L * (943_350 + 5_555), values.get(PetPanel.RATE).orElseThrow());
        assertEquals(119L, values.get(PetPanel.ETA).orElseThrow());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void restartRestoresOnlyTheMatchingProfileAndNeverCountsOfflineGains() {
        String id = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
        chat("You are playing on profile: Apple");
        chat(id);
        tab(51, "Blaze", "2,877.5/9.7k XP (29.7%)");
        game.services().flush();
        start();
        chat("You are playing on profile: Banana");
        assertTrue(values.get(PetPanel.NAME).isEmpty());
        chat("You summoned your Sheep!");
        chat("You are playing on profile: Apple");
        chat(id);
        assertEquals("Blaze", values.get(PetPanel.NAME).orElseThrow());
        assertEquals(29.7, values.get(PetPanel.PERCENT).orElseThrow());
        now = now.plusSeconds(90);
        tab(51, "Blaze", "3,138.4/9.7k XP (32.4%)");
        assertEquals(0L, values.get(PetPanel.RATE).orElseThrow());
        chat("You despawned your Blaze!");
        game.services().flush();
        start();
        chat(id);
        assertTrue(values.get(PetPanel.NAME).isEmpty());
        chat("You are playing on profile: Apple");
        chat("You are playing on profile: Banana");
        assertEquals("Sheep", values.get(PetPanel.NAME).orElseThrow());
    }

    @Test
    void replayFindsTheMaxedGhoulWithoutAnnouncingALevelUp() {
        List<PetReading> seen = new ArrayList<>();
        game.kernel().events().subscribe(Id.of("test.pet"), PetReading.class,
                io.github.maltenn.skyblockultimate.api.event.EventPriority.NORMAL, seen::add);
        game.play(Recording.read(Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz")));
        assertTrue(seen.stream().anyMatch(p -> p.name().equals("Ghoul") && p.max() && p.level() == 100
                && p.rarity() == Rarity.LEGENDARY && p.item() == null), seen.toString());
        assertTrue(seen.stream().anyMatch(p -> p.name().equals("Ghoul") && p.max() && "".equals(p.item())));
        assertTrue(game.alerts().stream().noneMatch(line -> line.contains("reached max level")));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void tableHasRarityOffsetsAndExtendedDragonCosts() {
        assertEquals(5_624_785, IntStream.range(1, 100).map(n -> PetLevels.cost("Bee", Rarity.COMMON, n)).sum());
        assertEquals(25_353_230, IntStream.range(1, 100).map(n -> PetLevels.cost("Bee", Rarity.LEGENDARY, n)).sum());
        assertEquals(175, PetLevels.cost("Bee", Rarity.UNCOMMON, 1));
        assertEquals(275, PetLevels.cost("Bee", Rarity.RARE, 1));
        assertEquals(440, PetLevels.cost("Bee", Rarity.EPIC, 1));
        assertEquals(100, PetLevels.cost("Bingo", Rarity.EPIC, 1));
        assertEquals(0, PetLevels.cost("Ender Dragon", Rarity.LEGENDARY, 100));
        assertEquals(1_886_700, PetLevels.cost("Golden Dragon", Rarity.LEGENDARY, 199));
        assertEquals(0, PetLevels.cost("Golden Dragon", Rarity.LEGENDARY, 200));
    }

    @Test
    void chatTellsANewHeldItem() {
        chat("Your pet is now holding Burnt Texts.");
        assertTrue(values.get(PetPanel.ITEM).isEmpty());
        tab(7, "Rabbit", "335/670 XP (50%)");
        chat("Your pet is now holding Combat Exp Boost.");
        assertEquals("Combat Exp Boost", values.get(PetPanel.ITEM).orElseThrow());
        tab(7, "Rabbit", "402/670 XP (60%)");
        assertEquals("Combat Exp Boost", values.get(PetPanel.ITEM).orElseThrow());
        assertEquals(60, values.get(PetPanel.PERCENT).orElseThrow());
        chat("You removed Combat Exp Boost from your pet!");
        assertEquals("", values.get(PetPanel.ITEM).orElseThrow());
        assertEquals("Rabbit", values.get(PetPanel.NAME).orElseThrow());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }
}
