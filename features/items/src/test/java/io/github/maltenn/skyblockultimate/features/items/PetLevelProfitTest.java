package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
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

class PetLevelProfitTest {
    private ReplayHarness game;
    private Settings settings;
    private Instant now = Instant.EPOCH;
    private final List<Map<String, Object>> triggers = new ArrayList<>();
    private final SkyblockItem whale = pet("BLUE_WHALE", 0);

    private static SkyblockItem pet(String type, int exp) {
        String json = """
                {"id":"PET","petInfo":{"type":"%s","tier":"LEGENDARY","exp":%s}}
                """.formatted(type, exp);
        return ItemReader.read(ItemReader.parseJson(json), "Unrelated", List.of(), 1).orElseThrow();
    }

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        game.prices().lowestBin("BLUE_WHALE;4", 1e6).lowestBin("BLUE_WHALE;4+100", 46e6)
                .averageBin("BLUE_WHALE;4+100", 45e6, 0);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("items.pet_maxed"), triggers::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), () -> game.errors().toString());
    }

    private List<String> lines(SkyblockItem item, boolean shift) {
        return game.services().tooltips().lines(item, shift).stream().map(TooltipLine::text)
                .filter(s -> s.contains("coins/XP") || s.contains(" XP to ") || s.startsWith("Buy ")
                        || s.startsWith("Sells for ") || s.startsWith("No level ")).toList();
    }

    @Test
    void progressAndMatchingRate() {
        assertEquals(List.of("Level 1 → 100: +42.7M · 1.68 coins/XP", "25.4M XP to level 100"), lines(whale, false));
        assertTrue(lines(pet("BLUE_WHALE", 12676615), false).contains("12.7M XP to level 100"));
        var values = game.session().values();
        var name = values.publish(ValueKey.of("pet.name", String.class));
        name.set("Blue Whale");
        values.publish(ValueKey.of("pet.rarity", String.class)).set("LEGENDARY");
        values.publish(ValueKey.of("pet.level", Long.class)).set(1L);
        values.publish(ValueKey.of("pet.xp_per_hour", Long.class)).set(3600000L);
        assertTrue(lines(whale, false).contains("25.4M XP to level 100 · 7h 2m"));
        name.set("Bee");
        assertTrue(lines(whale, false).contains("25.4M XP to level 100"));
    }

    @Test
    void maxAndBreakdown() {
        var max = pet("BLUE_WHALE", 25353230);
        assertTrue(lines(max, false).contains("Sells for ~43.7M after fees at level 100"));
        assertTrue(lines(max, true).contains("Buy 1.0M · Sell 45.0M (lowest 46.0M, usual 1d 45.0M) · fees 1.4M"));
        settings.set(PetLevelProfit.TOOLTIP, false);
        assertTrue(lines(max, true).isEmpty());
    }

    @Test
    void missingAndDragon() {
        var bee = pet("BEE", 0);
        assertTrue(lines(bee, false).isEmpty());
        assertTrue(lines(bee, true).contains("No level 100 price yet"));
        assertTrue(lines(ItemReader.read(ItemReader.parseJson("{\"id\":\"STONE\"}"), "Stone",
                List.of(), 1).orElseThrow(), true).isEmpty());
        game.prices().lowestBin("GOLDEN_DRAGON;4", 500e6).lowestBin("GOLDEN_DRAGON;4+100", 600e6)
                .lowestBin("GOLDEN_DRAGON;4+200", 900e6);
        var dragon = pet("GOLDEN_DRAGON", new PetLeveling("GOLDEN_DRAGON", Rarity.LEGENDARY).totalFor(150));
        var normal = lines(dragon, false);
        assertTrue(normal.getFirst().startsWith("Level 1 → 100: ~+"));
        assertTrue(normal.getLast().endsWith("XP to level 200"));
        assertTrue(lines(dragon, true).stream().anyMatch(s -> s.startsWith("Level 100 → 200:")));
    }

    private String panel(String type, SkyblockItem... items) {
        var menu = new Menu(type, "Pets", Optional.empty(), 54, List.of());
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(new MenuContents(Optional.of(menu), List.of(items)), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(240, 200);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    @Test
    void ranksPageAndPicksSeparately() {
        settings.set(PetLevelProfit.PANEL, true);
        assertTrue(panel("pets", pet("BEE", 0)).contains("Pets worth buying"));
        game.prices().lowestBin("REINDEER;4", 1e6).lowestBin("REINDEER;4+100", 30e6)
                .lowestBin("BEE;4", 1e6).lowestBin("BEE;4+100", 2e6);
        settings.set(PetLevelProfit.ROWS, 2L);
        String text = panel("pets", pet("BEE", 0), pet("REINDEER", 0), whale);
        assertTrue(text.contains("Pet leveling"), text);
        assertFalse(text.contains("Bee L"));
        assertFalse(text.contains("Flying Fish"));
        var sections = text.split("Pets worth buying");
        assertEquals(2, sections.length, text);
        assertTrue(sections[0].contains("Blue Whale L") && sections[0].indexOf("Blue Whale") < sections[0].indexOf("Reindeer"));
        // Patch 0.28 took Reindeer's doubled pet XP away: the same pet has the same rate in both lists.
        assertTrue(sections[1].contains("Blue Whale L") && sections[1].indexOf("Blue Whale") < sections[1].indexOf("Reindeer"));
        assertFalse(panel("unknown", whale).contains("Pet leveling"));
        settings.set(PetLevelProfit.PICKS, false);
        assertFalse(panel("pets", whale).contains("Pets worth buying"));
        settings.set(PetLevelProfit.PANEL, false);
        assertFalse(panel("pets", whale).contains("Pet leveling"));
    }

    /** Bought for 30M and worth 10M at level 100: that one is not worth buying, however few others are known. */
    @Test
    void aPetThatLosesCoinsIsNotWorthBuying() {
        settings.set(PetLevelProfit.PANEL, true);
        game.prices().lowestBin("REINDEER;4", 30e6).lowestBin("REINDEER;4+100", 10e6);
        String text = panel("pets", whale);
        assertTrue(text.contains("Pets worth buying"), text);
        assertFalse(text.contains("Reindeer"), text);
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private String draw(MenuContents contents) {
        var panels = game.services().menuPanels();
        panels.refresh();
        panels.update(contents, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(320, 300);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private void noTrainingValues() {
        var values = game.session().values();
        assertTrue(values.get(PetLevelProfit.FANN_XP).isEmpty());
        assertTrue(values.get(PetLevelProfit.FANN_LEVEL).isEmpty());
        assertTrue(values.get(PetLevelProfit.FANN_COINS_PER_XP).isEmpty());
        assertTrue(values.get(PetLevelProfit.FANN_XP_PER_BIT).isEmpty());
        assertTrue(values.get(PetLevelProfit.FANN_NET).isEmpty());
    }

    @Test
    void fannRepricesWithoutRepeatingAnOffer() {
        game.services().triggers().listen(Id.of("items.fann_offer"), triggers::add);
        var turbo = FannOfferTest.training("Turbo!", whale);
        String text = draw(turbo);
        assertTrue(text.contains("Fann") && text.contains("550k") && text.contains("Resale"), text);
        assertTrue(text.contains("Coins per Bit") && text.contains("0.04 coins/XP"), text);
        assertTrue(text.contains("Level 100 offer") && text.contains("1.77 coins/XP"), text);
        assertFalse(text.contains("Compared"));
        var values = game.session().values();
        assertEquals(550000L, values.get(PetLevelProfit.FANN_XP).orElseThrow());
        assertEquals(22795.5 / 550000, values.get(PetLevelProfit.FANN_COINS_PER_XP).orElseThrow());
        assertEquals(550000 / 5024.3, values.get(PetLevelProfit.FANN_XP_PER_BIT).orElseThrow());
        assertTrue(values.get(PetLevelProfit.FANN_NET).orElseThrow() > 0);
        assertEquals(Map.of("type", "Turbo!", "pet", "BLUE_WHALE", "coins", 22795.5, "bits", 5024.3,
                "xp", 550000L, "level", values.get(PetLevelProfit.FANN_LEVEL).orElseThrow().intValue()), triggers.getFirst());
        game.prices().lowestBin("BLUE_WHALE;4", 55e6);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertTrue(values.get(PetLevelProfit.FANN_NET).orElseThrow() < 0);
        assertTrue(draw(turbo).contains("-"));
        assertFalse(draw(turbo).contains("Level 100 offer"));
        assertEquals(1, triggers.size());
        assertFalse(draw(FannOfferTest.menu(List.of(), whale)).contains("Fann"));
        noTrainingValues();
        String compared = draw(FannOfferTest.training("Light", whale));
        assertTrue(compared.contains("Compared") && compared.contains("55k/day"), compared);
        assertTrue(compared.indexOf("Light") < compared.indexOf("Turbo!"));
        draw(turbo);
        assertEquals(2, triggers.size());
        String bee = draw(FannOfferTest.training("Turbo!", pet("BEE", 0)));
        assertFalse(bee.contains("Compared") || bee.contains("Resale"));
        assertTrue(bee.contains("Cost"));
        assertFalse(bee.contains("Level 100 offer"));
        assertEquals(3, triggers.size());
        assertFalse(panel("pets", whale).contains("Fann"));
        noTrainingValues();
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void fannSettingsFreeMaxAndIncompleteOffer() {
        settings.set(PetLevelProfit.PANEL, true);
        var light = FannOfferTest.training("Light", whale);
        settings.set(PetLevelProfit.FANN_COMPARE, false);
        draw(light);
        String free = draw(FannOfferTest.training("Free", whale));
        assertFalse(free.contains("Level 100 offer"));
        assertTrue(free.contains("Level") && free.contains("XP"));
        assertFalse(free.contains("Compared") || free.contains("Cost") || free.contains("Resale"));
        String capped = draw(FannOfferTest.training("Light", pet("BLUE_WHALE", 25353230 - 430000)));
        assertTrue(capped.contains("120k wasted") && capped.contains("→ 100"), capped);
        String max = draw(FannOfferTest.training("Light", pet("BLUE_WHALE", 25353230)));
        assertTrue(max.contains("Already max level") && !max.contains("coins/XP"), max);
        assertFalse(draw(FannOfferTest.menu(List.of(), whale)).contains("Fann"));
        noTrainingValues();
        String unknown = draw(FannOfferTest.training("Light"));
        assertTrue(unknown.contains("Cost") && !unknown.contains("Resale"));
        settings.set(PetLevelProfit.FANN, false);
        noTrainingValues();
        assertFalse(draw(light).contains("Fann"));
        assertTrue(panel("pets", whale).contains("Pet leveling"));
    }

    @Test
    void closingOrWarpingEndsTheTrainingSession() {
        game.services().triggers().listen(Id.of("items.fann_offer"), triggers::add);
        var light = FannOfferTest.training("Light", whale);
        draw(light);
        game.kernel().events().post(new MenuChanged(Optional.empty(), light.menu()));
        noTrainingValues();
        assertFalse(draw(new MenuContents(Optional.empty(), List.of())).contains("Fann"));
        draw(light);
        draw(FannOfferTest.training("Ultra", whale));
        assertEquals(3, triggers.size());
        game.warp("mini2A", "hub", "Pear", "00000000-0000-0000-0000-000000000003");
        noTrainingValues();
        assertFalse(draw(new MenuContents(Optional.empty(), List.of())).contains("Fann"));
        game.ticks(20);
        assertEquals(3, triggers.size());
        String fresh = draw(light);
        assertTrue(fresh.contains("Fann") && !fresh.contains("Compared"));
        assertEquals(4, triggers.size());
    }

    @Test
    void onlyKnownPetsAtCapOnce() {
        game.kernel().events().post(new InventorySnapshot(Map.of(0, whale, 1, pet("GOLDEN_DRAGON", 0))));
        chat("Your Blue Whale leveled up to level 99!");
        chat("Your Farming Skill leveled up to level 50!");
        chat("Your Mystery leveled up to level 100!");
        chat("Your Golden Dragon leveled up to level 100!");
        assertTrue(triggers.isEmpty());
        chat("Your Blue Whale leveled up to level 100!");
        chat("Your Blue Whale leveled up to level 100!");
        assertEquals(List.of(Map.of("pet", "Blue Whale", "tier", "LEGENDARY", "type", "BLUE_WHALE",
                "level", 100, "net", 43650000L, "gain", 42650000L)), triggers);
        assertEquals(List.of("chat [SBU] Blue Whale maxed: sells for ~43.7M after fees, +42.7M over level 1"), game.alerts());
        settings.set(PetLevelProfit.MAXED_TITLE, true);
        chat("Your Golden Dragon leveled up to level 200!");
        assertTrue(game.alerts().contains("title Golden Dragon maxed"));
    }

    /** Everything the feature said, lines included, as {@code line: text}. */
    private List<String> told() {
        String own = "items.pet_leveling ";
        return game.said().stream().filter(said -> said.startsWith(own))
                .map(said -> said.substring(own.length())).toList();
    }

    private void levelLines(long from) {
        settings.set(PetLevelProfit.LEVELS, true);
        settings.set(PetLevelProfit.LEVELS_FROM, from);
    }

    private void see(SkyblockItem... pets) {
        var slots = new java.util.HashMap<Integer, SkyblockItem>();
        for (var pet : pets) slots.put(slots.size(), pet);
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    private static String left(String type, int level) {
        var curve = new PetLeveling(type, Rarity.LEGENDARY);
        return Format.shortNumber(curve.totalFor(curve.cap()) - curve.totalFor(level)) + " XP to level " + curve.cap();
    }

    @Test
    void levelLinesAreOffAtFirstAndFollowTheirSettings() {
        see(whale);
        chat("Your Blue Whale leveled up to level 90!");
        assertTrue(told().isEmpty());
        levelLines(90);
        chat("Your Blue Whale leveled up to level 89!");
        assertTrue(told().isEmpty());
        chat("Your Blue Whale leveled up to level 90!");
        String at = "line: Blue Whale 90 · " + left("BLUE_WHALE", 90);
        assertEquals(List.of(at), told());
        chat("Your Blue Whale ✦ leveled up to level 91!");
        String above = "line: Blue Whale 91 · " + left("BLUE_WHALE", 91);
        assertEquals(List.of(at, above), told());
        settings.set(PetLevelProfit.LEVELS_FROM, 95L);
        chat("Your Blue Whale leveled up to level 92!");
        settings.set(PetLevelProfit.LEVELS, false);
        chat("Your Blue Whale leveled up to level 96!");
        assertEquals(List.of(at, above), told());
        assertTrue(triggers.isEmpty());
    }

    @Test
    void theMaximumIsToldOnceAndNeverAsALevel() {
        see(whale);
        levelLines(2);
        settings.set(PetLevelProfit.MAXED_TITLE, true);
        chat("Your Blue Whale leveled up to level 100!");
        chat("Your Blue Whale leveled up to level 100!");
        assertEquals(List.of("chat [SBU] Blue Whale maxed: sells for ~43.7M after fees, +42.7M over level 1",
                "title Blue Whale maxed"), game.alerts());
        chat("Your Mystery leveled up to level 100!");
        assertEquals(2, game.alerts().size());
        assertTrue(told().stream().noneMatch(said -> said.startsWith("line")), () -> told().toString());
    }

    @Test
    void aMaxedPetLeavesTheSharedLine() {
        see(whale);
        levelLines(2);
        settings.set(PetLevelProfit.MAXED_CHAT, false);
        chat("Your Blue Whale leveled up to level 99!");
        chat("Your Blue Whale leveled up to level 100!");
        chat("Your Squid leveled up to level 19!");
        assertEquals("line: Squid 19", told().getLast());
        assertEquals(2, told().size());
    }

    @Test
    void hundredIsAnOrdinaryLevelForATwoHundredPet() {
        see(pet("ROSE_DRAGON", 0));
        levelLines(100);
        chat("Your Rose Dragon leveled up to level 100!");
        now = now.plusSeconds(3);
        chat("Your Rose Dragon leveled up to level 199!");
        assertEquals(List.of("line: Rose Dragon 100 · " + left("ROSE_DRAGON", 100),
                "line: Rose Dragon 199 · " + left("ROSE_DRAGON", 199)), told());
        game.session().values().publish(ValueKey.of("pet.name", String.class)).set("Golden Dragon Egg");
        chat("Your Golden Dragon Egg leveled up to level 100!");
        assertTrue(triggers.isEmpty(), "an egg hatches at 100, it is not maxed");
        chat("Your Rose Dragon leveled up to level 200!");
        assertEquals(1, triggers.size());
    }

    @Test
    void gainsCloseTogetherShareOneLine() {
        see(whale, pet("BEE", 0));
        levelLines(10);
        chat("Your Blue Whale leveled up to level 40!");
        chat("Your Bee leveled up to level 12!");
        chat("Your Squid leveled up to level 9!");
        now = now.plusSeconds(2);
        chat("Your Blue Whale leveled up to level 41!");
        assertEquals("line: Bee 12 · Blue Whale 41", told().getLast());
        now = now.plusSeconds(2);
        chat("Your Blue Whale leveled up to level 42!");
        assertEquals("line: Blue Whale 42 · " + left("BLUE_WHALE", 42), told().getLast());
        assertEquals(4, told().size());
    }

    @Test
    void whatIsLeftNeedsACertainRarity() {
        var epic = ItemReader.read(ItemReader.parseJson("""
                {"id":"PET","petInfo":{"type":"BLUE_WHALE","tier":"EPIC","exp":0}}
                """), "Unrelated", List.of(), 1).orElseThrow();
        see(whale, epic);
        levelLines(2);
        chat("Your Blue Whale leveled up to level 40!");
        assertEquals("line: Blue Whale 40", told().getLast());
        var values = game.session().values();
        values.publish(ValueKey.of("pet.name", String.class)).set("Blue Whale");
        values.publish(ValueKey.of("pet.rarity", String.class)).set("LEGENDARY");
        values.publish(ValueKey.of("pet.xp_per_hour", Long.class)).set(1_000_000L);
        chat("Your Blue Whale leveled up to level 41!");
        String line = told().getLast();
        assertTrue(line.startsWith("line: Blue Whale 41 · " + left("BLUE_WHALE", 41) + " · 1d "), line);
    }

    @Test
    void warpsProfilesAndQuotesStayQuiet() {
        chat("You are playing on profile: Pear");
        chat("Profile ID: 00000000-0000-0000-0000-000000000003");
        see(whale);
        levelLines(2);
        chat("[MVP+] Someone: Your Blue Whale leveled up to level 50!");
        chat("Party > Someone: Your Blue Whale leveled up to level 50!");
        assertTrue(told().isEmpty());
        chat("Your Blue Whale leveled up to level 50!");
        assertEquals(1, told().size());
        game.warp("mini2A", "hub", "Pear", "00000000-0000-0000-0000-000000000003");
        game.ticks(20);
        assertEquals(1, told().size());
        chat("Your Blue Whale leveled up to level 51!");
        assertEquals("line: Blue Whale 51 · " + left("BLUE_WHALE", 51), told().getLast());
        chat("You are playing on profile: Apple");
        chat("Profile ID: 00000000-0000-0000-0000-000000000004");
        assertEquals(2, told().size());
        chat("Your Squid leveled up to level 19!");
        assertEquals("line: Squid 19", told().getLast(), "nothing of the other profile");
        chat("Your Blue Whale leveled up to level 52!");
        assertEquals("line: Squid 19 · Blue Whale 52", told().getLast());
    }

    @Test
    void petsSeenBeforeTheProfileIdAfterAWarpCount() {
        String id = "00000000-0000-0000-0000-000000000003";
        game.warp("mini1A", "hub", "Pear", id);
        levelLines(2);
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "hub", null));
        see(pet("BEE", 0));
        var values = game.session().values();
        values.publish(ValueKey.of("pet.name", String.class)).set("Blue Whale");
        values.publish(ValueKey.of("pet.rarity", String.class)).set("LEGENDARY");
        chat("You are playing on profile: Pear");
        chat("Profile ID: " + id);
        assertEquals(42650000L, values.get(PetLevelProfit.ACTIVE_GAIN).orElseThrow(), "the active pet is still known");
        chat("Your Blue Whale leveled up to level 90!");
        assertEquals("line: Blue Whale 90 · " + left("BLUE_WHALE", 90), told().getLast());
        now = now.plusSeconds(3);
        chat("Your Bee leveled up to level 12!");
        assertEquals("line: Bee 12 · " + left("BEE", 12), told().getLast());
        game.warp("mini3A", "hub", "Pear", id);
        chat("Your Bee leveled up to level 13!");
        assertEquals("line: Bee 13 · " + left("BEE", 13), told().getLast(), "and it was saved");
    }

    @Test
    void menuObservationsStayOnTheirProfile() {
        chat("You are playing on profile: Pear");
        chat("Profile ID: 00000000-0000-0000-0000-000000000003");
        settings.set(PetLevelProfit.PANEL, false);
        panel("pets", whale);
        chat("Your Blue Whale leveled up to level 100!");
        assertEquals(1, triggers.size());
        chat("You are playing on profile: Apple");
        chat("Profile ID: 00000000-0000-0000-0000-000000000004");
        chat("Your Blue Whale leveled up to level 100!");
        assertEquals(1, triggers.size());
    }

    @Test
    void activeWithoutTierStillFires() {
        game.session().values().publish(ValueKey.of("pet.name", String.class)).set("Blue Whale");
        chat("Your Blue Whale ✦ leveled up to level 100!");
        var data = triggers.getFirst();
        assertEquals("", data.get("tier"));
        assertEquals(0L, data.get("net"));
        assertEquals(0L, data.get("gain"));
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void activeAndMarketValues() {
        chat("You are playing on profile: Apple");
        chat("Profile ID: 00000000-0000-0000-0000-000000000004");
        var values = game.session().values();
        values.publish(ValueKey.of("pet.name", String.class)).set("Blue Whale");
        values.publish(ValueKey.of("pet.rarity", String.class)).set("LEGENDARY");
        values.publish(ValueKey.of("pet.level", Long.class)).set(1L);
        assertTrue(values.get(PetLevelProfit.ACTIVE_XP_LEFT).isEmpty());
        values.publish(ValueKey.of("pet.xp_percent", Double.class)).set(50.0);
        assertEquals(42650000L, values.get(PetLevelProfit.ACTIVE_GAIN).orElseThrow());
        assertEquals(42650000.0 / 25353230, values.get(PetLevelProfit.ACTIVE_PER_XP).orElseThrow());
        assertEquals(25353230L - new PetLeveling("BLUE_WHALE", Rarity.LEGENDARY).cost(1) / 2,
                values.get(PetLevelProfit.ACTIVE_XP_LEFT).orElseThrow());
        assertEquals("Blue Whale L", values.get(PetLevelProfit.BEST).orElseThrow());
        assertEquals(values.get(PetLevelProfit.ACTIVE_PER_XP), values.get(PetLevelProfit.BEST_PER_XP));
        game.prices().lowestBin("BLUE_WHALE;4", 2e6);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertEquals(41650000L, values.get(PetLevelProfit.ACTIVE_GAIN).orElseThrow());
        chat("You are playing on profile: Pear");
        chat("Profile ID: 00000000-0000-0000-0000-000000000003");
        assertTrue(values.get(PetLevelProfit.ACTIVE_GAIN).isEmpty());
        assertTrue(values.get(PetLevelProfit.ACTIVE_PER_XP).isEmpty());
        assertTrue(values.get(PetLevelProfit.ACTIVE_XP_LEFT).isEmpty());
    }
}
