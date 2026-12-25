package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static io.github.maltenn.skyblockultimate.features.items.AuctionBrowser.*;
import static org.junit.jupiter.api.Assertions.*;

class AuctionBrowserTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Menu menu;
    private int container;
    private final List<Map<String, Object>> matches = new ArrayList<>();
    private final ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());

    @BeforeEach void start() {
        var module = new GeneratedModule().modules().iterator().next();
        var f = module.features().stream().filter(d -> d.id().value().equals("items.ah_browser")).findFirst().orElseThrow();
        var timed = new FeatureDescriptor(f.id(), f.scope(), f.rating(), f.enabledByDefault(),
                () -> ctx -> new AuctionBrowser().activate(ctx, (Prices) Proxy.newProxyInstance(
                        Prices.class.getClassLoader(), new Class<?>[]{Prices.class},
                        (proxy, method, args) -> method.getName().equals("lowestBinUpdated")
                                ? Optional.of(Instant.EPOCH) : method.invoke(game.prices(), args))), f.settings());
        game = ReplayHarness.withServices(folder, () -> now,
                new ModuleDescriptor(module.id(), module.dependsOn(), List.of(timed)));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().equals("items.ah_browser_match")) matches.add(fields);
        });
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty());
    }

    private String show(int page, String name, int price) {
        game.accept(new Facts.MenuOpened(++container, GameText.of("Auctions Browser"), 54));
        var lore = List.of("Buy it now: " + price + " coins", "Seller: [VIP] Alex", "Ends in: 3h");
        var item = ItemReader.read(ItemReader.parseJson("{\"id\":\"A\"}"), name, lore, 1).orElseThrow();
        game.accept(new Facts.MenuContents(container, List.of(
                new SlotItem(17, "paper", "A", 1, GameText.of(name), lore.stream().map(GameText::of).toList()),
                new SlotItem(53, "arrow", null, 1, GameText.of("Next Page"), List.of(GameText.of("(" + page + "/743)"))))));
        menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        var panels = game.services().menuPanels();
        panels.update(new MenuContents(Optional.of(menu), List.of(item)), Themes.MODERN, layout);
        var canvas = new TextCanvas(200, 100);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    @Test void hiddenWithoutPricesAndStale() {
        assertFalse(show(1, "A", 100).contains("Auction deals"));
        game.prices().lowestBin("A", 900);
        assertTrue(show(2, "B", 200).contains("Auction deals"));
        now = now.plusSeconds(12 * 3600 + 1);
        assertFalse(show(3, "C", 300).contains("Auction deals"));
        assertTrue(game.session().values().get(ValueKey.of("items.ah_browser_best", String.class)).isEmpty());
    }

    @Test void rankedAcrossPagesDimAndClear() {
        game.prices().averageBin("A", 900, 1000).lowestBin("A", 950).cleanBin("A", 980, 2);
        show(1, "First", 500);
        var text = show(2, "Second", 800);
        assertTrue(text.contains("First") && text.contains("page 1"), text);
        var panels = game.services().menuPanels();
        var slot = menu.item(17).orElseThrow();
        assertEquals(0, panels.hover(menu, slot, false, Themes.MODERN, layout).width());
        panels.hover(menu, slot, true, Themes.MODERN, layout);
        var canvas = new TextCanvas(200, 100);
        panels.hoverDrawList().replay(canvas);
        assertTrue(canvas.toString().contains("-10%") && canvas.toString().contains("Without upgrades")
                && canvas.toString().contains("2 listings"), canvas.toString());
        game.kernel().settings().set(MAX_PRICE, 600L);
        assertEquals("17", game.session().values().get(DIM).orElseThrow());
        assertEquals("First", game.session().values().get(ValueKey.of("items.ah_browser_best", String.class)).orElseThrow());
        game.accept(new Facts.MenuClosed(container));
        var values = game.session().values();
        for (var id : values.published()) {
            if (id.value().startsWith("items.ah_browser_")) assertTrue(values.get(id).isEmpty());
        }
        now = now.plusSeconds(120);
        assertFalse(show(3, "Third", 550).contains("First"));
    }

    @Test void baselineAndOncePerBrowse() {
        game.prices().averageBin("A", 900, 1000);
        game.kernel().settings().set(MIN_DEAL_PERCENT, 20L);
        show(1, "Baseline", 500);
        show(2, "New", 700);
        show(3, "New", 700);
        assertEquals(1, matches.size());
        assertEquals("Alex", matches.getFirst().get("seller"));
        assertEquals(-30L, matches.getFirst().get("percent"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        show(1, "New", 700);
        show(2, "New", 700);
        assertEquals(1, matches.size());
        show(3, "Another", 600);
        assertEquals(2, matches.size());
    }

    @Test void npcFloorAndHover() {
        game.prices().valuation(Valuation.NPC).npc("A", 800);
        assertTrue(show(1, "Blade", 400).contains("-50%"));
        var panels = game.services().menuPanels();
        panels.hover(menu, menu.item(17).orElseThrow(), true, Themes.MODERN, layout);
        var canvas = new TextCanvas(200, 100);
        panels.hoverDrawList().replay(canvas);
        assertTrue(canvas.toString().contains("NPC"));
        assertFalse(canvas.toString().contains("Est. value"));
    }
}
