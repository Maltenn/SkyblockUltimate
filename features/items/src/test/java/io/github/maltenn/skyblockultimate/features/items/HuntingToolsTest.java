package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.HuntingBoxStock;
import io.github.maltenn.skyblockultimate.api.item.ItemPages;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The Hunting Toolkit, the Huntaxe and the Hunting Box in {@code /sbu storage}. */
class HuntingToolsTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";

    private ReplayHarness game;
    private ClientMenus.Model screen;
    private long now = 1_000_000_000;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream().filter(f -> Set.of("items.storage", "items.storage_preview")
                .contains(f.id().value())).toList()));
        game.kernel().services().register(ClientMenus.class, (owner, opened) -> {
            screen = opened;
            return Optional.of((Subscription) () -> {
                if (screen == null) return;
                var closing = screen;
                screen = null;
                closing.closed();
            });
        });
        warp("mini1");
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void warp(String server) {
        game.warp(server, "foraging_2", "Apple", PROFILE);
        game.ticks(20);
    }

    /** Ids, each in the next slot. */
    private void menu(String title, String... ids) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        var slots = new java.util.ArrayList<SlotItem>();
        for (String id : ids) {
            slots.add(new SlotItem(10 + slots.size(), "minecraft:stone", id, 1, GameText.of(name(id)), List.of()));
        }
        game.accept(new Facts.MenuContents(1, slots));
        var contents = new MenuContents(game.kernel().services().get(SkyblockState.class).menu(),
                Arrays.stream(ids).map(HuntingToolsTest::item).toList());
        game.services().menuPanels().update(contents, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        game.accept(new Facts.MenuClosed(1));
    }

    private static String name(String id) {
        return switch (id) {
            case "PRIME_HUNTAXE" -> "Prime Huntaxe";
            case "LASSO" -> "Vinerip Lasso";
            default -> "Livid Dagger";
        };
    }

    private static SkyblockItem item(String id) {
        return new SkyblockItem(id, Optional.empty(), name(id), List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private List<ItemPages.Page> find(String words) {
        if (screen != null) {
            var closing = screen;
            screen = null;
            closing.closed();
        }
        var reply = game.services().modCommands().run("storage " + words);
        assertTrue(reply.done(), reply.text());
        game.ticks(2);
        return ((StorageMenu) screen).pages().orElseThrow().pages();
    }

    private List<String> places(String words) { return find(words).stream().map(ItemPages.Page::title).toList(); }

    @Test void toolkitAndAbsorbedWeaponAreFoundAlsoAfterAWarp() {
        menu("Hunting Toolkit", "HUNTING_TOOLKIT", "LASSO");
        menu("Huntaxe", "PRIME_HUNTAXE", "LIVID_DAGGER");
        assertEquals(List.of("Hunting Toolkit"), places("lasso"));
        assertEquals(List.of("Huntaxe"), places("livid"));
        warp("mini2");
        assertEquals(List.of("Hunting Toolkit"), places("lasso"));
        assertEquals(List.of("Huntaxe"), places("livid"));
    }

    @Test void anotherMenuAboutHuntaxesChangesNothing() {
        menu("Huntaxe", "PRIME_HUNTAXE", "LIVID_DAGGER");
        menu("Prime Huntaxe Recipe", "PRIME_HUNTAXE");
        menu("Huntaxe Upgrades", "PRIME_HUNTAXE", "LASSO", "LIVID_DAGGER");
        assertEquals(List.of("Huntaxe"), places("livid"));
        assertEquals(List.of(), places("lasso"));
        menu("Huntaxe", "PRIME_HUNTAXE");
        assertEquals(List.of(), places("livid"), "taken out again");
    }

    @Test void shardsInTheHuntingBox() {
        var stock = game.session().values().publish(HuntingBoxStock.STOCK);
        stock.set(new HuntingBoxStock(List.of(new HuntingBoxStock.Entry("Cinderbat", "SHARD_CINDER_BAT", 12, true, now),
                new HuntingBoxStock.Entry("Moss", "SHARD_MOSS", 0, true, now))));
        assertEquals(List.of("Hunting Box"), places("cinderbat"));
        assertEquals(List.of(), places("moss"));
    }

    @Test void savedTextSurvivesDamage() {
        var place = HuntingTools.Place.TOOLKIT;
        var item = new KeptItems.Item("LASSO", "Lasso", List.of("§aLasso", "§7Lore"), Optional.of("ab"), place.spot, 1,
                false, false, 5);
        String text = HuntingTools.encode(new KeptItems(List.of(item), 0));
        assertEquals(List.of(item), HuntingTools.decode(place, text).orElseThrow().items());
        assertEquals(List.of(item), HuntingTools.decode(place, "broken\n" + text + "\nX\tnot a time\t\tX\tX").orElseThrow().items());
        assertEquals(List.of(), HuntingTools.decode(place, "").orElseThrow().items());
    }
}
