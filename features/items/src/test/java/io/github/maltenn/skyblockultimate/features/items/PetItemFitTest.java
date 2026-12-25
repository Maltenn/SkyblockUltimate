package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PetItemFitTest {
    private static final String BOOST = "Held Item: Rare Combat Growth Boost";
    private static final String GRANTS = "Grants +45 Pet Growth from Combat.";
    private static final String NOTHING = "Does nothing at max level";
    private ReplayHarness game;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        warp(1);
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), () -> game.errors().toString());
    }

    private void warp(int server) {
        game.warp("mini" + server, "hub", "Apple", "00000000-0000-0000-0000-000000000001").ticks(2);
    }

    private static MenuItem pet(String name, String... lore) {
        return new MenuItem(10, "minecraft:player_head", Optional.of("PET"), 1, name, List.of(lore));
    }

    private static Optional<PetItemFit.Fit> fit(Optional<Long> sharing, String name, String... lore) {
        return PetItemFit.fit(pet(name, lore), sharing, true);
    }

    private static final Optional<Long> NONE = Optional.of(0L);

    @Test void aBoostOnAMaxedPet() {
        var fit = fit(NONE, "⭐ [Lvl 100] Enderman ✦", "Combat Pet", "", BOOST, GRANTS, "", "MAX LEVEL").orElseThrow();
        assertEquals(new PetItemFit.Fit(3, NOTHING, true, true), fit);
        assertFalse(fit(NONE, "[Lvl 100] Enderman", "Combat Pet", BOOST, GRANTS, "", "MAX LEVEL").orElseThrow().used());
        assertTrue(fit(NONE, "[Lvl 100] Bal", "Combat Pet", "Held Item: Hephaestus Urn", "MAX LEVEL", "").isPresent());
        // Still levelling, also a dragon past 100.
        assertTrue(fit(NONE, "[Lvl 98] Mole", "Mining Pet", "Held Item: Rare Mining Growth Boost").isEmpty());
        assertTrue(fit(NONE, "[Lvl 137] Golden Dragon", "Combat Pet", "Held Item: Epic Combat Growth Boost").isEmpty());
        assertTrue(fit(NONE, "[Lvl 100] Frog", "Foraging Pet", "Held Item: Minos Relic", "", "MAX LEVEL").isEmpty());
        assertTrue(fit(NONE, "[Lvl 100] Ghoul", "Combat Pet", "MAX LEVEL", "Click to despawn!").isEmpty());
        assertTrue(fit(NONE, "Rare Combat Growth Boost", BOOST, "MAX LEVEL").isEmpty());
    }

    @Test void aBoostStillFeedsSharedXp() {
        String[] lore = {"Combat Pet", BOOST, GRANTS, "", "MAX LEVEL"};
        assertTrue(fit(Optional.of(1L), "[Lvl 100] Enderman", lore).isEmpty());
        var unknown = fit(Optional.empty(), "[Lvl 100] Enderman", lore).orElseThrow();
        assertEquals("At max level this only helps Exp Share", unknown.text());
        assertFalse(unknown.useless());
        // The Exp Share item only raises what this pet gets.
        assertEquals(NOTHING, fit(Optional.of(1L), "[Lvl 100] Lion", "Combat Pet", "Held Item: Exp Share", "", "MAX LEVEL")
                .orElseThrow().text());
    }

    @Test void onlyThePetThatIsOutHearsAboutAnEmptyPlace() {
        assertEquals("No pet item. A Mining Growth Boost adds XP",
                fit(NONE, "[Lvl 5] Snail", "Mining Pet", "Click to despawn!").orElseThrow().text());
        assertTrue(fit(NONE, "⭐ [Lvl 5] Snail", "Mining Pet", "Left-click to summon!").isEmpty());
        assertTrue(fit(NONE, "[Lvl 5] Parrot", "Alchemy Pet", "Click to despawn!").isEmpty());
        assertTrue(PetItemFit.fit(pet("[Lvl 5] Snail", "Mining Pet", "Click to despawn!"), NONE, false).isEmpty());
    }

    private static SlotItem slot(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:player_head", "PET", 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private void menu(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    private Menu page() {
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private List<Integer> marked() {
        return page().items().stream().filter(item -> game.services().slotOverlays().menuSlotDecoration(item, page())
                .flatMap(d -> d.corner()).filter("!"::equals).isPresent()).map(MenuItem::slot).toList();
    }

    private List<String> notes(int slot) {
        return game.services().tooltips().menuLines(page(), page().item(slot).orElseThrow()).stream()
                .map(l -> l.line().text()).toList();
    }

    private void pets() {
        menu("(1/3) Pets", slot(10, "[Lvl 100] Enderman", "Combat Pet", BOOST, GRANTS, "", "MAX LEVEL"),
                slot(11, "[Lvl 100] Scatha", "Mining Pet", BOOST, GRANTS, "", "MAX LEVEL", "Click to despawn!"),
                slot(12, "⭐ [Lvl 100] Rabbit", "Farming Pet", BOOST, GRANTS, "", "MAX LEVEL"));
    }

    @Test void marksFollowWhatExpSharingSaysAndSurviveAWarp() {
        var settings = game.kernel().services().get(Settings.class);
        pets();
        assertEquals(List.of(), marked(), "Exp Sharing was never opened");
        assertEquals(List.of("At max level this only helps Exp Share"), notes(10));
        menu("Exp Sharing", slot(30, "[Lvl 20] Giraffe"), slot(31, "No pet in slot"), slot(32, "No pet in slot"));
        pets();
        assertEquals(List.of(), marked());
        assertEquals(List.of(), notes(10));
        menu("Exp Sharing", slot(30, "No pet in slot"), slot(31, "No pet in slot"), slot(32, "No pet in slot"));
        pets();
        assertEquals(List.of(11, 12), marked(), "the pet that is out and the favourite");
        assertEquals(List.of(NOTHING), notes(10));
        settings.set(PetItemFit.EVERY, true);
        assertEquals(List.of(10, 11, 12), marked());
        settings.set(PetItemFit.MARKS, false);
        assertEquals(List.of(), marked());
        settings.set(PetItemFit.MARKS, true);
        warp(2);
        pets();
        assertEquals(List.of(10, 11, 12), marked());
        menu("SkyBlock Menu", slot(10, "[Lvl 100] Enderman", BOOST, "MAX LEVEL"));
        assertEquals(List.of(), marked());
    }

    @Test void theRecordedPets() {
        var useless = new TreeSet<String>();
        boolean[] open = {false};
        Recording.read(Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz")).facts().forEach(f -> {
            if (f.fact() instanceof Facts.MenuOpened menu) open[0] = menu.title().plain().endsWith(" Pets");
            if (!open[0] || !(f.fact() instanceof Facts.MenuContents contents)) return;
            for (var item : contents.items()) {
                var lore = new ArrayList<String>();
                item.lore().forEach(line -> lore.add(line.plain()));
                fit(NONE, item.name().plain(), lore.toArray(String[]::new)).filter(PetItemFit.Fit::useless)
                        .ifPresent(ignored -> useless.add(item.name().plain().replaceFirst(".*] ", "")));
            }
        });
        assertEquals(new TreeSet<>(List.of("Enderman ✦", "Rabbit", "Scatha ✦", "Squid", "Giraffe", "Lion", "Monkey")), useless);
    }
}
