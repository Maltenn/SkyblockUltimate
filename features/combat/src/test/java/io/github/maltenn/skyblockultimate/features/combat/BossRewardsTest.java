package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BossRewardsTest {
    private static final String ONE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String TWO = "691d6a3b-23ea-4541-80b5-771facc73b17";
    private static final String THREE_LEFT = "You have 3 unclaimed rewards!";
    private static final Path LIVE = Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz");
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private List<String> lines;

    @BeforeEach
    void start() {
        launch();
    }

    /** The game starts anew with the same files. */
    private void launch() {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        lines = Lines.of(game);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void warp(String mode, String profile) {
        game.warp("mini1A", mode, "Apple", profile);
        game.ticks(200);
    }

    private static SlotItem item(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                Stream.of(lore).map(GameText::of).toList());
    }

    private Menu open(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private Optional<SlotDecoration> mark(Menu menu, int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    private long waiting() {
        return values.get(BossRewards.WAITING).orElseThrow();
    }

    private List<String> reminders() {
        return lines.stream().filter(line -> line.startsWith("Boss Collections: ")).toList();
    }

    @Test
    void recordedMenus() throws Exception {
        warp("hub", ONE);
        var marked = new TreeSet<String>();
        for (var timed : Recording.read(LIVE).facts()) {
            if (timed.tick() < 6580 || timed.tick() > 6900) continue;
            game.accept(timed.fact());
            game.kernel().services().get(SkyblockState.class).menu().ifPresent(menu -> menu.items().forEach(item -> {
                if (mark(menu, item.slot()).isPresent()) marked.add(menu.title() + " > " + item.name());
            }));
        }
        assertEquals(new TreeSet<>(List.of("Boss Collections > Kuudra I", "Kuudra Collection > Kuudra I",
                "Kuudra I Rewards > Common Kuudra Pet", "Kuudra I Rewards > Crimson Essence x400",
                "Kuudra I Rewards > Kuudra Teeth")), marked);
        assertEquals(3L, waiting());
    }

    @Test
    void remindsOncePerGameStart() {
        warp("hub", ONE);
        open("Boss Collections", item(10, "Bonzo", "Click to view!"), item(19, "Kuudra I", THREE_LEFT));
        warp("dungeon_hub", ONE);
        assertEquals(List.of(), reminders());

        game.services().flush();
        launch();
        warp("dungeon", ONE);
        assertEquals(List.of(), reminders());
        warp("hub", ONE);
        assertEquals(List.of("Boss Collections: 3 Kuudra rewards to claim"), reminders());
        warp("crimson_isle", ONE);
        warp("hub", ONE);
        assertEquals(1, reminders().size());
        warp("hub", TWO);
        assertEquals(0L, waiting());
        assertEquals(1, reminders().size());
    }

    @Test
    void claimsCountDownAcrossTiers() {
        warp("hub", ONE);
        String one = "You have 1 unclaimed reward!";
        open("Bonzo Collection", item(4, "Bonzo II", "You have 3 unclaimed rewards!"),
                item(19, "Bonzo I", one), item(20, "Bonzo II", "You have 2 unclaimed rewards!"), item(21, "Bonzo III"));
        assertEquals(3L, waiting());
        open("Bonzo I Rewards", item(4, "Bonzo I"), item(20, "Red Nose"));
        assertEquals(2L, waiting());
        open("Bonzo II Rewards", item(4, "Bonzo II", one), item(20, "Bonzo's Mask", "Click to claim!"));
        assertEquals(1L, waiting());
        var collections = open("Collections", item(31, "Boss Collections"), item(20, "Farming Collections"));
        assertTrue(mark(collections, 31).isPresent());
        assertTrue(mark(collections, 20).isEmpty());
        open("Boss Collections", item(10, "Bonzo II"));
        assertEquals(0L, waiting());
        assertTrue(mark(open("Collections", item(31, "Boss Collections")), 31).isEmpty());
    }

    @Test
    void otherMenusAndHalfOpenPagesChangeNothing() {
        warp("hub", ONE);
        open("Boss Collections", item(19, "Kuudra I", THREE_LEFT));
        open("Boss Collections");
        open("Kuudra Collection", item(49, "Close"));
        assertEquals(3L, waiting());
        var wheat = open("Wheat Collection", item(4, "Wheat I", THREE_LEFT), item(19, "Wheat I", THREE_LEFT));
        assertTrue(mark(wheat, 19).isEmpty());
        var factory = open("Chocolate Factory", item(20, "Kuudra I", THREE_LEFT));
        assertTrue(mark(factory, 20).isEmpty());
        assertEquals(3L, waiting());
        game.kernel().settings().set(BossRewards.MARKS, false);
        assertTrue(mark(open("Boss Collections", item(19, "Kuudra I", THREE_LEFT)), 19).isEmpty());
    }

    @Test
    void book() {
        var book = new BossRewardBook();
        book.load("Kuudra:3,The Professor:1,Nobody:4,Bonzo:x,Scarf:0,,Livid");
        assertEquals("Kuudra:3,The Professor:1", book.save());
        book.tier("Kuudra", "II", 1);
        assertEquals(4, book.total());
        assertFalse(book.looked());
        // What the menu showed wins over a save that loads later.
        var early = new BossRewardBook();
        early.boss("Kuudra", 0);
        early.load("Kuudra:3,Bonzo:1");
        assertEquals("Bonzo:1", early.save());
    }
}
