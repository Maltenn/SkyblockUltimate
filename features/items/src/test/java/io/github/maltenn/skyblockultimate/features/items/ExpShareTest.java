package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.ExpShare.*;
import static io.github.maltenn.skyblockultimate.features.items.ExpShareView.State.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.AttributeLevels;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.features.items.ExpShareReading.Pet;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExpShareTest {
    private static final String EMPTY = "No pet in slot";
    private static final String FIRST = "[Lvl 20] Giraffe";
    private static final String LION = "[Lvl 5] Lion";
    private static final String MONKEY = "[Lvl 12] Monkey";
    private static final Election.Perk PERK = new Election.Perk("Sharing is Caring", "");
    private final List<Map<String, Object>> changes = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private long now = 12345;
    private static final ValueKey<String> ACTIVE_NAME = ValueKey.of("pet.name", String.class);

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().equals("items.exp_share_changed")) changes.add(fields);
        });
        warp(1);
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void warp(int profile) {
        game.warp("mini" + profile, "hub", profile == 1 ? "Apple" : "Pear",
                "00000000-0000-0000-0000-00000000000" + profile);
        game.ticks(2);
    }

    private void mayor(boolean on, boolean minister) {
        game.election(Optional.of(new Election.Snapshot(on ? "Diana" : "Cole", "", on ? List.of(PERK) : List.of(),
                minister ? Optional.of(new Election.Minister("Diana", PERK)) : Optional.empty(),
                1, Instant.EPOCH, List.of(), false)));
    }

    private void menu(String title, String... names) {
        List<SlotItem> slots = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            slots.add(new SlotItem(30 + i, "minecraft:player_head", null, 1, GameText.of(names[i]),
                    i == 0 ? List.of(GameText.of("Foraging Pet"), GameText.of("Held Item: Exp Share")) : List.of()));
        }
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, slots));
    }

    private ExpShareView view() {
        return values.get(VIEW).orElseThrow();
    }

    @Test void observedPatterns() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni PetStorageExpShare.kt", ExpSharePatterns.EMPTY);
        catalog.observed("SkyHanni MayorData.kt", ExpSharePatterns.PERK);
        for (var pattern : ExpSharePatterns.RECORDED) catalog.observed("Marc Pets menu recordings", pattern);
        for (var entry : catalog.entries()) {
            assertEquals(Confidence.OBSERVED, entry.confidence());
            for (String sample : entry.declared().examples()) {
                assertTrue(catalog.compiled(entry.declared()).matcher(sample).matches(), sample);
            }
        }
    }

    @Test void atomicPagesAndProfiles() {
        menu("(1/3) Pets", "[Lvl 100] Kuudra", LION, MONKEY);
        assertTrue(values.get(VIEW).isEmpty());
        menu("Exp Sharing", FIRST, EMPTY, EMPTY);
        assertEquals(1L, values.get(ExpShare.EARNING).orElseThrow());
        assertTrue(view().card(true, true).toString().contains("Kuudra shares on its own, Crimson Isle only"));
        assertEquals("at least 15%", view().rate(view().rows().getFirst().tenths()));
        assertTrue(view().missing().contains("Open Your Skills to add Taming"));
        assertTrue(values.get(RATE).isEmpty());
        menu("Exp Sharing", EMPTY, EMPTY);
        menu("Exp Sharing", EMPTY, "Locked", EMPTY);
        menu("Pets", MONKEY, EMPTY, EMPTY);
        assertEquals("Giraffe", values.get(PETS).orElseThrow());
        warp(1);
        assertEquals("Giraffe", values.get(PETS).orElseThrow());
        warp(2);
        assertTrue(values.get(VIEW).isEmpty());
        warp(1);
        assertTrue(view().kuudra());
        menu("Exp Sharing", EMPTY, EMPTY, EMPTY);
        assertEquals(Element.EMPTY, view().card(false, true));
        mayor(true, false);
        mayor(false, false);
        assertTrue(changes.isEmpty());
    }

    /** Our Pets menu recordings show a favourite as "⭐ [Lvl 100] Mosquito". */
    @Test void favouritesAreReadLikeOtherPets() {
        menu("(1/3) Pets", LION, "⭐ [Lvl 100] Kuudra", MONKEY);
        menu("Exp Sharing", "⭐ " + FIRST, LION, EMPTY);
        assertEquals("Giraffe", view().rows().getFirst().pet().name());
        assertEquals(20, view().rows().getFirst().pet().level());
        assertEquals("GIRAFFE", view().rows().getFirst().pet().type());
        assertTrue(view().kuudra());
    }

    @Test void perkTransitionsAndBaselines() {
        menu("Exp Sharing", FIRST, LION, MONKEY);
        assertTrue(values.get(DIANA).isEmpty());
        assertEquals(WAITING, view().rows().getLast().state());
        mayor(true, false);
        assertEquals(3L, values.get(ExpShare.EARNING).orElseThrow());
        mayor(false, true);
        assertTrue(changes.isEmpty());
        mayor(false, false);
        assertEquals(2L, values.get(ExpShare.OFF).orElseThrow());
        assertTrue(game.alerts().stream().anyMatch(s -> s.endsWith("Sharing is Caring ended: Lion and Monkey stopped sharing.")),
                game.alerts().toString());
        assertFalse(view().card(false, false).toString().contains("Lion"));
        assertTrue(view().card(false, true).toString().contains("Off until Diana"));
        warp(1);
        mayor(false, false);
        assertEquals(1, changes.size());
        game.election(Optional.empty());
        mayor(true, false);
        assertEquals(1, changes.size());
        game.kernel().settings().set(CHAT, false);
        mayor(false, false);
        var borrowed = values.publish(BORROWED);
        borrowed.set(true);
        assertEquals(true, values.get(DIANA).orElseThrow());
        assertEquals(3, changes.size());
        assertEquals(Map.of("active", true, "pets", "Lion and Monkey"), changes.getLast());
        assertEquals(1, game.alerts().stream().filter(s -> s.contains("Sharing is Caring")).count());
        game.kernel().settings().set(CHAT, true);
        game.election(Optional.empty());
        borrowed.set(false);
        assertTrue(values.get(DIANA).isEmpty());
        mayor(false, false);
        mayor(false, true);
        assertTrue(game.alerts().stream().anyMatch(s -> s.endsWith("Sharing is Caring started: Lion and Monkey started sharing.")));
    }

    @Test void jerrysBorrowedPerksStayUnknownUntilRead() {
        menu("Exp Sharing", FIRST, LION, MONKEY);
        var jerry = values.publish(ExpShare.JERRY_MAYOR);
        var borrowed = values.publish(BORROWED);
        jerry.set("");
        borrowed.set(false);
        game.election(Optional.of(new Election.Snapshot("Jerry", "", List.of(new Election.Perk("Perkpocalypse", "")),
                Optional.empty(), 1, Instant.EPOCH, List.of(), false)));
        assertTrue(values.get(DIANA).isEmpty());
        assertEquals(WAITING, view().rows().getLast().state());
        jerry.set("Diana");
        borrowed.set(true);
        assertEquals(true, values.get(DIANA).orElseThrow());
        jerry.set("");
        borrowed.set(false);
        assertTrue(values.get(DIANA).isEmpty());
        jerry.set("Paul");
        assertEquals(false, values.get(DIANA).orElseThrow());
        assertTrue(changes.isEmpty(), "opening the calendar is not a perk starting");
    }

    @Test void rateComponents() {
        mayor(true, false);
        menu("Exp Sharing", FIRST, LION, EMPTY);
        var attrs = values.publish(ATTR);
        attrs.set(attribute(false));
        assertTrue(values.get(RATE).isEmpty());
        menu("Your Skills", "Taming 0");
        assertEquals(25.0, values.get(RATE).orElseThrow());
        menu("Your Skills", "Taming XXIV");
        assertEquals(29.8, values.get(RATE).orElseThrow());
        assertEquals("14.8%", view().rate(view().rows().getLast().tenths()));
        game.accept(new Facts.Chat(GameText.of("  SKILL LEVEL UP Farming XXIV➜XXV"), false));
        assertEquals(29.8, values.get(RATE).orElseThrow());
        game.accept(new Facts.Chat(GameText.of("  SKILL LEVEL UP Taming XXIV➜XXV"), false));
        assertEquals(30.0, values.get(RATE).orElseThrow(), "the level counts before the menu is opened again");
        menu("Your Skills", "Taming LX");
        assertEquals(37.0, values.get(RATE).orElseThrow());
        attrs.set(attribute(true));
        assertEquals(40.0, values.get(RATE).orElseThrow());
        attrs.clear();
        assertTrue(values.get(RATE).isEmpty());
        assertEquals("at least 37%", view().rate(view().rows().getFirst().tenths()));
    }

    private static SkyblockItem pet(String type, double exp) {
        return ItemReader.read(Map.of("id", "PET", "petInfo", Map.of("type", type, "tier", "LEGENDARY", "exp", exp,
                "heldItem", "PET_ITEM_EXP_SHARE")), "[Lvl 5] " + type.charAt(0) + type.substring(1).toLowerCase(),
                List.of(), 1).orElseThrow();
    }

    /** One look at the menu with a Lion of this much XP. */
    private String look(double exp) {
        var menu = new Menu("exp_sharing", "Exp Sharing", Optional.empty(), 54, List.of(cell(30, "PET", LION),
                cell(31, null, EMPTY), cell(32, null, EMPTY)));
        game.services().menuPanels().update(new MenuContents(Optional.of(menu), List.of(pet("LION", exp))),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        return view().card(true, true).toString();
    }

    private void forage(int times) {
        for (int i = 0; i < times; i++) {
            now += 1000;
            game.kernel().events().post(new SkillXpGained("Foraging", 1000, java.util.OptionalDouble.empty(),
                    java.util.OptionalDouble.empty(), java.util.OptionalDouble.empty()));
        }
        game.ticks(120);
    }

    @Test void sharedXpIsWorkedOutThenCorrectedByTheMenu() {
        mayor(false, false);
        values.publish(ATTR).set(attribute(false));
        menu("Your Skills", "Taming 50");
        look(10_000);
        forage(5);
        assertTrue(values.get(PER_HOUR).isEmpty(), "no active pet, no share");
        values.publish(ACTIVE_NAME).set("Monkey");
        forage(40);
        // 1000 a second to a foraging pet, half more from Taming, a quarter of it shared.
        assertEquals(1_350_000, values.get(PER_HOUR).orElseThrow(), 60_000);
        assertTrue(view().card(false, true).toString().contains("~"), "nothing confirmed it yet");
        // 40 times 375 were expected. The menu shows half as much again.
        String card = look(10_000 + 22_500);
        assertTrue(card.contains("+22.5k XP"), card);
        forage(40);
        assertFalse(view().card(false, true).toString().contains("~"));
        assertEquals("1.5", game.services().trackers().tracker(io.github.maltenn.skyblockultimate.api.Id.of(
                "items.exp_share")).label("correction").orElseThrow());
        warp(1);
        assertFalse(view().rows().getFirst().flow().rough());
        game.election(Optional.of(new Election.Snapshot("Diana", "", List.of(new Election.Perk("Pet XP Buff", "")),
                Optional.empty(), 1, Instant.EPOCH, List.of(), false)));
        assertTrue(view().rows().getFirst().flow().rough(), "Diana's own pet XP is learned apart");
    }

    @Test void worthOfSkillXp() {
        assertEquals(1.0, ExpShareMeter.worth("Mining", "Mining").orElseThrow());
        assertEquals(1 / 3.0, ExpShareMeter.worth("Combat", "Mining").orElseThrow());
        assertEquals(1.5, ExpShareMeter.worth("Fishing", "Fishing").orElseThrow());
        assertEquals(0.5, ExpShareMeter.worth("Combat", "Fishing").orElseThrow());
        assertEquals(1 / 3.0, ExpShareMeter.worth("Mining", "Combat").orElseThrow());
        assertEquals(1 / 12.0, ExpShareMeter.worth("Mining", "Alchemy").orElseThrow());
        assertEquals(1.0, ExpShareMeter.worth("All", "Combat").orElseThrow());
        assertTrue(ExpShareMeter.worth("Mining", "Carpentry").isEmpty());
        assertEquals(Optional.of("Mining"), ExpShareMeter.skill("Mithril Golem"));
        assertEquals(Optional.of("All"), ExpShareMeter.skill("Precursor Drone"));
        assertEquals(Optional.empty(), ExpShareMeter.skill("Unheard Of"));
    }

    private static AttributeLevels attribute(boolean enabled) {
        return new AttributeLevels(Map.of("A", new AttributeLevels.Level("Why Not More", 3, 0, 0, enabled)), false, 1);
    }

    private static MenuItem cell(int slot, String id, String name) {
        return new MenuItem(slot, "minecraft:player_head", Optional.ofNullable(id), 1, name, List.of("Mining Mount"));
    }

    @Test void pairingChecksWholeListAndMarksOnlyDisabledPets() {
        var menu = new Menu("exp_sharing", "Exp Sharing", Optional.empty(), 54, List.of(cell(7, "COAL", "Coal"),
                cell(30, "PET", FIRST), cell(31, "PET", LION), cell(32, null, EMPTY)));
        SkyblockItem coal = ItemReader.read(Map.of("id", "COAL"), "Coal", List.of(), 1).orElseThrow();
        SkyblockItem first = item(FIRST, "GIRAFFE");
        SkyblockItem lion = item(LION, "LION");
        var matched = ExpShareReading.read(menu, List.of(coal, first, lion)).orElseThrow();
        assertTrue(matched.getFirst().boosted());
        assertEquals("Mining", matched.getFirst().skill());
        assertEquals(Optional.of(Rarity.LEGENDARY), matched.getLast().tier());
        for (var wrong : List.of(List.of(coal, first), List.of(coal, first, first))) {
            assertTrue(ExpShareReading.read(menu, wrong).orElseThrow().getFirst().tier().isEmpty());
        }
        mayor(false, false);
        game.services().menuPanels().update(new MenuContents(Optional.of(menu), List.of(coal, first, lion)),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        assertEquals(matched.getFirst(), view().rows().getFirst().pet());
        assertTrue(game.services().slotOverlays().menuSlotDecoration(menu.items().get(2), menu).orElseThrow().cornerOnly());
        assertTrue(game.services().slotOverlays().menuSlotDecoration(menu.items().getLast(), menu).isEmpty());
    }

    private static SkyblockItem item(String name, String type) {
        return ItemReader.read(Map.of("id", "PET", "petInfo", Map.of("type", type, "tier", "LEGENDARY",
                "heldItem", "PET_ITEM_EXP_SHARE")), name, List.of(), 1).orElseThrow();
    }

    @Test void activeTwinsCapsAndDamage() {
        var pet = new Pet(30, "Lion", "LION", Optional.of(Rarity.RARE), 5, "", "Combat");
        var twin = new Pet(31, "Lion", "LION", pet.tier(), 5, "", "Combat");
        var data = new ExpShareReading(List.of(pet), 100, 0, false);
        assertEquals(data, ExpShareReading.load(data.save()));
        assertEquals(ExpShareReading.NEW, ExpShareReading.load(data.save() + "damage"));
        assertEquals(ExpShareReading.NEW, ExpShareReading.load("broken"));
        assertEquals(ACTIVE, active(data, "RARE"));
        assertEquals(ExpShareView.State.EARNING, active(data, "EPIC"));
        assertEquals(ExpShareView.State.EARNING, active(new ExpShareReading(List.of(pet, twin), 1, 0, false), "RARE"));
        mayor(true, false);
        menu("Exp Sharing", "[Lvl 100] Giraffe", "[Lvl 100] Golden Dragon", "[Lvl 200] [122✦] Golden Dragon");
        assertEquals("Golden Dragon", view().rows().getLast().pet().name());
        assertEquals(List.of(MAXED, ExpShareView.State.EARNING, MAXED), view().rows().stream()
                .map(ExpShareView.Row::state).toList());
        assertTrue(view().card(true, true).toString().contains("Giraffe is maxed, slot wasted"));
    }

    private static ExpShareView.State active(ExpShareReading data, String tier) {
        return ExpShareView.of(data, Optional.of(true), Optional.empty(), "Lion", 5, tier).rows().getFirst().state();
    }
}
