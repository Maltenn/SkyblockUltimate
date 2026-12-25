package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class AnitaPlanTest {
    private ReplayHarness game;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Apple", "12345678-1234-1234-1234-123456789ab1");
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    /** The recording of 2026-12-14: three tiers bought. */
    private static List<String> lore(int have, String medals, String tickets) {
        var lore = new ArrayList<>(List.of("Permanently gain +4 Farming", "Fortune per tier.", "",
                "You have: +" + have + " Farming Fortune", "", "Cost", medals));
        if (!tickets.isEmpty()) lore.add("Jacob's Ticket x" + tickets);
        lore.addAll(List.of("", "Click to trade!"));
        return lore;
    }

    private String hover(String title, String name, List<String> lore) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(10, "minecraft:golden_hoe", null, 1, GameText.of(name),
                lore.stream().map(GameText::of).toList()))));
        Menu menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        var panels = game.services().menuPanels();
        panels.refresh();
        if (panels.hover(menu, menu.items().getFirst(), false, Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer())).height() == 0) return "";
        var canvas = new TextCanvas(120, 40);
        panels.hoverDrawList().replay(canvas);
        return canvas.toString();
    }

    @Test void addsUpWhatIsLeft() {
        var rest = AnitaPlan.rest(lore(12, "Gold medal x2", "100")).orElseThrow();
        assertEquals(new AnitaPlan.Rest(3, 48, 63, 3650), rest);
        // Half the ticket price holds for the tiers after it too.
        assertEquals(1825, AnitaPlan.rest(lore(12, "Gold medal x2", "50")).orElseThrow().tickets());
        assertEquals(new AnitaPlan.Rest(0, 60, 66, 3750), AnitaPlan.rest(lore(0, "Gold medal", "")).orElseThrow());
        assertEquals(1000, AnitaPlan.rest(lore(56, "Gold medal x10", "1,000")).orElseThrow().tickets());
    }

    @Test void quietWhenDoneOrDifferent() {
        assertTrue(AnitaPlan.rest(lore(60, "Gold medal x10", "1,000")).isEmpty(), "all tiers bought");
        assertTrue(AnitaPlan.rest(lore(12, "Gold medal x5", "100")).isEmpty(), "Hypixel changed the price");
        assertTrue(AnitaPlan.rest(lore(12, "Gold medal x2", "")).isEmpty());
        assertTrue(AnitaPlan.rest(lore(13, "Gold medal x2", "100")).isEmpty());
        assertTrue(AnitaPlan.rest(List.of("Click to trade!")).isEmpty());
        assertEquals("", hover("Anita", "Delicate V", lore(12, "Gold medal x2", "100")));
        assertEquals("", hover("Other", "Extra Farming Fortune", lore(12, "Gold medal x2", "100")));
    }

    @Test void hoverWithMedalsAndPrice() {
        String text = hover("Anita", "Extra Farming Fortune", lore(12, "Gold medal x2", "100"));
        assertTrue(text.contains("To the last tier, +48") && text.contains("3 / 15") && text.contains("63"), text);
        assertFalse(text.contains("cost") || text.contains("contests"), text);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("GOLD medals: 13"))));
        game.prices().bazaar("JACOBS_TICKET", 10_000, 9_000);
        settle("garden.contest_rewards");
        try (var rate = game.session().values().publish(ContestRewards.GOLD_RATE)) {
            rate.set(0.5);
            text = hover("Anita", "Extra Farming Fortune", lore(12, "Gold medal x2", "100"));
            assertTrue(text.contains("have 13") && text.contains("~32.9M") && text.contains("~100 contests"), text);
        }
    }

    private void settle(String feature) {
        game.kernel().settings().set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle(feature + ".enabled", true), false);
        game.kernel().features().refresh();
    }
}
