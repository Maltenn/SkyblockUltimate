package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LevelCostTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private OptionalInt level = OptionalInt.of(84);
    private int window;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, f -> f.id().value().equals("everyday.level_cost"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.empty(); }
            @Override public OptionalInt experienceLevel() { return level; }
        });
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private List<MenuLine> hover(String... lore) {
        game.accept(new Facts.MenuOpened(++window, GameText.of("Enchant Item"), 54));
        game.accept(new Facts.MenuContents(window, List.of(new SlotItem(13, "minecraft:enchanted_book", null, 1,
                GameText.of("Sharpness V"), Arrays.stream(lore).map(GameText::of).toList()))));
        return again();
    }

    private List<MenuLine> again() {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().tooltips().menuLines(menu, menu.item(13).orElseThrow());
    }

    @Test
    void saysWhatYouHaveUnderThePrice() {
        assertEquals(List.of(new MenuLine(1, new TooltipLine("You have 84", TooltipLine.GREEN))),
                hover("Cost", "84 Exp Levels", "", "Click to enchant!"));
        assertEquals(List.of(new MenuLine(0, new TooltipLine("You have 84", TooltipLine.RED)),
                        new MenuLine(0, new TooltipLine("Missing 476,273 XP", TooltipLine.GRAY))),
                hover("Starting cost: 350 XP Levels"));
        level = OptionalInt.of(1_350);
        assertEquals(List.of(new MenuLine(0, new TooltipLine("You have 1,350", TooltipLine.GREEN))), again());
    }

    @Test
    void countsTheBottlesOnceEnchantingIsKnown() {
        level = OptionalInt.of(10);
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        var book = game.kernel().services().get(Trackers.class).tracker(Id.of("skill_levels"));
        book.add("level.Enchanting", 51); // stored one higher than the level
        // 5,345 XP for level 50, 160 are there, 5,250 in a Grand Bottle at Enchanting 50.
        assertEquals("Missing 5,185 XP · 1 Grand Bottle", hover("50 Exp Levels").getLast().line().text());
        level = OptionalInt.of(84);
        assertEquals("Missing 476,273 XP · 91 Grand Bottles", hover("350 Exp Levels").getLast().line().text());
        game.prices().bazaar("GRAND_EXP_BOTTLE", 20_000, 19_000).bazaar("TITANIC_EXP_BOTTLE", 1_000_000, 900_000);
        assertEquals("Missing 476,273 XP · 1 Titanic Bottle", hover("350 Exp Levels").getLast().line().text());
        level = OptionalInt.of(10);
        assertEquals("Missing 5,185 XP · 1 Grand Bottle", hover("50 Exp Levels").getLast().line().text());
    }

    @Test
    void theStepsOfTheGame() {
        assertEquals(352, LevelCost.orbs(16));
        assertEquals(394, LevelCost.orbs(17));
        assertEquals(1507, LevelCost.orbs(31));
        assertEquals(1628, LevelCost.orbs(32));
        assertEquals(5345, LevelCost.orbs(50));
    }

    @Test
    void quietWithoutAPriceOrALevel() {
        assertEquals(List.of(), hover("Apply Cost: 140 Exp Levels"));
        assertEquals(List.of(), hover("Levels up faster", "Cost: 10 coins"));
        level = OptionalInt.empty();
        assertEquals(List.of(), hover("10 XP Levels"));
    }

    @Test
    void quietInTheRiftWhereTheNumberIsTime() {
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "rift", null));
        assertEquals(List.of(), hover("10 XP Levels"));
    }
}
