package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HollowsPassTest {
    private static final String PROFILE = "691d6a3b-23ea-4541-80b5-771facc73b16", OTHER = "691d6a3b-23ea-4541-80b5-771facc73b17";
    private static final String BOUGHT = "[NPC] Gwendolyn: Great! Now hop on into the Minecart and I'll get you on your way!";
    private static final String NONE = "You do not have an active Crystal Hollows pass!";
    private Instant now = Instant.ofEpochSecond(1_800_000_000);
    private ReplayHarness game;
    private Values values;
    private int server;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        warp(MiningTab.DWARVEN_MINES);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void warp(String mode) {
        game.warp("mini" + ++server + "A", mode, "Apple", PROFILE);
        game.ticks(10);
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void pass(Duration time) {
        now = now.plus(time);
        game.ticks(10);
    }

    private Optional<Long> left() {
        return values.get(HollowsPass.MINUTES);
    }

    private long warnings() {
        return game.said().stream().filter(s -> s.contains("Hollows pass ends")).count();
    }

    private List<String> markers() {
        return game.services().waypoints().on(MiningTab.DWARVEN_MINES).stream().map(Waypoint::name)
                .filter("Gwendolyn"::equals).toList();
    }

    private String row(boolean expanded) {
        return MiningHud.content(new ValueReader() {
            @SuppressWarnings("unchecked")
            @Override public <T> Optional<T> get(ValueKey<T> key) {
                return key.equals(HudWidget.EXPANDED) ? (Optional<T>) Optional.of(expanded) : values.get(key);
            }
        }).toString();
    }

    private boolean warns() {
        return MiningHud.content(values).toString().contains(ThemeTokens.WARNING.toString());
    }

    private void fastTravel(String... lore) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Fast Travel"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(22, "minecraft:paper", null, 1,
                GameText.of("Crystal Hollows - Entrance"), Stream.of(lore).map(GameText::of).toList()))));
        game.accept(new Facts.MenuClosed(1));
    }

    @Test
    void theClockRunsEverywhereAndWarnsOnceInTheHollows() {
        assertTrue(left().isEmpty(), "unknown until a pass is bought");
        chat(BOUGHT);
        assertEquals(360L, left().orElseThrow());
        assertFalse(row(false).contains("Hollows pass"));
        assertTrue(row(true).contains("6h 0m left"));
        warp("hub");
        pass(Duration.ofMinutes(335));
        assertEquals(25L, left().orElseThrow());
        assertTrue(row(false).contains("25m left"));
        assertFalse(warns(), "25 minutes are no reason to hold the card on the screen");
        pass(Duration.ofMinutes(16));
        assertEquals(0, warnings(), "nothing to lose outside the Hollows");
        assertTrue(warns());
        warp(MiningTab.CRYSTAL_HOLLOWS);
        assertEquals(1, warnings());
        pass(Duration.ofMinutes(2));
        warp(MiningTab.CRYSTAL_HOLLOWS);
        assertEquals(1, warnings());
        pass(Duration.ofMinutes(8));
        assertTrue(left().isEmpty());
        assertFalse(row(true).contains("Hollows pass"));
        chat(BOUGHT);
        assertEquals(360L, left().orElseThrow());
        pass(Duration.ofMinutes(351));
        assertEquals(2, warnings(), "the next pass warns again");
    }

    @Test
    void hypixelsOwnLineSetsTheClockAndIsNotRepeated() {
        warp(MiningTab.CRYSTAL_HOLLOWS);
        chat("Your pass to the Crystal Hollows will expire in 1 minute");
        assertEquals(1L, left().orElseThrow());
        assertEquals(0, warnings());
    }

    @Test
    void theWayToGwendolynEndsWithAPassOrAfterAWhile() {
        chat(NONE);
        assertEquals(List.of("Gwendolyn"), markers());
        assertTrue(game.said().stream().noneMatch(s -> s.contains("Gwendolyn")), "the marker says it here");
        chat(BOUGHT);
        assertEquals(List.of(), markers());
        chat(NONE);
        pass(Duration.ofMinutes(6));
        assertEquals(List.of(), markers());
        chat(NONE);
        warp(MiningTab.CRYSTAL_HOLLOWS);
        warp(MiningTab.DWARVEN_MINES);
        assertEquals(List.of(), markers(), "whoever got in has one");
    }

    @Test
    void fromElsewhereOneLineAndTheMarkerAfterTheWarp() {
        warp("hub");
        chat(NONE);
        chat(NONE);
        assertEquals(1, game.said().stream().filter(s -> s.contains("Buy a pass from Gwendolyn · /warp mines")).count());
        assertEquals(List.of(), markers());
        warp(MiningTab.DWARVEN_MINES);
        assertEquals(List.of("Gwendolyn"), markers());
        game.kernel().settings().set(HollowsPass.LEAD, false);
        assertEquals(List.of(), markers());
    }

    @Test
    void theFreePassIsSilent() {
        chat(BOUGHT);
        fastTravel("Quickly travel there.", "", "You have a free pass to the Crystal", "Hollows for helping Dulin!");
        assertTrue(left().isEmpty());
        warp(MiningTab.CRYSTAL_HOLLOWS);
        pass(Duration.ofMinutes(355));
        assertEquals(0, warnings());
    }

    @Test
    void anotherProfileHasItsOwnPass() {
        chat(BOUGHT);
        game.warp("mini9Z", MiningTab.DWARVEN_MINES, "Pear", OTHER);
        game.ticks(10);
        assertTrue(left().isEmpty());
        warp(MiningTab.DWARVEN_MINES);
        assertEquals(360L, left().orElseThrow());
    }

    @Test
    void examplesMatchAndNearMissesDoNot() {
        for (var pattern : HollowsPassPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches(), example);
        }
        assertFalse(HollowsPassPatterns.BOUGHT.compiled().matcher("[NPC] Gwendolyn: Good luck in the mines!").matches());
        assertFalse(HollowsPassPatterns.NONE.compiled()
                .matcher("Party > Bob: You do not have an active Crystal Hollows pass!").matches());
    }
}
