package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MutationsTest {
    private ReplayHarness game;
    private Settings settings;
    private ValuePublisher<SackStock> sacks;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "garden", "Apple", "00000000-0000-0000-0000-000000000001");
        settings = game.kernel().settings();
        sacks = game.session().values().publish(SackStock.STOCK);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
        sacks.close();
    }

    private void sack(Object... idsAndAmounts) {
        var entries = new java.util.ArrayList<SackStock.Entry>();
        for (int i = 0; i < idsAndAmounts.length; i += 2) {
            entries.add(new SackStock.Entry((String) idsAndAmounts[i], Optional.of((String) idsAndAmounts[i]),
                    (Integer) idsAndAmounts[i + 1], true, 0));
        }
        sacks.set(new SackStock(entries));
    }

    private static SkyblockItem item(String id, int count) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(), count, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private void carry(SkyblockItem... items) {
        var slots = new HashMap<Integer, SkyblockItem>();
        for (var item : items) slots.put(slots.size(), item);
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    private List<TooltipLine> tips(String id) {
        return game.services().tooltips().lines(item(id, 1));
    }

    private List<String> text(String id, boolean detail) {
        return tips(id).stream().filter(l -> l.detail() == detail).map(TooltipLine::text).toList();
    }

    @Test
    void theRecipeAndWhatIsMissing() {
        assertEquals(List.of("Grows next to 6 Coalroot, 2 Thornshade"), text("CHLORONITE", false));
        assertEquals(List.of("On farmland · 25% a cycle · 10 stages", "Used for Chorus Fruit, Glasscorn"),
                text("CHLORONITE", true), "nothing is known about the sacks yet");
        assertEquals(TooltipLine.GRAY, tips("CHLORONITE").getFirst().rgb());

        sack("COALROOT", 4, "THORNSHADE", 9);
        assertEquals(List.of("You have 4/6 Coalroot", "You have 9/2 Thornshade"), text("CHLORONITE", true).subList(0, 2));
        assertEquals(TooltipLine.GRAY, tips("CHLORONITE").getFirst().rgb());

        carry(item("COALROOT", 1), item("COALROOT", 1), item("WHEAT", 5));
        assertEquals("You have 6/6 Coalroot", text("CHLORONITE", true).getFirst());
        assertEquals(TooltipLine.GREEN, tips("CHLORONITE").getFirst().rgb(), "enough of everything");
    }

    @Test
    void manyPlantsAndSpecialWays() {
        assertEquals(List.of("Grows next to 4 Creambloom, 3 Dustgrain, 3 Witherbloom", "and 3 Duskbloom, 3 Thornshade"),
                text("SNOOZLING", false));
        assertEquals(List.of("Blow up a Turtlellini twice with Blastberries"), text("SHELLFRUIT", false));
        assertEquals("On farmland · 3x3 · 5% a cycle · 40 stages", text("GODSEED", true).getFirst());
        // Everybody has wheat, so a base crop is never counted.
        sack("WHEAT", 1);
        assertEquals(TooltipLine.GRAY, tips("DUSTGRAIN").getFirst().rgb());
        assertTrue(tips("WHEAT").isEmpty());
        settings.set(Mutations.TOOLTIP, false);
        assertTrue(tips("SNOOZLING").isEmpty());
    }

    @Test
    void theGuidesIconsCarryNoId() {
        var icon = new MenuItem(10, "minecraft:player_head", Optional.empty(), 1, "Chloronite", List.of("RARE"));
        var guide = new MenuItem(11, "minecraft:player_head", Optional.empty(), 1, "Chloronite",
                List.of("Growth Surface: Farmland", "RARE"));
        var other = new MenuItem(12, "minecraft:paper", Optional.empty(), 1, "Next Page", List.of("Page 2"));
        var menu = new Menu(Menu.UNKNOWN, "(1/2) All Mutations", Optional.empty(), 54, List.of(icon, guide, other));
        var tooltips = game.services().tooltips();
        var added = tooltips.menuLines(menu, icon);
        assertEquals(1, added.size(), "no details, as Shift does not reach them");
        assertEquals("Grows next to 6 Coalroot, 2 Thornshade", added.getFirst().line().text());
        assertEquals(0, added.getFirst().after());
        assertTrue(tooltips.menuLines(menu, guide).isEmpty());
        assertTrue(tooltips.menuLines(menu, other).isEmpty());
    }

    @Test
    void theCommand() {
        assertEquals("Chloronite: 6 Coalroot, 2 Thornshade · On farmland · 25% a cycle · 10 stages", command("chloro"));
        assertEquals("No single mutation is called wheat", command("wheat"));
        assertEquals("Name a mutation, or open your Mutations Sack first", command(""));
        sack("COALROOT", 1);
        assertEquals("Your mutations are not enough for another one yet", command(""));
        sack("COALROOT", 6, "THORNSHADE", 2, "CHOCONUT", 8);
        assertEquals("Your mutations are enough for Chloronite, Creambloom", command(""));
    }

    private String command(String input) {
        return game.services().modCommands().run(("mutation " + input).strip()).text();
    }
}
