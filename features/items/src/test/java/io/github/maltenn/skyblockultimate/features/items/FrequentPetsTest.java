package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuClick;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem.PetIdentity;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FrequentPetsTest {
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private static final String PEAR = "00000000-0000-0000-0000-000000000002";
    private static final UUID BEE = new UUID(1, 1), SQUID = new UUID(1, 2), LION = new UUID(1, 3), TWIN = new UUID(1, 4);
    private static final long DAY = 24L * 60 * 60 * 1000;

    private record Pet(UUID uuid, String name, int slot, boolean active) {}

    private Instant now = Instant.parse("2026-12-30T20:00:00Z");
    private ReplayHarness game;
    private int container;
    /** The next contents come for the menu that is already open. */
    private boolean reread;
    @TempDir Path folder;

    @BeforeEach void start() {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().equals(Id.of("items.frequent_pets"))).toList()));
        game.kernel().features().refresh();
        game.warp("mini1", "hub", "Apple", APPLE);
    }

    @AfterEach void clean() { assertEquals(List.of(), game.errors()); }

    private List<SkyblockItem> items = List.of();

    private void open(String title, boolean previous, boolean next, Pet... pets) {
        var slots = new ArrayList<SlotItem>();
        var full = new ArrayList<SkyblockItem>();
        for (Pet pet : pets) {
            slots.add(new SlotItem(pet.slot, "minecraft:player_head", "PET", 1, GameText.of(pet.name),
                    List.of(GameText.of(pet.active ? "Click to despawn!" : "Left-click to summon!"),
                            GameText.of("Shift Left-click to toggle as favorite!"), GameText.of("Right-click to convert to an item!")),
                    false, new PetIdentity(pet.uuid, Rarity.LEGENDARY, pet.active)));
            full.add(ItemReader.read(Map.of("id", "PET", "petInfo", Map.of("type", pet.name.replaceAll(".*] ", "").toUpperCase(),
                    "tier", "LEGENDARY", "uuid", pet.uuid.toString())), pet.name, List.of(), 1).orElseThrow());
        }
        if (previous) slots.add(new SlotItem(45, "minecraft:arrow", null, 1, GameText.of("Previous Page"), List.of()));
        if (next) slots.add(new SlotItem(53, "minecraft:arrow", null, 1, GameText.of("Next Page"), List.of()));
        items = full;
        if (!reread) {
            container++;
            game.accept(new Facts.MenuOpened(container, GameText.of(title), 54));
        }
        game.accept(new Facts.MenuContents(container, slots));
    }

    /** What the panel says, one line per pet, with the slot a click on it presses. */
    private List<String> rows() {
        var panels = game.services().menuPanels();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        panels.refresh();
        var size = panels.update(new MenuContents(menu, items), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        var rows = new ArrayList<String>();
        Optional<PanelPart> last = Optional.empty();
        for (float y = 0; y < size.height(); y++) {
            var part = panels.partAt(size.width() / 2, y);
            if (part.isPresent() && !part.equals(last)) {
                rows.add(part.get().tip().orElseThrow().name().substring(2) + " " + part.get().press().orElseThrow().slot());
            }
            last = part;
        }
        return rows;
    }

    private void equip(int slot, String name) {
        rows(); // the panel is drawn before anybody can click
        game.kernel().events().post(new MenuClick(slot, 0, now.toEpochMilli()));
        chat("You summoned your " + name + "!");
        now = now.plusSeconds(60);
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void page() {
        open("Pets", false, false, new Pet(BEE, "[Lvl 100] Bee", 10, false), new Pet(SQUID, "[Lvl 8] Squid", 11, false),
                new Pet(LION, "[Lvl 1] Lion", 12, false), new Pet(TWIN, "[Lvl 3] Lion", 13, false));
    }

    @Test void theMostEquippedPetComesFirst() {
        page();
        assertEquals(List.of(), rows(), "quiet until there is something to list");
        equip(11, "Squid");
        page();
        equip(13, "Lion");
        page();
        equip(13, "Lion");
        page();
        assertEquals(List.of("Lion 13", "Squid 11"), rows(), "the very pet, not its twin in slot 12");
    }

    @Test void onlyAnAnsweredClickCounts() {
        page();
        rows();
        chat("You summoned your Squid!");
        chat("Autopet equipped your [Lvl 100] Bee! VIEW RULE");
        game.kernel().events().post(new MenuClick(10, 1, 0));
        chat("You summoned your Bee!");
        game.kernel().events().post(new MenuClick(10, 0, 0));
        chat("You summoned your Squid!");
        game.kernel().events().post(new MenuClick(10, 0, 0));
        now = now.plusSeconds(10);
        chat("You summoned your Bee!");
        page();
        assertEquals(List.of(), rows());
    }

    @Test void anOldHabitFades() {
        page();
        for (int i = 0; i < 3; i++) equip(10, "Bee");
        now = now.plusMillis(40 * DAY);
        page();
        equip(11, "Squid");
        page();
        assertEquals(List.of("Squid 11", "Bee 10"), rows());
    }

    @Test void favoritesFillTheListAndTheEquippedPetIsNoButton() {
        open("Pets", false, false, new Pet(BEE, "⭐ [Lvl 100] Bee", 10, true), new Pet(SQUID, "⭐ [Lvl 8] Squid", 11, false));
        assertEquals(List.of("Squid 11"), rows(), "a click on the equipped pet would despawn it");
    }

    @Test void aPetOnAnotherPageIsOnePageTurnAway() {
        open("(2/3) Pets", true, true, new Pet(BEE, "[Lvl 100] Bee", 10, false));
        equip(10, "Bee");
        open("(1/3) Pets", false, true, new Pet(SQUID, "[Lvl 8] Squid", 10, false));
        assertEquals(List.of("Bee 53"), rows());
        open("(3/3) Pets", true, false, new Pet(LION, "[Lvl 1] Lion", 10, false));
        assertEquals(List.of("Bee 45"), rows());
        // Sold or put away: the page it was on no longer has it.
        open("(2/3) Pets", true, true, new Pet(TWIN, "[Lvl 1] Lion", 10, false));
        assertEquals(List.of(), rows());
        // A search has no pages, but the pets it finds can be equipped.
        open("(1/2) Pets: \"e\"", false, true, new Pet(BEE, "[Lvl 100] Bee", 14, false));
        assertEquals(List.of("Bee 14"), rows());
    }

    @Test void aClickedPetIsNotGoneWhileItsSlotIsEmpty() {
        Pet bee = new Pet(BEE, "[Lvl 100] Bee", 10, false), squid = new Pet(SQUID, "[Lvl 8] Squid", 11, false);
        open("(1/2) Pets", false, true, bee, squid);
        equip(10, "Bee");
        open("(1/2) Pets", false, true, bee, squid);
        rows();
        game.kernel().events().post(new MenuClick(10, 0, now.toEpochMilli()));
        // The click takes the pet out of its slot on our side until the server answers.
        reread = true;
        open("(1/2) Pets", false, true, squid);
        rows();
        reread = false;
        open("(2/2) Pets", true, false, new Pet(LION, "[Lvl 1] Lion", 10, false));
        assertEquals(List.of("Bee 45"), rows());
        // Opened again without it: now it is really gone.
        open("(1/2) Pets", false, true, squid);
        rows();
        open("(2/2) Pets", true, false, new Pet(LION, "[Lvl 1] Lion", 10, false));
        assertEquals(List.of(), rows());
    }

    @Test void eachProfileHasItsOwnListAndKeepsIt() {
        page();
        equip(10, "Bee");
        game.warp("mini2", "hub", "Pear", PEAR);
        page();
        assertEquals(List.of(), rows());
        game.warp("mini3", "hub", "Apple", APPLE);
        page();
        assertEquals(List.of("Bee 10"), rows());
    }

    @Test void aDamagedSaveCostsOnlyItsOwnLine() {
        var uses = new PetUses();
        uses.used(PetUses.Pet.shown(BEE, "PET:BEE", "Bee", 1, false), 5);
        var back = PetUses.load("nonsense\n" + uses.save() + "\n" + SQUID + "\tPET:SQUID\tSquid\tNaN\t1\t1\t0");
        assertEquals(uses.save(), back.save());
        assertEquals("", PetUses.load("").save());
    }
}
